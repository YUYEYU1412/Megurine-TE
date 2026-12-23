package moe.megurine.music.music.store
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import moe.megurine.music.MegurineApp
import moe.megurine.music.music.api.HttpClient
import moe.megurine.music.ui.components.MusicCoverPlaceholder
import moe.megurine.music.ui.utils.rememberSetting
import top.yukonga.miuix.kmp.theme.MiuixTheme

private class CoverDecodeLimiter {
    private val lock = Any()
    private val waiting = ArrayDeque<Request>()
    private var running = 0
    private var backgroundRunning = 0

    inner class Request internal constructor(val foreground: Boolean) {
        val ready = CompletableDeferred<Unit>()
        var submitted = false
        var started = false
        var countsAsBackground = false
    }

    fun request(foreground: Boolean): Request = Request(foreground)

    suspend fun <T> decode(foreground: Boolean, block: suspend () -> T): T =
        decode(request(foreground), block)

    suspend fun <T> decode(request: Request, block: suspend () -> T): T {
        synchronized(lock) {
            check(!request.submitted)
            request.submitted = true
            waiting.addLast(request)
            startWaitingRequests()
        }
        try {
            request.ready.await()
            return block()
        } finally {
            synchronized(lock) {
                if (request.started) {
                    running--
                    if (request.countsAsBackground) backgroundRunning--
                } else {
                    waiting.remove(request)
                }
                startWaitingRequests()
            }
        }
    }

    private fun startWaitingRequests() {
        while (running < 3) {
            val next = waiting.firstOrNull { it.foreground }
                ?: waiting.firstOrNull()?.takeIf { backgroundRunning < 2 }
                ?: return
            waiting.remove(next)
            next.started = true
            next.countsAsBackground = !next.foreground
            running++
            if (next.countsAsBackground) backgroundRunning++
            next.ready.complete(Unit)
        }
    }
}

private const val LIST_SETTLE_MS = 90L

object CoverLoader {
    private const val DISK_MAX_BYTES = 128L * 1024 * 1024
    private const val MIN_BUDGET_BYTES = 32L * 1024 * 1024
    private const val MAX_BUDGET_BYTES = 96L * 1024 * 1024

    private val budgetBytes: Int = (Runtime.getRuntime().maxMemory() / 4L)
        .coerceIn(MIN_BUDGET_BYTES, MAX_BUDGET_BYTES)
        .toInt()

