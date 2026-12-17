package moe.megurine.music.music
import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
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
import org.json.JSONArray
import org.json.JSONObject

object LocalLibrary {
    private const val CACHE_FILE = "local_library.json"
    private const val CACHE_VERSION = 2
    private const val UNKNOWN = "未知"
    private const val UNKNOWN_TAG = "<unknown>"
    private const val CUSTOM_FOLDER_MAX_DEPTH = 8

    private val AUDIO_EXT = setOf(
        "mp3", "flac", "m4a", "aac", "ogg", "oga", "opus", "wav",
        "mp4", "m4b", "amr", "3gp", "ac3",
    )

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
        bitDepth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
                ?.toIntOrNull() ?: 0
        } else {
            0
        },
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
        if (!file.isFile) return
        val generation = ++dataGeneration
        initScope.launch {
            val loaded = runCatching {
                val root = JSONObject(file.readText())
                if (root.optInt("version", 0) != CACHE_VERSION) return@runCatching null
                val arr = root.optJSONArray("songs") ?: JSONArray()
                val list = (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.let { songFromJson(it) }
                        ?.takeIf { song -> song.id.isNotBlank() && song.localUri.isNotBlank() && song.source == "local" }
                        ?.let { song -> restoreLocalFileMetadata(app, song) }
                }
                root.optLong("savedAt", 0L) to list
            }.getOrNull() ?: return@launch
            if (generation != dataGeneration) return@launch
            _songs.value = loaded.second
            _lastScanAt.value = loaded.first
            persist(app, loaded.second)
        }
    }

    private fun restoreLocalFileMetadata(app: Context, song: Song): Song {
        if (song.fileSizeBytes > 0L && song.addedAtMs > 0L) return song
        val uri = runCatching { Uri.parse(song.localUri) }.getOrNull() ?: return song
        var size = song.fileSizeBytes
        var added = song.addedAtMs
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
        return if (size == song.fileSizeBytes && added == song.addedAtMs) {
            song
        } else {
            song.copy(fileSizeBytes = size, addedAtMs = added)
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.getExternalVolumeNames(app).toList()
                } else {
                    listOf("external")
                }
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

        val folderColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            MediaStore.Audio.Media.DATA
        }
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
                val title = clean(if (titleCol >= 0) c.getString(titleCol) else null)
                    ?: displayName.substringBeforeLast('.', displayName).ifBlank { "未知歌曲" }
                val artist = clean(if (artistCol >= 0) c.getString(artistCol) else null)
                val album = clean(if (albumCol >= 0) c.getString(albumCol) else null)
                val folderRaw = if (folderCol >= 0) c.getString(folderCol).orEmpty() else ""
                val folderPath = when {
                    folderRaw.isBlank() -> ""
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                        volumeRoot(volume).trimEnd('/') + "/" + folderRaw.trim('/')
                    else -> File(folderRaw).parent.orEmpty()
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
        val tags = runCatching {
            app.contentResolver.openInputStream(uri)?.use { input ->
                LocalTagReader.read(input.readNBytes(512 * 1024), ext)
            }
        }.getOrNull()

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

    private fun persist(app: Context, list: List<Song>) {
        runCatching {
            val root = JSONObject()
                .put("version", CACHE_VERSION)
                .put("savedAt", System.currentTimeMillis())
                .put("songs", JSONArray().also { arr -> list.forEach { arr.put(it.toJson()) } })
            val target = File(app.filesDir, CACHE_FILE)
            val temp = File(app.filesDir, "$CACHE_FILE.tmp")
            temp.writeText(root.toString())
            if (!temp.renameTo(target)) {
                target.delete()
                temp.renameTo(target)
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

    fun read(context: Context, url: String): ByteArray? {
        val localUri = Uri.decode(url.removePrefix(PREFIX))
        if (localUri.isBlank()) return null
        val dir = File(context.cacheDir, DIR).apply { if (!exists()) mkdirs() }
        val target = File(dir, digest(localUri) + ".img")
        if (target.isFile && target.length() > 0L) {
            runCatching { target.setLastModified(System.currentTimeMillis()) }.let {}
            return runCatching { target.readBytes() }.getOrNull()
        }
        val bytes = extract(context, localUri) ?: return null
        runCatching { target.writeBytes(bytes) }.let {}
        prune(dir)
        return bytes
    }

    private fun digest(key: String): String =
        MessageDigest.getInstance("MD5").digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun extract(context: Context, localUri: String): ByteArray? = runCatching {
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
            runCatching { retriever.release() }
        }
    }.getOrNull()?.takeIf { it.size in 1024..(8 * 1024 * 1024) }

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
