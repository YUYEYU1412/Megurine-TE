package moe.megurine.music.music.store
import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.SongText
import moe.megurine.music.music.playback.PlaybackFormats
import org.json.JSONArray
import org.json.JSONObject
import org.jaudiotagger.audio.AudioFileIO

object LocalLibrary {
    private const val CACHE_FILE = "local_library.json"
    // v5：WAV 尾部 APE tag / 自定义 ID3 chunk 的文字标签改用自研解析器读取，强制重扫刷新曲库缓存。
    private const val CACHE_VERSION = 5
    private const val MAX_CACHE_BYTES = 32L * 1024 * 1024
    private const val UNKNOWN = "未知"
    private const val UNKNOWN_TAG = "<unknown>"
    private const val CUSTOM_FOLDER_MAX_DEPTH = 8

    private val AUDIO_EXT = PlaybackFormats.extensions

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning

    private val _scannedCount = MutableStateFlow(0)
    val scannedCount: StateFlow<Int> = _scannedCount

    private val _lastScanAt = MutableStateFlow(0L)
    val lastScanAt: StateFlow<Long> = _lastScanAt

    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var dataGeneration = 0

    private fun isAudio(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in AUDIO_EXT

    private data class AudioProps(
        val bitrateKbps: Int,
        val sampleRateHz: Int,
        val bitDepth: Int,
        val mime: String = "",
    )

    private val LOSSLESS_EXT = setOf("flac", "wav", "wave", "ape", "aif", "aiff", "alac")

    private val LOSSLESS_MIME = setOf(
        "audio/aiff", "audio/alac", "audio/ape", "audio/flac", "audio/wav",
        "audio/x-aiff", "audio/x-alac", "audio/x-ape", "audio/x-flac", "audio/x-wav",
    )

    private fun extractAudioProps(retriever: MediaMetadataRetriever): AudioProps = AudioProps(
        bitrateKbps = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            ?.toIntOrNull()?.div(1000) ?: 0,
        sampleRateHz = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
            ?.toIntOrNull() ?: 0,
        bitDepth = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
            ?.toIntOrNull() ?: 0,
        mime = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
            ?.lowercase().orEmpty(),
    )

    private fun readAudioProps(app: Context, uri: Uri): AudioProps {
        val retriever = MediaMetadataRetriever()
        val props = runCatching {
            retriever.setDataSource(app, uri)
            extractAudioProps(retriever)
        }.getOrDefault(AudioProps(0, 0, 0))
        runCatching { retriever.release() }.let {}
        return props
    }

    private fun qualityLabelOf(name: String, props: AudioProps): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        val lossless = ext in LOSSLESS_EXT || props.mime in LOSSLESS_MIME
        return when {
            lossless && props.bitDepth >= 24 && props.sampleRateHz >= 44_100 -> "Hi-Res"
            lossless -> "SQ"
            props.bitrateKbps >= 320 -> "HQ"
            else -> ""
        }
    }

    private fun isRawTier(props: AudioProps): Boolean =
        props.bitDepth >= 32 && props.sampleRateHz >= 192_000

    private fun clean(value: String?): String? = value
        ?.trim()
        ?.takeIf { it.isNotBlank() && !it.equals(UNKNOWN_TAG, ignoreCase = true) }

    fun init(context: Context) {
        val app = context.applicationContext
        val file = File(app.filesDir, CACHE_FILE)
        if (file.isFile && file.length() > MAX_CACHE_BYTES) {
            backupCorruptCache(file)
            return
        }
        val generation = ++dataGeneration
        initScope.launch {
            val loaded = if (file.isFile) runCatching {
                val root = JSONObject(file.readText())
                if (root.optInt("version", 0) != CACHE_VERSION) return@runCatching null
                val arr = root.optJSONArray("songs") ?: JSONArray()
                val list = (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.let { songFromJson(it) }
                        ?.takeIf { song -> song.id.isNotBlank() && song.localUri.isNotBlank() && song.source == "local" }
                        ?.let { song -> restoreLocalFileMetadata(app, song) }
                }
                root.optLong("savedAt", 0L) to list
            }.getOrNull() else null
            if (loaded == null) {
                if (file.isFile) backupCorruptCache(file)
                // 无缓存或缓存版本升级（如 CACHE_VERSION 提升以修复 WAV 标签读取）：
                // 自动按当前设置重扫一次，避免曲库停留在旧的错误数据上。
                val settings = MusicLibrary.settings.value
                val customFolders = (settings.scanFolders + settings.downloadTreeUri)
                    .filter { it.isNotBlank() }.distinct()
                scan(
                    context = app,
                    skipShortAudio = settings.skipShortAudio,
                    customFolders = customFolders,
                    shortAudioMinSeconds = settings.shortAudioMinSeconds,
                )
                return@launch
            }
            if (generation != dataGeneration) return@launch
            _songs.value = loaded.second
            _lastScanAt.value = loaded.first
            persist(app, loaded.second)
        }
    }