    private val memory = object : LruCache<String, ImageBitmap>(budgetBytes / 2) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            value.width * value.height * 4
    }

    private val pinnedCache =
        object : LruCache<String, ImageBitmap>(budgetBytes - budgetBytes / 2) {
            override fun sizeOf(key: String, value: ImageBitmap): Int =
                value.width * value.height * 4
        }

    private val locks = ConcurrentHashMap<String, Mutex>()
    private val resolutions = ConcurrentHashMap<String, Pair<Int, Int>>()

    private val decodeLimiter = CoverDecodeLimiter()

    suspend fun resolution(url: String): Pair<Int, Int>? {
        if (url.isBlank()) return null
        resolutions[url]?.let { return it }
        return withContext(Dispatchers.IO) {
            resolutions[url]?.let { return@withContext it }
            val headers = mapOf("User-Agent" to "Mozilla/5.0 (Linux; Android 14)")
            val bounds = HttpClient.imageBounds(url, headers) ?: return@withContext null
            if (resolutions.size > 256) resolutions.clear()
            resolutions[url] = bounds
            bounds
        }
    }

    private suspend fun decodeLimited(bytes: ByteArray, maxSize: Int, foreground: Boolean): ImageBitmap? =
        decodeLimiter.decode(foreground) {
            withContext(Dispatchers.Default) { decodeBytes(bytes, maxSize) }
        }

    fun cached(url: String, maxSize: Int = 720, pinned: Boolean = false): ImageBitmap? =
        if (pinned) pinnedCache.get(key(url, maxSize)) else memory.get(key(url, maxSize))

    fun cachedBest(url: String): ImageBitmap? {
        for (size in intArrayOf(CoverSize.LARGE.decode, CoverSize.MEDIUM.decode, 720, CoverSize.SMALL.decode)) {
            (pinnedCache.get(key(url, size)) ?: memory.get(key(url, size)))?.let { return it }
        }
        return null
    }

    suspend fun load(
        url: String,
        maxSize: Int = 720,
        pinned: Boolean = false,
        foreground: Boolean = false,
    ): ImageBitmap? {
        if (url.isBlank()) return null
        val k = key(url, maxSize)
        if (pinned) pinnedCache.get(k)?.let { return it }
        memory.get(k)?.let { return it }
        return withContext(Dispatchers.IO) {
            val mutex = locks.computeIfAbsent(k) { Mutex() }
            try {
                mutex.withLock {
                    if (pinned) pinnedCache.get(k)?.let { return@withLock it }
                    memory.get(k)?.let { return@withLock it }

                    val image = readDisk(url, maxSize, foreground) ?: download(url, url, maxSize, foreground)
                    image?.also {
                        if (pinned) pinnedCache.put(k, it) else memory.put(k, it)
                    }
                }
            } finally {
                locks.remove(k, mutex)
            }
        }
    }

    suspend fun pin(url: String, maxSize: Int = CoverSize.MEDIUM.decode): ImageBitmap? =
        load(url, maxSize, pinned = true, foreground = true)

    fun clearPinned() {
        pinnedCache.evictAll()
    }

    fun clearMemory() {
        memory.evictAll()
        pinnedCache.evictAll()
    }

    fun clearDisk() {
        AppCache.deleteDir(diskDir())
    }

    fun trimMemory() {
        memory.evictAll()
        pinnedCache.evictAll()
    }

    private fun key(url: String, maxSize: Int): String = url + "@" + maxSize

    private suspend fun readDisk(cacheKey: String, maxSize: Int, foreground: Boolean): ImageBitmap? {
        val file = diskFile(cacheKey)
        if (!file.isFile || file.length() <= 0L) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null

        runCatching { file.setLastModified(System.currentTimeMillis()) }.let {}
        return decodeLimited(bytes, maxSize, foreground)
    }

    private suspend fun download(
        url: String,
        cacheKey: String,
        maxSize: Int,
        foreground: Boolean,
    ): ImageBitmap? {
        if (LocalArtwork.isLocalArt(url) || url.startsWith("file://") ||
            url.startsWith("content://") || url.startsWith("/")
        ) {
            return decodeLocal(url, maxSize, foreground)
        }
        val headers = mapOf("User-Agent" to "Mozilla/5.0 (Linux; Android 14)")
        val bytes = HttpClient.imageBytes(url, headers) ?: return null
        val image = decodeLimited(bytes, maxSize, foreground) ?: return null

        writeDisk(cacheKey, bytes)
        pruneDisk()
        return image
    }

    private fun writeDisk(cacheKey: String, bytes: ByteArray) {
        runCatching {
            val target = diskFile(cacheKey)
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(target)) {
                target.delete()
                tmp.renameTo(target)
            }
        }.let {}
    }

    private fun diskFile(url: String): File {
        val dir = diskDir()
        val digest = MessageDigest.getInstance("MD5").digest(url.toByteArray())
        val name = buildString {
            digest.forEach { b -> append(((b.toInt() and 0xff) + 0x100).toString(16).substring(1)) }
        }
        return File(dir, name)
    }

    private fun diskDir(): File =
        File(MegurineApp.instance.cacheDir, AppCache.COVER_DIR)
            .apply { if (!exists()) mkdirs() }

    private val lastPruneAt = AtomicLong(0L)

    private fun pruneDisk() {
        val now = System.currentTimeMillis()
        val last = lastPruneAt.get()
        if (now - last < 30_000L) return
        if (!lastPruneAt.compareAndSet(last, now)) return
        runCatching {
            val files = diskDir().listFiles()?.sortedBy { it.lastModified() } ?: return
            var total = files.sumOf { it.length() }
            var count = files.size
            for (f in files) {
                if (count <= 384 && total <= DISK_MAX_BYTES) break
                total -= f.length()
                count -= 1
                f.delete()
            }
        }.let {}
    }

    private suspend fun decodeLocal(url: String, maxSize: Int, foreground: Boolean): ImageBitmap? {
        val bytes = runCatching {
            val app = MegurineApp.instance
            when {
                LocalArtwork.isLocalArt(url) -> LocalArtwork.read(app, url)
                url.startsWith("content://") ->
                    app.contentResolver.openInputStream(Uri.parse(url))?.use { it.readBytes() }
                url.startsWith("file://") ->
                    File(Uri.parse(url).path.orEmpty()).readBytes()
                else -> File(url).readBytes()
            }
        }.getOrNull() ?: return null
        return decodeLimited(bytes, maxSize, foreground)
    }

    private fun decodeBytes(bytes: ByteArray, maxSize: Int): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxSize) sample *= 2
        val bmp = BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        ) ?: return null
        return bmp.asImageBitmap()
    }
}

