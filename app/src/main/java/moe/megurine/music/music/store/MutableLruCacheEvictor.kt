package moe.megurine.music.music.store
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheSpan
import java.util.TreeSet

internal class MutableLruCacheEvictor(initialMaxBytes: Long) : CacheEvictor {
    @Volatile private var maxBytes: Long = initialMaxBytes.coerceAtLeast(0L)

    private val leastRecentlyUsed = TreeSet<CacheSpan> { a, b ->
        val delta = a.lastTouchTimestamp - b.lastTouchTimestamp
        if (delta == 0L) a.compareTo(b) else if (delta < 0L) -1 else 1
    }

    private var currentSize: Long = 0L

    fun setLimit(bytes: Long) {
        maxBytes = bytes.coerceAtLeast(0L)
    }

    override fun requiresCacheSpanTouches(): Boolean = true

    override fun onCacheInitialized() = Unit

    override fun onStartFile(cache: Cache, key: String, startPosition: Long, maxLength: Long) {
        if (maxLength >= 0L) evict(cache, maxLength)
    }

    @Synchronized
    override fun onSpanAdded(cache: Cache, span: CacheSpan) {
        leastRecentlyUsed.add(span)
        currentSize += span.length
        evict(cache, 0L)
    }

    @Synchronized
    override fun onSpanRemoved(cache: Cache, span: CacheSpan) {
        leastRecentlyUsed.remove(span)
        currentSize -= span.length
    }

    @Synchronized
    override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan) {
        onSpanRemoved(cache, oldSpan)
        onSpanAdded(cache, newSpan)
    }

    @Synchronized
    private fun evict(cache: Cache, extraBytes: Long) {
        while (currentSize + extraBytes > maxBytes && leastRecentlyUsed.isNotEmpty()) {
            cache.removeSpan(leastRecentlyUsed.first())
        }
    }
}
