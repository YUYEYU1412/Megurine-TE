package moe.megurine.music.music.store
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.util.Locale
import kotlin.math.min
import moe.megurine.music.music.api.ByteRead

data class BasicTags(val title: String?, val artist: String?, val album: String?) {
    companion object {
        val EMPTY = BasicTags(null, null, null)
    }
}

object LocalTagReader {
    private const val HEAD_LIMIT = 512 * 1024
    private const val WAV_TAIL_LIMIT = 4 * 1024 * 1024
    private val APE_MAGIC = "APETAGEX".toByteArray(Charsets.ISO_8859_1)
    private val ID3_CHUNK_UPPER = "ID3 ".toByteArray(Charsets.ISO_8859_1)
    private val ID3_CHUNK_LOWER = "id3 ".toByteArray(Charsets.ISO_8859_1)

    fun read(head: ByteArray, ext: String): BasicTags {
        if (head.size < 4) return BasicTags.EMPTY
        return when (ext.lowercase()) {
            "mp3" -> parseId3(head)
            "flac" -> parseFlac(head)
            else -> BasicTags.EMPTY
        }
    }

    fun readFile(file: File): BasicTags {
        // WAV 的文字标签可能写在尾部 APE tag 或 id3 chunk 里，头部 512KB 读不到。
        if (file.extension.equals("wav", ignoreCase = true)) return readWav(file)
        return runCatching { FileInputStream(file).use { it.readNBytes(HEAD_LIMIT) } }
            .getOrDefault(ByteArray(0))
            .let { read(it, file.extension) }
    }

    /**
     * WAV 尾部标签来自多种写入器：
     * - 标准 `id3 ` RIFF chunk：jaudiotagger 能读；
     * - APE tag（部分转档工具）：jaudiotagger 遇到非标准 RIFF chunk 会直接放弃整个尾部；
     * - 自定义 `ID3 ` chunk 内嵌 ID3v2：jaudiotagger 同样容易跳过。
     * 因此先自研解析尾部字节，缺失字段再用 jaudiotagger 兜底并合并。
     */
    private fun readWav(file: File): BasicTags {
        val raw = readWavTail(file)
        if (raw.isComplete()) return raw
        val viaJaudio = readViaJaudiotagger(file)
        return BasicTags(
            raw.title ?: viaJaudio.title,
            raw.artist ?: viaJaudio.artist,
            raw.album ?: viaJaudio.album,
        )
    }

    private fun BasicTags.isComplete(): Boolean =
        !title.isNullOrBlank() && !artist.isNullOrBlank() && !album.isNullOrBlank()

    private fun readWavTail(file: File): BasicTags {
        if (!file.isFile) return BasicTags.EMPTY
        val total = file.length()
        if (total <= 0L) return BasicTags.EMPTY
        val offset = (total - WAV_TAIL_LIMIT).coerceAtLeast(0L)
        val tail = runCatching {
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(offset)
                ByteArray((total - offset).toInt()).also { raf.readFully(it) }
            }
        }.getOrNull() ?: return BasicTags.EMPTY