enum class CoverSize(val request: Int, val decode: Int) {
    SMALL(150, 180),
    MEDIUM(700, 620),
    LARGE(1200, 1024),
}

@Composable
fun NetCover(
    url: String?,
    modifier: Modifier = Modifier,
    corner: Dp? = null,
    contentDescription: String? = null,
    maxSize: Int = CoverSize.MEDIUM.decode,
    pinned: Boolean = false,

    active: Boolean = true,
    placeholder: Boolean = true,
    fallbackUrl: String? = null,
    fadeIn: Boolean = true,
) {
    val radius = corner ?: rememberSetting { it.coverCornerRadius }.dp

    val cachedInitial = remember(url, maxSize, pinned) {
        url?.let { CoverLoader.cached(it, maxSize, pinned) }
    }
    var image by remember(url, maxSize, pinned) { mutableStateOf(cachedInitial) }
    // retained 必须随主图地址重置，否则切到无封面歌曲时会残留上一首歌的封面。
    var retained by remember(url, maxSize, pinned) { mutableStateOf<ImageBitmap?>(null) }
    var retainedUrl by remember(url, maxSize, pinned) { mutableStateOf<String?>(null) }
    val sourcePreview = remember(fallbackUrl) { fallbackUrl?.let(CoverLoader::cachedBest) }
    val cachedAlternative = remember(url, fadeIn) {
        if (!fadeIn) url?.let(CoverLoader::cachedBest) else null
    }
    val fallback = sourcePreview ?: cachedAlternative ?: retained.takeIf { retainedUrl != null }
    val visibleImage = image ?: fallback
    val activeState = rememberUpdatedState(active)
    LaunchedEffect(url, maxSize, pinned, active, sourcePreview, cachedAlternative, fallbackUrl) {
        if (!activeState.value) return@LaunchedEffect
        if (url == null) {
            // 没有主图：真正加载本地兜底封面，绝不留默认占位图。
            // 注意 fallbackUrl 之前只从内存缓存读（cachedBest），从不真正解码，
            // 本地封面未进过内存时就会露出剪影占位图，这是头像消失的根因。
            if (!fallbackUrl.isNullOrBlank()) {
                val fb = CoverLoader.cached(fallbackUrl, maxSize, pinned)
                    ?: CoverLoader.load(fallbackUrl, maxSize, pinned, foreground = pinned)
                if (fb != null) {
                    retained = fb
                    retainedUrl = fallbackUrl
                    return@LaunchedEffect
                }
            }
            retained = null
            retainedUrl = null
            return@LaunchedEffect
        }
        val cached = CoverLoader.cached(url, maxSize, pinned)
        if (cached != null) {
            image = cached
            retained = cached
            retainedUrl = url
            return@LaunchedEffect
        }
        if (retained == null) {
            retained = sourcePreview ?: cachedAlternative
            retainedUrl = fallbackUrl ?: url
        }
        if (!pinned) delay(LIST_SETTLE_MS)
        if (!activeState.value) return@LaunchedEffect

        repeat(if (pinned) 1 else 2) { attempt ->
            if (attempt > 0) delay(400L)
            val loaded = CoverLoader.cached(url, maxSize, pinned)
                ?: CoverLoader.load(url, maxSize, pinned, foreground = pinned)
            if (loaded != null) {
                image = loaded
                retained = loaded
                retainedUrl = url
                return@LaunchedEffect
            }
        }
        // 主图（联网头像/封面）加载失败：真正加载本地兜底封面，绝不留默认占位图。
        if (!fallbackUrl.isNullOrBlank()) {
            val fb = CoverLoader.cached(fallbackUrl, maxSize, pinned)
                ?: CoverLoader.load(fallbackUrl, maxSize, pinned, foreground = pinned)
            if (fb != null) {
                retained = fb
                retainedUrl = fallbackUrl
                return@LaunchedEffect
            }
        }
        retained = null
        retainedUrl = null
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(radius))
            .background(MiuixTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (placeholder) {
            MusicCoverPlaceholder(
                modifier = Modifier.fillMaxSize(),
                corner = radius,
            )
        }
        if (fadeIn) {
            Crossfade(
                targetState = visibleImage,
                modifier = Modifier.fillMaxSize(),
                animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
                label = "netCoverFade",
            ) { bitmap ->
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = contentDescription,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        } else {
            visibleImage?.let { bitmap ->
                Image(
                    bitmap = bitmap,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}
