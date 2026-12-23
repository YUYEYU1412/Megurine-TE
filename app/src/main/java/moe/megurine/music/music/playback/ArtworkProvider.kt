package moe.megurine.music.music.playback
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.HttpClient
import moe.megurine.music.music.store.AppCache
import moe.megurine.music.music.store.CoverOverrideStore
import moe.megurine.music.music.store.LocalArtwork

class ArtworkProvider : ContentProvider() {
    internal companion object {
        // 必须与 AndroidManifest 中 ArtworkProvider 的 authorities 一致（applicationId = moe.megurine.music.te）
        private const val AUTHORITY = "moe.megurine.music.te.artwork"
        private const val DIR = AppCache.ARTWORK_DIR
        private const val UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"

        private val failed = ConcurrentHashMap.newKeySet<String>()

        internal fun clearFailures() {
            failed.clear()
            LocalArtwork.clearMissing()
        }

        fun artworkUri(url: String, size: Int = 1200): Uri? {
            if (url.isBlank()) return null
            // 本地封面的私有 "localart:" 地址不能直接给系统媒体通知，转成 content URI。
            if (LocalArtwork.isLocalArt(url)) {
                return Uri.Builder()
                    .scheme("content")
                    .authority(AUTHORITY)
                    .appendPath("local")
                    .appendQueryParameter("src", url)
                    .build()
            }
            if (!url.startsWith("http", ignoreCase = true)) return null
            return Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath("direct")
                .appendQueryParameter("size", size.toString())
                .appendQueryParameter("url", url)
                .build()
        }

        fun artworkUri(song: Song, size: Int = 1200): Uri? {
            val override = CoverOverrideStore.get(song)
            return artworkUri(override.ifBlank { song.cover.ifBlank { song.picId } }, size)
        }

        /** 无封面时给系统媒体卡片使用的内置占位封面，避免回退成 app 图标。 */
        fun placeholderUri(): Uri = Uri.Builder()
            .scheme("content")
            .authority(AUTHORITY)
            .appendPath("placeholder")
            .build()

        private fun placeholderFile(context: Context): File? {
            val target = File(fileDir(context), "placeholder.png")
            if (target.isFile && target.length() > 0L) return target
            return runCatching {
                context.assets.open("cover_placeholder.png").use { input ->
                    target.outputStream().use { input.copyTo(it) }
                }
                target
            }.getOrNull()
        }

        private fun fileDir(context: Context): File =
            File(context.cacheDir, DIR).apply { if (!exists()) mkdirs() }

        private const val MAX_FILES = 400
        private const val MAX_BYTES = 120L * 1024 * 1024

        private fun enforceBudget(context: Context) {
            val dir = fileDir(context)
            val files = dir.listFiles()?.sortedBy { it.lastModified() } ?: return
            if (files.isEmpty()) return
            var count = files.size
            var total = files.sumOf { it.length() }
            if (count <= MAX_FILES && total <= MAX_BYTES) return

            for (f in files) {
                if (count - 1 >= MAX_FILES || total - f.length() >= MAX_BYTES) {
                    total -= f.length()
                    count -= 1
                    f.delete()
                } else break
            }
        }

        private fun cacheKey(picId: String, size: Int): String {
            val digest = MessageDigest.getInstance("MD5")
                .digest("$picId@$size".toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        private fun download(url: String, timeoutMs: Int = 15_000): ByteArray? =
            HttpClient.bytes(
                url, timeoutMs, timeoutMs,
                mapOf("User-Agent" to UA),
            )

        private fun materialize(context: Context, url: String, size: Int): File? {
            if (url.isBlank() || !url.startsWith("http", ignoreCase = true)) return null

            val key = cacheKey(url, size)
            if (failed.contains(key)) return null

            val target = File(fileDir(context), key)
            if (target.exists() && target.length() > 0L) return target

            enforceBudget(context)
            val bytes = download(url)?.takeIf { it.size >= 1024 }
            if (bytes == null) {
                failed.add(key)
                return null
            }
            return runCatching {
                target.writeBytes(bytes)
                target
            }.getOrNull()
        }
    }

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String = "image/*"

    override fun query(
        uri: Uri,
        projection: Array<out String?>?,
        selection: String?,
        selectionArgs: Array<out String?>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String?>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String?>?,
    ): Int = 0

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (mode != "r") return null
        val context = context ?: return null
        if (uri.path == "/placeholder" || uri.lastPathSegment == "placeholder") {
            val file = placeholderFile(context) ?: return null
            return runCatching {
                AssetFileDescriptor(
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY),
                    0, file.length(),
                )
            }.getOrNull()
        }
        if (uri.path == "/local" || uri.lastPathSegment == "local") {
            val src = uri.getQueryParameter("src") ?: return null
            // 无内嵌封面时回退到内置占位图，系统媒体卡片才不会退化成 app 图标。
            val file = LocalArtwork.fileFor(context, src) ?: placeholderFile(context) ?: return null
            return runCatching {
                AssetFileDescriptor(
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY),
                    0, file.length(),
                )
            }.getOrNull()
        }
        val picId = uri.getQueryParameter("url")
            ?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.takeIf { it.isNotBlank() && it != "direct" }
            ?: return null
        val size = uri.getQueryParameter("size")?.toIntOrNull()?.coerceIn(128, 2048) ?: 1200
        val file = materialize(context, picId, size) ?: return null
        val pfd = runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }.getOrNull() ?: return null
        return AssetFileDescriptor(pfd, 0, file.length())
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? =
        openAssetFile(uri, mode)?.parcelFileDescriptor
}