        var tags = parseApeTags(tail)
        if (!tags.isComplete()) {
            val id3 = parseWavId3Text(tail)
            tags = BasicTags(
                tags.title ?: id3.title,
                tags.artist ?: id3.artist,
                tags.album ?: id3.album,
            )
        }
        return tags
    }

    /** 解析 WAV 尾部的 APE tag（TITLE / ARTIST / ALBUM）。 */
    private fun parseApeTags(tail: ByteArray): BasicTags {
        val footer = lastIndexOf(tail, APE_MAGIC) ?: return BasicTags.EMPTY
        if (footer + 32 > tail.size) return BasicTags.EMPTY
        val tagSize = le32(tail, footer + 12)
        if (tagSize <= 32L || tagSize > tail.size) return BasicTags.EMPTY
        var p = (footer + 32L - tagSize).toInt()
        if (p < 0) return BasicTags.EMPTY
        // 有些文件同时带 header 和 footer，有些只有 footer。
        if (p + 8 <= tail.size && sameBytes(tail, p, APE_MAGIC)) p += 32
        val end = footer
        val count = le32(tail, footer + 16)
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        repeat(count.coerceIn(0, 256)) {
            if (p + 8 > end) return@repeat
            val valueSize = le32(tail, p)
            p += 8 // size + flags
            val zero = indexOfZero(tail, p, end)
            if (zero < 0) return@repeat
            val key = String(tail, p, zero - p, Charsets.UTF_8)
            val valueStart = zero + 1
            if (valueSize < 0 || valueStart + valueSize > end) return@repeat
            p = valueStart + valueSize
            val value = String(tail, valueStart, valueSize, Charsets.UTF_8)
                .trim('\u0000').trim()
                .takeIf { it.isNotBlank() } ?: return@repeat
            when (key.uppercase(Locale.ROOT)) {
                "TITLE" -> if (title == null) title = value
                "ARTIST" -> if (artist == null) artist = value
                "ALBUM" -> if (album == null) album = value
            }
        }
        return BasicTags(title, artist, album)
    }

    /** 解析 WAV 尾部 `ID3 `/`id3 ` chunk 里的 ID3v2 文本帧。 */
    private fun parseWavId3Text(tail: ByteArray): BasicTags {
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var from = 0
        while (from + 8 <= tail.size) {
            val upper = indexOf(tail, ID3_CHUNK_UPPER, from)
            val lower = indexOf(tail, ID3_CHUNK_LOWER, from)
            val at = when {
                upper < 0 -> lower
                lower < 0 -> upper
                else -> minOf(upper, lower)
            }
            if (at < 0) break
            val version = tail.getOrNull(at + 11)?.toInt()?.and(0xFF) ?: 0
            var pos = at + 8
            // chunk 内容通常直接是 `ID3` 同步头；跳过 10 字节 ID3v2 header。
            if (pos + 3 <= tail.size && tail[pos] == 'I'.code.toByte() &&
                tail[pos + 1] == 'D'.code.toByte() && tail[pos + 2] == '3'.code.toByte()
            ) {
                pos += 10
            }
            val found = parseId3TextFrames(tail, pos, version)
            if (title == null) title = found.title
            if (artist == null) artist = found.artist
            if (album == null) album = found.album
            from = at + 4
        }
        return BasicTags(title, artist, album)
    }

    private fun parseId3TextFrames(b: ByteArray, start: Int, version: Int): BasicTags {
        var pos = start
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        while (pos + 10 <= b.size) {
            val id = String(b, pos, 4, Charsets.ISO_8859_1)
            if (id.any { it.code !in 33..126 }) break
            val frameSize = if (version >= 4) ByteRead.synchsafe(b, pos + 4) else ByteRead.beInt(b, pos + 4, 4)
            val dataStart = pos + 10
            if (frameSize <= 0 || dataStart + frameSize > b.size) break
            if (frameSize > 1) {
                val enc = b[dataStart].toInt() and 0xFF
                val text = decodeText(b, dataStart + 1, dataStart + frameSize, enc)
                if (text.isNotBlank()) {
                    when (id) {
                        "TIT2", "TT2" -> if (title == null) title = text
                        "TPE1", "TP1" -> if (artist == null) artist = text
                        "TALB", "TAL" -> if (album == null) album = text
                    }
                }
            }
            pos = dataStart + frameSize
        }
        return BasicTags(title, artist, album)
    }

    private fun sameBytes(b: ByteArray, off: Int, needle: ByteArray): Boolean {
        if (off + needle.size > b.size) return false
        for (i in needle.indices) if (b[off + i] != needle[i]) return false
        return true
    }

    private fun indexOf(b: ByteArray, needle: ByteArray, from: Int): Int {
        var i = from.coerceAtLeast(0)
        while (i + needle.size <= b.size) {
            if (sameBytes(b, i, needle)) return i
            i++
        }
        return -1
    }

    private fun lastIndexOf(b: ByteArray, needle: ByteArray): Int? {
        var i = b.size - needle.size
        while (i >= 0) {
            if (sameBytes(b, i, needle)) return i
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

    private fun le32(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun readViaJaudiotagger(file: File): BasicTags = runCatching {
        val tag = AudioFileIO.read(file).tag ?: return@runCatching BasicTags.EMPTY
        fun field(key: FieldKey) = runCatching { tag.getFirst(key) }
            .getOrNull()?.takeIf { it.isNotBlank() }?.trim()
        BasicTags(field(FieldKey.TITLE), field(FieldKey.ARTIST), field(FieldKey.ALBUM))
    }.getOrDefault(BasicTags.EMPTY)

    private fun parseId3(b: ByteArray): BasicTags {
        if (b.size < 10 || b[0] != 'I'.code.toByte() ||
            b[1] != 'D'.code.toByte() || b[2] != '3'.code.toByte()
        ) return BasicTags.EMPTY
        val major = b[3].toInt() and 0xFF
        if (major !in 2..4) return BasicTags.EMPTY

        var pos = 10
        val flags = b[5].toInt() and 0xFF
        if (major >= 3 && (flags and 0x40) != 0 && pos + 4 <= b.size) {
            val ext = if (major == 4) ByteRead.synchsafe(b, pos) else ByteRead.beInt(b, pos, 4)
            pos += 4 + ext
        }

        val idLen = if (major == 2) 3 else 4
        val sizeLen = if (major == 2) 3 else 4
        val headerLen = idLen + sizeLen + if (major == 2) 0 else 2

        var title: String? = null
        var artist: String? = null
        var album: String? = null

        while (pos + headerLen <= b.size) {
            var allZero = true
            for (i in 0 until idLen) {
                if (b[pos + i].toInt() != 0) { allZero = false; break }
            }
            if (allZero) break

            val id = String(b, pos, idLen, Charsets.ISO_8859_1)
            val size = when (major) {
                4 -> ByteRead.synchsafe(b, pos + idLen)
                3 -> ByteRead.beInt(b, pos + idLen, 4)
                else -> ByteRead.beInt(b, pos + idLen, 3)
            }
            val dataStart = pos + headerLen
            if (size <= 0 || dataStart > b.size) break

            val key = when (id) {
                "TIT2", "TT2" -> 1
                "TPE1", "TP1" -> 2
                "TALB", "TAL" -> 3
                else -> 0
            }
            if (key != 0 && dataStart < b.size) {
                val enc = b[dataStart].toInt() and 0xFF
                val end = min(dataStart + size, b.size)
                val text = decodeText(b, dataStart + 1, end, enc)
                when (key) {
                    1 -> if (title.isNullOrBlank()) title = text
                    2 -> if (artist.isNullOrBlank()) artist = text
                    3 -> if (album.isNullOrBlank()) album = text
                }
            }

            pos = dataStart + size
            if (!title.isNullOrBlank() && !artist.isNullOrBlank() && !album.isNullOrBlank()) break
        }
        return BasicTags(
            title?.takeIf { it.isNotBlank() }?.trim(),
            artist?.takeIf { it.isNotBlank() }?.trim(),
            album?.takeIf { it.isNotBlank() }?.trim(),
        )
    }

    private fun decodeText(b: ByteArray, start: Int, end: Int, enc: Int): String {
        if (start >= end) return ""
        return try {
            when (enc) {
                0 -> String(b, start, end - start, Charsets.ISO_8859_1)
                1 -> {
                    var s = start
                    var cs = Charsets.UTF_16LE
                    if (end - start >= 2) {
                        if (b[s] == 0xFF.toByte() && b[s + 1] == 0xFE.toByte()) {
                            cs = Charsets.UTF_16LE; s += 2
                        } else if (b[s] == 0xFE.toByte() && b[s + 1] == 0xFF.toByte()) {
                            cs = Charsets.UTF_16BE; s += 2
                        }
                    }
                    String(b, s, end - s, cs)
                }
                2 -> String(b, start, end - start, Charsets.UTF_16BE)
                3 -> String(b, start, end - start, Charsets.UTF_8)
                else -> String(b, start, end - start, Charsets.ISO_8859_1)
            }.trim('\u0000').trim()
        } catch (_: Throwable) {
            ""
        }
    }

    private fun parseFlac(b: ByteArray): BasicTags {
        if (b.size < 8 || String(b, 0, 4, Charsets.ISO_8859_1) != "fLaC") return BasicTags.EMPTY
        var pos = 4
        while (pos + 4 <= b.size) {
            val type = b[pos].toInt() and 0x7F
            val len = ByteRead.beInt(b, pos + 1, 3)
            val body = pos + 4
            if (body + len > b.size) break
            if (type == 4) {
                var p = body
                p += 4 + ByteRead.leInt(b, p)
                if (p + 4 > b.size) break
                val count = ByteRead.leInt(b, p)
                p += 4
                var title: String? = null
                var artist: String? = null
                var album: String? = null
                repeat(min(count, 256).coerceAtLeast(0)) {
                    if (p + 4 > b.size) return@repeat
                    val l = ByteRead.leInt(b, p)
                    p += 4
                    if (l < 0 || p + l > b.size) return@repeat
                    val entry = String(b, p, l, Charsets.UTF_8)
                    p += l
                    val eq = entry.indexOf('=')
                    if (eq > 0) {
                        when (entry.substring(0, eq).uppercase()) {
                            "TITLE" -> if (title == null) title = entry.substring(eq + 1)
                            "ARTIST" -> if (artist == null) artist = entry.substring(eq + 1)
                            "ALBUM" -> if (album == null) album = entry.substring(eq + 1)
                        }
                    }
                }
                return BasicTags(title, artist, album)
            }
            pos = body + len
        }
        return BasicTags.EMPTY
    }
}
