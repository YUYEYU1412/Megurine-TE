package moe.megurine.music.music.lyrics
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.Locale
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import moe.megurine.music.MegurineApp
import moe.megurine.music.music.Song

object LocalLyrics {
    private const val TLYRIC_DELIMITER = "\n[TLYRIC]\n"
    private const val ROMA_DELIMITER = "\n[ROMA]\n"
    private const val HEAD_LIMIT = 512 * 1024
    private const val MAX_ID3_TAG_BYTES = 8 * 1024 * 1024
    private const val WAV_TAIL_LIMIT = 4 * 1024 * 1024
    private const val MAX_SIDECAR_BYTES = 2L * 1024L * 1024L
    private val APE_MAGIC = "APETAGEX".toByteArray(Charsets.ISO_8859_1)
    private val ID3_CHUNK_UPPER = "ID3 ".toByteArray(Charsets.ISO_8859_1)
    private val ID3_CHUNK_LOWER = "id3 ".toByteArray(Charsets.ISO_8859_1)
    private val ID3_FRAME_ID = Regex("^[A-Z0-9]{4}$")
    private val SHARED_STORAGE_ROOTS = listOf(
        "/storage/emulated/0",
        "/storage/self/primary",
        "/mnt/sdcard",
        "/sdcard",
    )

    fun read(context: Context, song: Song): LyricResult? {
        if (!song.isLocal) return null
        val app = context.applicationContext
        val raw = readRaw(app, song.localUri)
        if (raw != null) return split(raw)
        return readSidecar(app, song)
    }

    fun parse(bytes: ByteArray): LyricResult? {
        if (bytes.size < 10) return null
        val raw = parseId3(bytes) ?: parseFlac(bytes) ?: return null
        return split(raw)
    }

    private fun split(raw: String): LyricResult? {
        var body = raw
        var translation = ""
        var roman = ""
        val mainEnd = body.indexOf(TLYRIC_DELIMITER)
        if (mainEnd >= 0) {
            translation = body.substring(mainEnd + TLYRIC_DELIMITER.length)
            body = body.substring(0, mainEnd)
        }
        val romanStart = translation.indexOf(ROMA_DELIMITER)
        if (romanStart >= 0) {
            roman = translation.substring(romanStart + ROMA_DELIMITER.length)
            translation = translation.substring(0, romanStart)
        } else {
            val onlyRoman = body.indexOf(ROMA_DELIMITER)
            if (onlyRoman >= 0) {
                roman = body.substring(onlyRoman + ROMA_DELIMITER.length)
                body = body.substring(0, onlyRoman)
            }
        }
        if (body.isBlank()) return null
        return LyricResult(body.trim(), translation.trim(), roman.trim())
    }

    private fun readRaw(app: Context, uriText: String): String? {
        // WAV 歌词常写在尾部 APE tag 的 UNSYNCEDLYRICS 或 id3 chunk 的 USLT，
        // 头部 512KB 读不到；但只有 WAV 才需要全文件复制去读尾部，
        // 直接对每首 MP3/FLAC 都复制一次是明显的 IO 浪费。
        val isWav = isWavSourceByHeader(app, uriText)
        if (isWav) {
            val viaTail = readWavTailLyrics(app, uriText)
            if (!viaTail.isNullOrBlank()) return viaTail
        }
        val bytes = runCatching { openHead(app, uriText) }.getOrNull() ?: return null
        if (bytes.size < 10) return null
        val fromHead = parseId3(bytes) ?: parseFlac(bytes)
        if (!fromHead.isNullOrBlank()) return fromHead
        // jaudiotagger 兜底只针对 WAV 尾部 id3 chunk；非 WAV 已由头部解析覆盖，
        // 避免再整首复制一次。
        return if (isWav) readViaJaudiotagger(app, uriText) else null
    }