    private fun restoreLocalFileMetadata(app: Context, song: Song): Song {
        val uri = runCatching { Uri.parse(song.localUri) }.getOrNull() ?: return song
        var result = song
        // 旧缓存兼容：WAV 尾部 id3 标签在旧版本只读头部，歌名存成文件名、歌手存成「未知」。
        // 以「歌手未知」为触发条件，用 jaudiotagger 重读并修正。
        if (result.artists.firstOrNull() == UNKNOWN) {
            readTagsFromUriViaTemp(app, uri)?.let { tags ->
                if (!tags.title.isNullOrBlank() || !tags.artist.isNullOrBlank()) {
                    result = result.copy(
                        name = clean(tags.title) ?: result.name,
                        artists = clean(tags.artist)
                            ?.let { SongText.splitArtists(it) }
                            ?.ifEmpty { null }
                            ?: result.artists,
                        album = clean(tags.album) ?: result.album,
                    )
                }
            }
        }
        if (result.fileSizeBytes > 0L && result.addedAtMs > 0L) return result
        var size = result.fileSizeBytes
        var added = result.addedAtMs
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val file = uri.path?.let(::File)
            if (size <= 0L && file?.isFile == true) size = file.length()
            if (added <= 0L && file != null) added = file.lastModified()
        } else {
            runCatching {
                app.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (!c.moveToFirst()) return@use
                    val sizeCol = c.getColumnIndex(OpenableColumns.SIZE)
                    if (size <= 0L && sizeCol >= 0 && !c.isNull(sizeCol)) {
                        size = c.getLong(sizeCol)
                    }
                    val addedCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
                    if (added <= 0L && addedCol >= 0 && !c.isNull(addedCol)) {
                        added = c.getLong(addedCol) * 1000L
                    }
                }
            }.let {}
        }
        return if (size == result.fileSizeBytes && added == result.addedAtMs) {
            result
        } else {
            result.copy(fileSizeBytes = size, addedAtMs = added)
        }
    }

    suspend fun scan(
        context: Context,
        skipShortAudio: Boolean = false,
        customFolders: List<String> = emptyList(),
        shortAudioMinSeconds: Int = 30,
    ): Int = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val minDurationMs = shortAudioMinSeconds.coerceIn(15, 90) * 1000L
        dataGeneration++
        _scanning.value = true
        _scannedCount.value = 0
        try {
            val found = LinkedHashMap<String, Song>()

            val volumes = runCatching {
                MediaStore.getExternalVolumeNames(app).toList()
            }.getOrDefault(listOf("external"))

            for (volume in volumes) {
                runCatching { collectVolume(app, volume, found, skipShortAudio, minDurationMs) }.let {}
                _scannedCount.value = found.size
            }

            for (raw in customFolders) {
                runCatching { collectTree(app, raw, found, skipShortAudio, minDurationMs) }.let {}
                _scannedCount.value = found.size
            }

            val list = found.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            _songs.value = list
            _lastScanAt.value = System.currentTimeMillis()
            persist(app, list)
            list.size
        } finally {
            _scanning.value = false
        }
    }

    fun clear() {
        dataGeneration++
        _songs.value = emptyList()
        _scannedCount.value = 0
        _lastScanAt.value = 0L
    }

    fun removeByUris(context: Context, uris: Set<String>) {
        if (uris.isEmpty()) return
        val list = _songs.value.filterNot { it.localUri in uris }
        if (list.size == _songs.value.size) return
        dataGeneration++
        _songs.value = list
        persist(context.applicationContext, list)
    }

    private fun collectVolume(
        app: Context,
        volume: String,
        out: MutableMap<String, Song>,
        skipShortAudio: Boolean,
        minDurationMs: Long,
    ) {
        val collection = MediaStore.Audio.Media.getContentUri(volume)

        val folderColumn = MediaStore.Audio.Media.RELATIVE_PATH
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DISPLAY_NAME,
            folderColumn,
        )
        val cursor = app.contentResolver.query(collection, projection, null, null, null) ?: return
        cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val durCol = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val sizeCol = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val addedCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val nameCol = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val folderCol = c.getColumnIndex(folderColumn)

            while (c.moveToNext()) {
                val displayName = if (nameCol >= 0) c.getString(nameCol).orEmpty() else ""
                if (displayName.isNotEmpty() && !isAudio(displayName)) continue
                val duration = if (durCol >= 0) c.getLong(durCol) else 0L
                if (duration <= 0L) continue
                if (skipShortAudio && duration < minDurationMs) continue

                val id = c.getLong(idCol)
                val uri = ContentUris.withAppendedId(collection, id)
                val props = readAudioProps(app, uri)
                if (isRawTier(props)) continue
                var title = clean(if (titleCol >= 0) c.getString(titleCol) else null)
                    ?: displayName.substringBeforeLast('.', displayName).ifBlank { "未知歌曲" }
                var artist = clean(if (artistCol >= 0) c.getString(artistCol) else null)
                var album = clean(if (albumCol >= 0) c.getString(albumCol) else null)
                // MediaScanner 读不到 WAV 尾部 id3 chunk，MediaStore 里 title 退化成文件名、
                // artist 是 <unknown>。标签明显缺失时用 jaudiotagger 从文件重读覆盖。
                if (artist.isNullOrBlank()) {
                    readTagsFromUriViaTemp(app, uri)?.let { real ->
                        if (!real.artist.isNullOrBlank()) {
                            artist = clean(real.artist)
                            title = clean(real.title) ?: title
                            if (!real.album.isNullOrBlank()) album = clean(real.album)
                        }
                    }
                }
                val folderRaw = if (folderCol >= 0) c.getString(folderCol).orEmpty() else ""
                val folderPath = if (folderRaw.isBlank()) {
                    ""
                } else {
                    volumeRoot(volume).trimEnd('/') + "/" + folderRaw.trim('/')
                }

                val song = Song(
                    id = "local:${uri}",
                    name = title,
                    artists = SongText.splitArtists(artist.orEmpty()).ifEmpty { listOf(UNKNOWN) },
                    album = album ?: UNKNOWN,
                    picId = "",
                    lyricId = "",
                    durationMs = duration,
                    source = "local",
                    cover = LocalArtwork.uriFor(uri.toString()),
                    localUri = uri.toString(),
                    folderPath = folderPath,
                    fileSizeBytes = if (sizeCol >= 0) c.getLong(sizeCol) else 0L,
                    bitrateKbps = props.bitrateKbps,
                    sampleRateHz = props.sampleRateHz,
                    bitDepth = props.bitDepth,
                    qualityLabel = qualityLabelOf(displayName, props),
                    addedAtMs = if (addedCol >= 0) c.getLong(addedCol) * 1000L else 0L,
                )
                out.putIfAbsent(identity(song), song)
            }
        }
    }

    private fun volumeRoot(volume: String): String = when (volume.lowercase()) {
        "external", "external_primary" -> "/storage/emulated/0"
        else -> "/storage/$volume"
    }

    private fun identity(song: Song): String =
        "${song.name.lowercase()}|${song.album.lowercase()}|${song.durationMs}"

    private fun collectTree(
        app: Context,
        treeUri: String,
        out: MutableMap<String, Song>,
        skipShortAudio: Boolean,
        minDurationMs: Long,
    ) {
        val root = runCatching { DocumentFile.fromTreeUri(app, Uri.parse(treeUri)) }.getOrNull()
            ?: return
        walk(app, root, out, skipShortAudio, 0, minDurationMs, treeRootPath(Uri.parse(treeUri)))
    }

    private fun treeRootPath(uri: Uri): String {
        val documentId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
            ?: return ""
        val separator = documentId.indexOf(':')
        if (separator <= 0) return ""
        val volume = documentId.substring(0, separator)
        val path = Uri.decode(documentId.substring(separator + 1)).trim('/')
        val root = volumeRoot(volume)
        return if (path.isEmpty()) root else "$root/$path"
    }

    private fun walk(
        app: Context,
        dir: DocumentFile,
        out: MutableMap<String, Song>,
        skipShortAudio: Boolean,
        depth: Int,
        minDurationMs: Long,
        dirPath: String,
    ) {
        if (depth > CUSTOM_FOLDER_MAX_DEPTH) return
        val children = runCatching { dir.listFiles() }.getOrDefault(emptyArray())
        for (doc in children) {
            if (doc.isDirectory) {
                val name = doc.name.orEmpty()
                val childPath = if (dirPath.isEmpty()) "" else "$dirPath/$name"
                walk(app, doc, out, skipShortAudio, depth + 1, minDurationMs, childPath)
                continue
            }
            val name = doc.name ?: continue
            if (!doc.isFile || !isAudio(name)) continue
            val uri = doc.uri
            val song = runCatching {
                buildFromDocument(app, uri, name, doc.length(), doc.lastModified(), dirPath)
            }.getOrNull() ?: continue
            if (skipShortAudio && song.durationMs in 1 until minDurationMs) continue
            out.putIfAbsent(identity(song), song)
        }
    }

    private fun buildFromDocument(
        app: Context,
        uri: Uri,
        displayName: String,
        size: Long,
        modifiedMs: Long,
        folderPath: String = "",
    ): Song? {
        val ext = displayName.substringAfterLast('.', "")
        // WAV 标签在文件尾部，且 content:// 在 scoped storage 下拿不到真实路径：
        // 复制到临时文件后交给 LocalTagReader.readFile（内部对 WAV 走 jaudiotagger）。
        val tags = if (ext.equals("wav", ignoreCase = true)) {
            readTagsFromUriViaTemp(app, uri)
        } else {
            runCatching {
                app.contentResolver.openInputStream(uri)?.use { input ->
                    LocalTagReader.read(input.readNBytes(512 * 1024), ext)
                }
            }.getOrNull()
        }

        var duration = 0L
        var props = AudioProps(0, 0, 0)
        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(app, uri)
            duration = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            props = extractAudioProps(retriever)
        }.let {}
        runCatching { retriever.release() }.let {}
        if (isRawTier(props)) return null

        val uriText = uri.toString()
        return Song(
            id = "local:$uriText",
            name = clean(tags?.title)
                ?: displayName.substringBeforeLast('.', displayName).ifBlank { "未知歌曲" },
            artists = SongText.splitArtists(clean(tags?.artist).orEmpty()).ifEmpty { listOf(UNKNOWN) },
            album = clean(tags?.album) ?: UNKNOWN,
            picId = "",
            lyricId = "",
            durationMs = duration,
            source = "local",
            cover = LocalArtwork.uriFor(uriText),
            localUri = uriText,
            folderPath = folderPath,
            fileSizeBytes = size,
            bitrateKbps = props.bitrateKbps,
            sampleRateHz = props.sampleRateHz,
            bitDepth = props.bitDepth,
            qualityLabel = qualityLabelOf(displayName, props),
            addedAtMs = modifiedMs,
        )
    }

    fun songFromUri(context: Context, uri: Uri): Song? {
        val app = context.applicationContext
        val name = queryDisplayName(app, uri)
            ?: uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null }
            ?: "未知歌曲"
        return runCatching {
            if (uri.scheme.equals("content", ignoreCase = true)) {
                buildFromDocument(app, uri, name, 0L, 0L)
            } else {
                buildFromFile(app, File(uri.path ?: name))
            }
        }.getOrNull()
    }

    private fun queryDisplayName(app: Context, uri: Uri): String? = runCatching {
        app.contentResolver.query(
            uri,
            arrayOf(MediaStore.Audio.Media.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()

    private fun buildFromFile(app: Context, file: File): Song? {
        val tags = runCatching { LocalTagReader.readFile(file) }.getOrNull()
        var duration = 0L
        var props = AudioProps(0, 0, 0)
        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(file.absolutePath)
            duration = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            props = extractAudioProps(retriever)
        }.let {}
        runCatching { retriever.release() }.let {}
        if (isRawTier(props)) return null
        val uriText = Uri.fromFile(file).toString()
        return Song(
            id = "local:$uriText",
            name = clean(tags?.title)
                ?: file.name.substringBeforeLast('.', file.name).ifBlank { "未知歌曲" },
            artists = SongText.splitArtists(clean(tags?.artist).orEmpty()).ifEmpty { listOf(UNKNOWN) },
            album = clean(tags?.album) ?: UNKNOWN,
            picId = "",
            lyricId = "",
            durationMs = duration,
            source = "local",
            cover = LocalArtwork.uriFor(uriText),
            localUri = uriText,
            fileSizeBytes = file.length(),
            bitrateKbps = props.bitrateKbps,
            sampleRateHz = props.sampleRateHz,
            bitDepth = props.bitDepth,
            qualityLabel = qualityLabelOf(file.name, props),
            addedAtMs = file.lastModified(),
        )
    }

    private fun backupCorruptCache(file: File) {
        runCatching {
            val backup = File(file.parentFile, "$CACHE_FILE.bak")
            if (backup.exists()) backup.delete()
            if (!file.renameTo(backup)) {
                backup.writeText(file.readText().take(1_048_576))
                file.delete()
            }
        }.let {}
    }

    /** 把 content:// 流复制到临时文件，再用 jaudiotagger 读尾部 id3 标签。 */
    private fun readTagsFromUriViaTemp(app: Context, uri: Uri): BasicTags? {
        val temp = File(app.cacheDir, "megurine_scan_wav_${System.nanoTime()}.wav")
        return try {
            app.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            LocalTagReader.readFile(temp)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { temp.delete() }.let {}
        }
    }

    private fun persist(app: Context, list: List<Song>) {
        runCatching {
            val root = JSONObject()
                .put("version", CACHE_VERSION)
                .put("savedAt", System.currentTimeMillis())
                .put("songs", JSONArray().also { arr -> list.forEach { arr.put(it.toJson()) } })
            val text = root.toString()
            if (text.length > MAX_CACHE_BYTES) return
            val target = File(app.filesDir, CACHE_FILE)
            val temp = File(app.filesDir, "$CACHE_FILE.tmp")
            temp.writeText(text)
            if (!temp.renameTo(target)) {
                target.delete()
                if (!temp.renameTo(target)) temp.delete()
            }
        }.let {}
    }
}

internal object LocalArtwork {
    private const val PREFIX = "localart:"
    private const val DIR = "local_art"
    private const val MAX_FILES = 512
    private const val MAX_BYTES = 96L * 1024 * 1024

    fun uriFor(localUri: String): String =
        if (localUri.isBlank()) "" else PREFIX + Uri.encode(localUri)

    fun isLocalArt(url: String): Boolean = url.startsWith(PREFIX)

    fun read(context: Context, url: String): ByteArray? =
        fileFor(context, url)?.let { runCatching { it.readBytes() }.getOrNull() }

    /** 返回本地封面的缓存文件，供 ArtworkProvider 直接提供给系统媒体通知。 */
    fun fileFor(context: Context, url: String): File? {
        val localUri = Uri.decode(url.removePrefix(PREFIX))
        if (localUri.isBlank()) return null
        val dir = File(context.cacheDir, DIR).apply { if (!exists()) mkdirs() }
        val target = File(dir, digest(localUri) + ".img")
        if (target.isFile && target.length() >= 1024L) {
            runCatching { target.setLastModified(System.currentTimeMillis()) }.let {}
            return target
        }
        val bytes = extract(context, localUri) ?: return null
        if (runCatching { target.writeBytes(bytes) }.isFailure) return null
        prune(dir)
        return target
    }

    private fun digest(key: String): String =
        MessageDigest.getInstance("MD5").digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun extract(context: Context, localUri: String): ByteArray? {
        // 主路径：MediaMetadataRetriever 能读绝大多数 MP3/FLAC/M4A 的内嵌封面。
        val viaRetriever = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                val parsed = Uri.parse(localUri)
                when {
                    parsed.scheme.isNullOrBlank() -> retriever.setDataSource(localUri)
                    parsed.scheme.equals("file", ignoreCase = true) ->
                        retriever.setDataSource(parsed.path.orEmpty())
                    else -> retriever.setDataSource(context, parsed)
                }
                retriever.embeddedPicture
            } finally {
                runCatching { retriever.release() }.let {}
            }
        }.getOrNull()
        val primary = viaRetriever?.takeIf { it.size in 1024..(8 * 1024 * 1024) }
        if (primary != null) return primary

        // 兜底 1：WAV 尾部「ID3 」chunk 的 APIC。content:// uri 不含 .wav 扩展名，
        // 所以不能靠文件名判断，统一在 retriever 失败后尝试自研解析（非 WAV 会自然返回 null）。
        val id3Art = extractWavId3Artwork(context, localUri)
        if (id3Art != null) return id3Art

        // 兜底 2：jaudiotagger 解析其余容器/标签格式。
        return extractViaJaudiotagger(context, localUri)
    }

    /**
     * 从 WAV 文件的 RIFF chunk 中定位「ID3 」chunk，解析其中的 ID3v2.3/2.4 帧，
     * 提取 APIC（内嵌封面）。jaudiotagger 对 WAVE 容器里的 ID3 chunk 支持不稳定，
     * 这里直接按字节解析，稳定读取尾部标签写入器写入的封面。
     */
    private fun extractWavId3Artwork(context: Context, localUri: String): ByteArray? {
        val parsed = runCatching { Uri.parse(localUri) }.getOrNull() ?: return null
        val temp = File(context.cacheDir, "megurine_wavtag_${System.nanoTime()}.audio")
        return try {
            val input = when (parsed.scheme?.lowercase()) {
                "file" -> parsed.path?.takeIf { it.isNotBlank() }?.let(::File)?.inputStream()
                "content" -> context.contentResolver.openInputStream(parsed)
                null, "" -> File(localUri).takeIf { it.isFile }?.inputStream()
                else -> null
            } ?: return null
            input.use { it.copyTo(temp.outputStream()) }
            // 只读尾部，避免几十 MB 的 WAV 整块进内存。
            val total = temp.length()
            val offset = (total - TAIL_SCAN_BYTES).coerceAtLeast(0L)
            java.io.RandomAccessFile(temp, "r").use { raf ->
                raf.seek(offset)
                val len = (total - offset).toInt()
                val tail = ByteArray(len)
                raf.readFully(tail)
                parseId3ApicFromWavTail(tail)
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { temp.delete() }.let {}
        }
    }

    /** 在 WAV 尾部字节里找「ID3 」chunk，遍历 ID3v2 帧返回第一个 APIC 图片数据。 */
    private fun parseId3ApicFromWavTail(tail: ByteArray): ByteArray? {
        var searchFrom = 0
        while (searchFrom + 10 <= tail.size) {
            // 不同写入器会用 `ID3 ` 或 `id3 ` 两种 RIFF chunk 名，必须都认。
            val upper = indexOf(tail, ID3_CHUNK_MAGIC, searchFrom)
            val lower = indexOf(tail, ID3_CHUNK_MAGIC_LOWER, searchFrom)
            val id3At = when {
                upper < 0 -> lower
                lower < 0 -> upper
                else -> minOf(upper, lower)
            }
            if (id3At < 0) return null
            // chunk 头：'ID3 ' + 4 字节小端 size，后面是 ID3v2 header 'ID3'
            val version = (tail.getOrNull(id3At + 11)?.toInt() ?: 0) and 0xFF
            var pos = id3At + 8
            // 有些文件 chunk 后直接是 'ID3' 同步头，有些没有；检查并跳过。
            if (pos + 3 <= tail.size && tail[pos] == 'I'.code.toByte() &&
                tail[pos + 1] == 'D'.code.toByte() && tail[pos + 2] == '3'.code.toByte()
            ) {
                pos += 10 // 'ID3' + version(2) + flags(1) + size(4)
            } else {
                // 没有同步头，pos 已是帧起始前的 header 结尾；按 10 字节 header 处理
                pos += 0
            }
            val apic = parseId3v2Frames(tail, pos, version)
            if (apic != null) return apic
            searchFrom = id3At + 4
        }
        return null
    }

    private fun parseId3v2Frames(data: ByteArray, start: Int, version: Int): ByteArray? {
        var pos = start
        val end = data.size
        while (pos + 10 <= end) {
            val id = String(data, pos, 4, Charsets.ISO_8859_1)
            if (id.all { it == '\u0000' }) return null
            if (id.any { it.code !in 33..126 }) return null
            val frameSize = if (version >= 4) {
                synchSafe(data, pos + 4)
            } else {
                ((data[pos + 4].toInt() and 0xFF) shl 24) or
                    ((data[pos + 5].toInt() and 0xFF) shl 16) or
                    ((data[pos + 6].toInt() and 0xFF) shl 8) or
                    (data[pos + 7].toInt() and 0xFF)
            }
            if (frameSize <= 0 || pos + 10 + frameSize > end) return null
            if (id == "APIC") {
                val pic = data.copyOfRange(pos + 10, pos + 10 + frameSize)
                return artworkFromApic(pic)
            }
            pos += 10 + frameSize
        }
        return null
    }

    /** APIC 帧内容：encoding(1) + mime(到0) + picType(1) + desc(到0) + image bytes */
    private fun artworkFromApic(pic: ByteArray): ByteArray? {
        if (pic.size < 5) return null
        var p = 1 // encoding
        while (p < pic.size && pic[p] != 0.toByte()) p++ // mime
        p++ // mime null
        if (p + 1 >= pic.size) return null
        p++ // picture type
        // description 以 0 结尾；编码 0/3 用单字节 0，1/2 用双字节 0 0
        val enc = pic[0].toInt()
        if (enc == 1 || enc == 2) {
            while (p + 1 < pic.size && !(pic[p] == 0.toByte() && pic[p + 1] == 0.toByte())) p += 2
            p += 2
        } else {
            while (p < pic.size && pic[p] != 0.toByte()) p++
            p++
        }
        if (p >= pic.size) return null
        val image = pic.copyOfRange(p, pic.size)
        return image.takeIf { it.size in 1024..(8 * 1024 * 1024) }
    }

    private fun synchSafe(data: ByteArray, at: Int): Int =
        ((data[at].toInt() and 0x7F) shl 21) or
            ((data[at + 1].toInt() and 0x7F) shl 14) or
            ((data[at + 2].toInt() and 0x7F) shl 7) or
            (data[at + 3].toInt() and 0x7F)

    private fun indexOf(data: ByteArray, needle: ByteArray, from: Int): Int {
        var i = from
        while (i + needle.size <= data.size) {
            var match = true
            for (j in needle.indices) {
                if (data[i + j] != needle[j]) { match = false; break }
            }
            if (match) return i
            i++
        }
        return -1
    }

    private val ID3_CHUNK_MAGIC = "ID3 ".toByteArray(Charsets.ISO_8859_1)
    private val ID3_CHUNK_MAGIC_LOWER = "id3 ".toByteArray(Charsets.ISO_8859_1)
    private const val TAIL_SCAN_BYTES = 2L * 1024 * 1024

    private fun extractViaJaudiotagger(context: Context, localUri: String): ByteArray? {
        val parsed = runCatching { Uri.parse(localUri) }.getOrNull() ?: return null
        val temp = File(context.cacheDir, "megurine_art_${System.nanoTime()}.audio")
        return try {
            val input = when (parsed.scheme?.lowercase()) {
                "file" -> parsed.path?.takeIf { it.isNotBlank() }?.let(::File)?.inputStream()
                "content" -> context.contentResolver.openInputStream(parsed)
                null, "" -> File(localUri).takeIf { it.isFile }?.inputStream()
                else -> null
            } ?: return null
            input.use { it.copyTo(temp.outputStream()) }
            val audio = AudioFileIO.read(temp)
            audio.tag?.firstArtwork?.binaryData?.takeIf { it.size in 1024..(8 * 1024 * 1024) }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { temp.delete() }.let {}
        }
    }

    private fun prune(dir: File) {
        val files = dir.listFiles()?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        var count = files.size
        for (file in files) {
            if (count <= MAX_FILES && total <= MAX_BYTES) break
            total -= file.length()
            count--
            runCatching { file.delete() }.let {}
        }
    }
}
