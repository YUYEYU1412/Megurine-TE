package moe.megurine.music.ui.player
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import moe.megurine.music.music.store.CoverLoader
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.ui.theme.extractArtworkColor

internal object PlayerArtwork {
    private val cache = object : LruCache<String, Pair<ImageBitmap, AlbumPalette?>>(4) {
        override fun sizeOf(key: String, value: Pair<ImageBitmap, AlbumPalette?>): Int = 1
    }
    private val seedCache = object : LruCache<String, Color>(8) {
        override fun sizeOf(key: String, value: Color): Int = 1
    }
    private val loadMutex = Mutex()

    fun clear() {
        cache.evictAll()
        seedCache.evictAll()
    }

    fun peek(url: String?): Pair<ImageBitmap, AlbumPalette?>? =
        url?.takeIf { it.isNotBlank() }?.let { cache.get(it) }

    suspend fun load(url: String?): Pair<ImageBitmap, AlbumPalette?>? {
        if (url.isNullOrBlank()) return null
        cache.get(url)?.let { return it }
        return loadMutex.withLock {
            cache.get(url)?.let { return@withLock it }
            val bitmap = runCatching {
                withContext(Dispatchers.Default) {
                    CoverLoader.load(url, maxSize = CoverSize.LARGE.decode, foreground = true)
                }
            }.getOrNull() ?: return@withLock null
            val palette = withContext(Dispatchers.Default) {
                runCatching { AlbumPaletteExtractor.paletteOf(bitmap.asAndroidBitmap()) }.getOrNull()
            }
            (bitmap to palette).also { cache.put(url, it) }
        }
    }

    suspend fun seed(url: String?): Color? {
        if (url.isNullOrBlank()) return null
        seedCache.get(url)?.let { return it }
        val bitmap = load(url)?.first ?: return null
        val seed = withContext(Dispatchers.Default) {
            runCatching { bitmap.asAndroidBitmap().extractArtworkColor() }.getOrNull()
        } ?: return null
        seedCache.put(url, seed)
        return seed
    }

    suspend fun prefetch(url: String?) {
        load(url)
    }
}