    /**
     * 只读前 12 字节判断 RIFF/WAVE，避免为判定 WAV 而复制整首歌。
     * 头部读不满时保守按来源名/MIME 判断，防止漏掉 WAV 尾部歌词。
     */
    internal fun isWavSourceByHeader(app: Context, uriText: String): Boolean {
        val parsed = runCatching { Uri.parse(uriText) }.getOrNull() ?: return false
        val input = when (parsed.scheme?.lowercase()) {
            "file" -> parsed.path?.takeIf { it.isNotBlank() }?.let(::File)?.inputStream()
            "content" -> runCatching { app.contentResolver.openInputStream(parsed) }.getOrNull()
            null, "" -> File(uriText).takeIf { it.isFile }?.inputStream()
            else -> null
        } ?: return false
        val head = ByteArray(12)
        var read = 0
        val complete = try {
            input.use { stream ->
                while (read < head.size) {
                    val n = stream.read(head, read, head.size - read)
                    if (n <= 0) break
                    read += n
                }
                read == head.size
            }
        } catch (_: Throwable) {
            false
        }
        if (complete) return isWavHeader(head)
        return isWavSource(parsed, uriText)
    }

    /** 纯字节判定 RIFF/WAVE 头，供头部读取与单元测试共用。 */
    internal fun isWavHeader(head: ByteArray): Boolean =
        head.size >= 12 &&
            String(head, 0, 4, Charsets.ISO_8859_1) == "RIFF" &&
            String(head, 8, 4, Charsets.ISO_8859_1) == "WAVE"


    /**
     * 直接解析 WAV 尾部标签里的歌词。content:// uri 拿不到真实路径，
     * 所以复用 jaudiotagger 的临时文件复制逻辑再按字节解析。
     */
    private fun readWavTailLyrics(app: Context, uriText: String): String? {
        val parsed = runCatching { Uri.parse(uriText) }.getOrNull() ?: return null
        val temp = File(app.cacheDir, "megurine_lyric_${System.nanoTime()}.audio")
        return try {
            val input = when (parsed.scheme?.lowercase()) {
                "file" -> parsed.path?.takeIf { it.isNotBlank() }?.let(::File)?.inputStream()
                "content" -> app.contentResolver.openInputStream(parsed)
                null, "" -> File(uriText).takeIf { it.isFile }?.inputStream()
                else -> null
            } ?: return null
            input.use { it.copyTo(temp.outputStream()) }
            val total = temp.length()
            if (total <= 0L) return null
            val offset = (total - WAV_TAIL_LIMIT).coerceAtLeast(0L)
            val tail = RandomAccessFile(temp, "r").use { raf ->
                raf.seek(offset)
                ByteArray((total - offset).toInt()).also { raf.readFully(it) }
            }
            // 只认 WAV（RIFF/WAVE）；非 WAV 文件尾部不会误命中。
            if (tail.size < 12 || String(tail, 0, 4, Charsets.ISO_8859_1) != "RIFF" ||
                String(tail, 8, 4, Charsets.ISO_8859_1) != "WAVE"
            ) {
                // 文件较大时尾部不含 RIFF 头，退而用原始 uri 判断一次。
                if (!isWavSource(parsed, uriText)) return null
            }
            parseApeLyrics(tail) ?: parseWavId3Lyrics(tail)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { temp.delete() }.let {}
        }
    }

    private fun isWavSource(uri: Uri, uriText: String): Boolean {
        if (uriText.contains(".wav", ignoreCase = true)) return true
        return runCatching {
            MegurineApp.instance.contentResolver.getType(uri)
                ?.contains("wav", ignoreCase = true) == true
        }.getOrDefault(false)
    }

    /** 解析 WAV 尾部 APE tag 的 UNSYNCEDLYRICS / LYRICS 字段。 */
    private fun parseApeLyrics(tail: ByteArray): String? {
        val footer = lastIndexOf(tail, APE_MAGIC) ?: return null
        if (footer + 32 > tail.size) return null
        val tagSize = le32(tail, footer + 12)
        if (tagSize <= 32L || tagSize > tail.size) return null
        var p = (footer + 32L - tagSize).toInt()
        if (p < 0) return null
        if (p + 8 <= tail.size && bytesEqual(tail, p, APE_MAGIC)) p += 32
        val end = footer
        val count = le32(tail, footer + 16)
        var lyrics: String? = null
        repeat(count.coerceIn(0, 256)) {
            if (lyrics != null || p + 8 > end) return@repeat
            val valueSize = le32(tail, p)
            p += 8
            val zero = indexOfZero(tail, p, end)
            if (zero < 0) return@repeat
            val key = String(tail, p, zero - p, Charsets.UTF_8)
            val valueStart = zero + 1
            if (valueSize < 0 || valueStart + valueSize > end) return@repeat
            p = valueStart + valueSize
            if (key.uppercase(Locale.ROOT) !in setOf("UNSYNCEDLYRICS", "LYRICS")) return@repeat
            val text = decodeText(tail, valueStart, valueStart + valueSize)
            if (text.isNotBlank()) lyrics = text
        }
        return lyrics?.trim()?.takeIf { it.isNotBlank() }
    }

    /** 解析 WAV 尾部 `ID3 `/`id3 ` chunk 里的 USLT 歌词帧。 */
    private fun parseWavId3Lyrics(tail: ByteArray): String? {
        var from = 0
        while (from + 8 <= tail.size) {
            val upper = indexOf(tail, ID3_CHUNK_UPPER, from)
            val lower = indexOf(tail, ID3_CHUNK_LOWER, from)
            val at = when {
                upper < 0 -> lower
                lower < 0 -> upper
                else -> minOf(upper, lower)
            }
            if (at < 0) return null
            val version = tail.getOrNull(at + 11)?.toInt()?.and(0xFF) ?: 4
            var pos = at + 8
            if (pos + 3 <= tail.size && tail[pos] == 'I'.code.toByte() &&
                tail[pos + 1] == 'D'.code.toByte() && tail[pos + 2] == '3'.code.toByte()
            ) {
                pos += 10
            }
            val found = parseUsltFrames(tail, pos, version)
            if (!found.isNullOrBlank()) return found
            from = at + 4
        }
        return null
    }

    private fun parseUsltFrames(b: ByteArray, start: Int, version: Int): String? {
        var pos = start
        while (pos + 10 <= b.size) {
            val id = String(b, pos, 4, Charsets.ISO_8859_1)
            if (id.any { it.code !in 33..126 }) return null
            val frameSize = if (version >= 4) {
                syncSafe(b[pos + 4], b[pos + 5], b[pos + 6], b[pos + 7])
            } else {
                be32(b, pos + 4)
            }
            val dataStart = pos + 10
            if (frameSize <= 0 || dataStart + frameSize > b.size) return null
            if (id == "USLT") decodeUslt(b, dataStart, frameSize)?.let { return it }
            pos = dataStart + frameSize
        }
        return null
    }

    private fun bytesEqual(b: ByteArray, off: Int, needle: ByteArray): Boolean {
        if (off + needle.size > b.size) return false
        for (i in needle.indices) if (b[off + i] != needle[i]) return false
        return true
    }

    private fun indexOf(b: ByteArray, needle: ByteArray, from: Int): Int {
        var i = from.coerceAtLeast(0)
        while (i + needle.size <= b.size) {
            if (bytesEqual(b, i, needle)) return i
            i++
        }
        return -1
    }

    private fun lastIndexOf(b: ByteArray, needle: ByteArray): Int? {
        var i = b.size - needle.size
        while (i >= 0) {
            if (bytesEqual(b, i, needle)) return i
            i--
        }
        return null
    }

    private fun indexOfZero(b: ByteArray, from: Int, end: Int): Int {
        var i = from.coerceAtLeast(0)
        while (i < end && i < b.size) {
            if (b[i] == 0.toByte()) return i
            i++
        }
        return -1
    }

    private fun readViaJaudiotagger(app: Context, uriText: String): String? {
        val parsed = runCatching { Uri.parse(uriText) }.getOrNull() ?: return null
        // content:// 在 scoped storage 下拿不到真实路径，复制到临时文件再读尾部 id3。
        val temp = File(app.cacheDir, "megurine_lyric_${System.nanoTime()}.wav")
        return try {
            val input = when (parsed.scheme?.lowercase()) {
                "file" -> parsed.path?.takeIf { it.isNotBlank() }?.let(::File)?.inputStream()
                "content" -> app.contentResolver.openInputStream(parsed)
                null, "" -> File(uriText).takeIf { it.isFile }?.inputStream()
                else -> null
            } ?: return null
            input.use { it.copyTo(temp.outputStream()) }
            val tag = AudioFileIO.read(temp).tag ?: return null
            runCatching { tag.getFirst(FieldKey.LYRICS) }
                .getOrNull()?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { temp.delete() }.let {}
        }
    }

    private fun readSidecar(app: Context, song: Song): LyricResult? {
        val location = audioLocation(app, song.localUri) ?: return null
        val (fileName, folderPath) = location
        if (fileName.any { it == '/' || it == '\\' }) return null
        val stem = fileName.substringBeforeLast('.', fileName).takeIf(String::isNotBlank)
            ?: return null
        val mainNames = listOf("$stem.lrc", "$stem.ttml")
        val translationNames = listOf("${stem}_trans.lrc", "$stem.trans.lrc", "$stem.zh.lrc")
        val candidateNames = (mainNames + translationNames).distinct()
        val indexedUris by lazy { querySidecarUris(app, song.localUri, folderPath, candidateNames) }
        for (name in mainNames) {
            val main = readSidecarText(app, folderPath, indexedUris[name], name) ?: continue
            val translation = translationNames.firstNotNullOfOrNull { transName ->
                readSidecarText(app, folderPath, indexedUris[transName], transName)
            }.orEmpty()
            return LyricResult(main, translation)
        }
        return null
    }

    private fun readSidecarText(app: Context, folderPath: String?, uri: Uri?, name: String): String? = try {
        readDirectSidecar(folderPath, name) ?: uri?.let { readUriText(app, it) }
    } catch (_: Exception) {
        null
    }

    private fun audioLocation(app: Context, uriText: String): Pair<String, String?>? {
        val uri = runCatching { Uri.parse(uriText) }.getOrNull() ?: return null
        if (uri.scheme == "file") {
            val path = uri.path ?: return null
            val file = File(path)
            return file.name to file.parent
        }
        if (uri.authority != MediaStore.AUTHORITY) return null
        val folderColumn = MediaStore.MediaColumns.RELATIVE_PATH
        return try {
            app.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, folderColumn),
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val path = cursor.getString(1)
                val folder = path
                cursor.getString(0) to folder
            }
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun querySidecarUris(
        app: Context,
        audioUriText: String,
        folderPath: String?,
        candidateNames: List<String>,
    ): Map<String, Uri> {
        val relativePath = folderPath.toRelativeMediaStorePath()
        val collection = audioUriText.toMediaStoreFilesCollection()
        if (relativePath == null || collection == null || candidateNames.isEmpty()) return emptyMap()
        val cursor = try {
            app.contentResolver.query(
                collection,
                arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.DISPLAY_NAME),
                "${MediaStore.Files.FileColumns.RELATIVE_PATH} = ? AND " +
                    "${MediaStore.Files.FileColumns.DISPLAY_NAME} IN (${candidateNames.joinToString { "?" }})",
                (listOf(relativePath) + candidateNames).toTypedArray(),
                null,
            )
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: SecurityException) {
            null
        } ?: return emptyMap()
        return cursor.use {
            val idColumn = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val nameColumn = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
            buildMap {
                while (it.moveToNext()) {
                    val name = it.getString(nameColumn).orEmpty()
                    if (name in candidateNames && name !in this) {
                        put(name, ContentUris.withAppendedId(collection, it.getLong(idColumn)))
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun readDirectSidecar(folderPath: String?, name: String): String? {
        if (folderPath.isNullOrBlank()) return null
        val directory = when {
            folderPath.startsWith("/storage/") || folderPath.startsWith("/sdcard/") ||
                folderPath.startsWith("/mnt/") -> File(folderPath)
            else -> File(Environment.getExternalStorageDirectory(), folderPath.trimStart('/'))
        }.canonicalFile
        val file = File(directory, name).canonicalFile
        if (file.parentFile != directory || !file.isFile ||
            file.length() !in 1..MAX_SIDECAR_BYTES
        ) return null
        return file.inputStream().use(::readBounded)
    }

    private fun readUriText(app: Context, uri: Uri): String? {
        val input = try {
            app.contentResolver.openInputStream(uri)
        } catch (_: Exception) {
            null
        } ?: return null
        return input.use(::readBounded)
    }

    private fun readBounded(input: InputStream): String? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_SIDECAR_BYTES) return null
            output.write(buffer, 0, read)
        }
        return decodeText(output.toByteArray()).takeIf(String::isNotBlank)
    }

    private fun decodeText(b: ByteArray, start: Int, end: Int): String =
        decodeText(b.copyOfRange(start, end))

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.startsWith(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        if (bytes.startsWith(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        }
        if (bytes.startsWith(byteArrayOf(0xFE.toByte(), 0xFF.toByte()))) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        }
        return try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (_: CharacterCodingException) {
            String(bytes, charset("GB18030"))
        }
    }

    private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

    private fun String?.toRelativeMediaStorePath(): String? {
        var path = this?.replace('\\', '/')?.trim().orEmpty()
        if (path.isEmpty()) return null
        SHARED_STORAGE_ROOTS.firstOrNull { root ->
            path.equals(root, ignoreCase = true) || path.startsWith("$root/", ignoreCase = true)
        }?.let { root -> path = path.substring(root.length) }
        return path.trim('/').takeIf(String::isNotEmpty)?.plus("/")
    }

    private fun String.toMediaStoreFilesCollection(): Uri? {
        val audioUri = runCatching { Uri.parse(this) }.getOrNull() ?: return null
        if (audioUri.scheme != "content" || audioUri.authority != MediaStore.AUTHORITY) return null
        val volumeName = audioUri.pathSegments.firstOrNull()?.takeIf(String::isNotBlank)
            ?: return null
        return MediaStore.Files.getContentUri(volumeName)
    }

    private fun openHead(app: Context, uriText: String): ByteArray {
        val uri = Uri.parse(uriText)
        val input = when {
            uri.scheme == "file" -> File(uri.path.orEmpty()).inputStream()
            uriText.startsWith("/") -> File(uriText).inputStream()
            else -> app.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("无法打开 $uriText")
        }
        return input.use { stream ->
            // 先读 ID3 头，按标签声明大小动态扩展读取范围：
            // 大封面 APIC 常把 USLT 内嵌歌词推到 512KB 之后，固定头部上限会截断歌词帧。
            val prefix = ByteArray(10)
            var prefixRead = 0
            while (prefixRead < prefix.size) {
                val n = stream.read(prefix, prefixRead, prefix.size - prefixRead)
                if (n <= 0) break
                prefixRead += n
            }
            val id3TagBytes = id3ReadSize(prefix.copyOf(prefixRead))
            val target = maxOf(HEAD_LIMIT, id3TagBytes)
            val buffer = ByteArray(target)
            prefix.copyInto(buffer, 0, 0, prefixRead)
            var total = prefixRead
            while (total < buffer.size) {
                val n = stream.read(buffer, total, buffer.size - total)
                if (n <= 0) break
                total += n
            }
            if (total == buffer.size) buffer else buffer.copyOf(total)
        }
    }

    /** 按 ID3 头声明的标签大小决定读取长度，避免大封面后的 USLT 被固定 512KB 截断。 */
    internal fun id3ReadSize(prefix: ByteArray): Int {
        if (prefix.size < 10 ||
            prefix[0] != 'I'.code.toByte() ||
            prefix[1] != 'D'.code.toByte() ||
            prefix[2] != '3'.code.toByte()
        ) return HEAD_LIMIT
        val declared = syncSafe(prefix[6], prefix[7], prefix[8], prefix[9])
        return (10L + declared).coerceAtMost(MAX_ID3_TAG_BYTES.toLong()).toInt().coerceAtLeast(HEAD_LIMIT)
    }

    private fun parseId3(b: ByteArray): String? {
        if (b.size < 10 || b[0] != 'I'.code.toByte() || b[1] != 'D'.code.toByte() ||
            b[2] != '3'.code.toByte()
        ) return null
        val version = b[3].toInt() and 0xFF
        val tagSize = syncSafe(b[6], b[7], b[8], b[9])
        if (tagSize <= 0) return null
        val end = minOf(10L + tagSize, b.size.toLong()).toInt()
        var pos = 10
        while (pos + 10 <= end) {
            val id = String(b, pos, 4, Charsets.US_ASCII)
            // 全零表示 padding 起点，后面不会再有有效帧。
            if (id == "\u0000\u0000\u0000\u0000") break
            // 单个损坏帧不能终止整次扫描：逐字节重新同步到下一个合法 ID3 帧头，
            // 避免 big APIC 之后的 USLT 被前面的坏帧吞掉。
            if (!ID3_FRAME_ID.matches(id)) {
                pos++
                continue
            }
            val frameSize = if (version >= 4) {
                syncSafe(b[pos + 4], b[pos + 5], b[pos + 6], b[pos + 7])
            } else {
                be32(b, pos + 4)
            }
            if (frameSize <= 0 || pos + 10L + frameSize > end) {
                pos++
                continue
            }
            val dataOff = pos + 10
            if (id == "USLT") {
                decodeUslt(b, dataOff, frameSize)?.let { return it }
            }
            pos += 10 + frameSize
        }
        return null
    }

    private fun decodeUslt(b: ByteArray, off: Int, len: Int): String? {
        if (len < 4) return null
        val encoding = b[off].toInt() and 0xFF
        var p = off + 4
        val end = off + len
        when (encoding) {
            1, 2 -> {
                while (p + 1 < end) {
                    if (b[p] == 0.toByte() && b[p + 1] == 0.toByte()) {
                        p += 2
                        break
                    }
                    p += 2
                }
            }
            else -> {
                while (p < end && b[p] != 0.toByte()) p++
                p++
            }
        }
        if (p >= end) return null
        val text = when (encoding) {
            0 -> String(b, p, end - p, Charsets.ISO_8859_1)
            1 -> String(b, p, end - p, Charsets.UTF_16)
            2 -> String(b, p, end - p, Charsets.UTF_16BE)
            3 -> String(b, p, end - p, Charsets.UTF_8)
            else -> String(b, p, end - p, Charsets.UTF_8)
        }
        return text.trim('\u0000', ' ', '\n', '\r').takeIf { it.isNotBlank() }
    }

    private fun parseFlac(b: ByteArray): String? {
        if (b.size < 42 || String(b, 0, 4, Charsets.US_ASCII) != "fLaC") return null
        var pos = 4
        while (pos + 4 <= b.size) {
            val head = b[pos].toInt() and 0xFF
            val type = head and 0x7F
            val last = head and 0x80 != 0
            val len = ((b[pos + 1].toInt() and 0xFF) shl 16) or
                ((b[pos + 2].toInt() and 0xFF) shl 8) or
                (b[pos + 3].toInt() and 0xFF)
            val bodyOff = pos + 4
            if (len < 0 || bodyOff + len > b.size) break
            if (type == 4) return parseVorbisComment(b, bodyOff, bodyOff + len)
            pos = bodyOff + len
            if (last) break
        }
        return null
    }

    private fun parseVorbisComment(b: ByteArray, off: Int, end: Int): String? {
        var p = off
        if (p + 4 > end) return null
        val vendorLen = le32(b, p)
        p += 4 + vendorLen
        if (p + 4 > end) return null
        val count = le32(b, p)
        p += 4
        if (count < 0 || count > 4096) return null
        var lyrics: String? = null
        var i = 0
        while (i < count) {
            if (p + 4 > end) break
            val len = le32(b, p)
            p += 4
            if (len < 0 || p + len > end) break
            val field = String(b, p, len, Charsets.UTF_8)
            p += len
            val key = field.substringBefore('=')
            if (key.equals("UNSYNCEDLYRICS", ignoreCase = true) ||
                key.equals("LYRICS", ignoreCase = true)
            ) {
                field.substringAfter('=', "").takeIf { it.isNotBlank() }?.let { lyrics = it }
            }
            i++
        }
        return lyrics?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun syncSafe(a: Byte, b: Byte, c: Byte, d: Byte): Int =
        ((a.toInt() and 0x7F) shl 21) or
            ((b.toInt() and 0x7F) shl 14) or
            ((c.toInt() and 0x7F) shl 7) or
            (d.toInt() and 0x7F)

    private fun be32(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun le32(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)
}
