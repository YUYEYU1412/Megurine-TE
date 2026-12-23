package moe.megurine.music.music.playback
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.C
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.SimpleCache
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import moe.megurine.music.MegurineApp
import moe.megurine.music.music.api.StreamApi
import moe.megurine.music.music.api.WebDavApi
import moe.megurine.music.music.store.AppCache
import moe.megurine.music.music.store.MusicLibrary
import moe.megurine.music.music.store.MutableLruCacheEvictor

object MediaCache {
    private const val TAG = "MegurineStream"
    private const val DIR_NAME = AppCache.MEDIA_DIR

    private const val UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"

    @Volatile private var cache: SimpleCache? = null
    @Volatile private var appContext: Context? = null
    @Volatile private var evictor: MutableLruCacheEvictor? = null
    private val trimScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val trimScheduled = AtomicBoolean(false)

    private fun ensureContext(context: Context) {
        if (appContext == null) appContext = context.applicationContext
    }

    @Synchronized
    private fun cache(context: Context): SimpleCache {
        cache?.let { return it }
        val dir = File(context.applicationContext.cacheDir, DIR_NAME)
        val limit = AppCache.maxBytes(context)
        val createdEvictor = MutableLruCacheEvictor(limit)
        val created = SimpleCache(
            dir,
            createdEvictor,
            StandaloneDatabaseProvider(context.applicationContext),
        )
        evictor = createdEvictor
        cache = created
        return created
    }

    fun setLimit(context: Context, bytes: Long) {
        ensureContext(context)
        evictor?.setLimit(bytes)
        if (!trimScheduled.compareAndSet(false, true)) return
        trimScope.launch {
            delay(300)
            runCatching { trimToLimit(context.applicationContext) }.let {}
            trimScheduled.set(false)
        }
    }

    fun reloadForNewLimit(context: Context) = setLimit(context, AppCache.maxBytes(context))

    private fun trimToLimit(context: Context) {
        val current = cache(context)
        val limit = AppCache.maxBytes(context)
        val spans = runCatching { current.keys.flatMap { key -> current.getCachedSpans(key) } }
            .getOrDefault(emptyList())
        var total = spans.sumOf { it.length }
        if (total <= limit) return
        spans.sortedBy { it.lastTouchTimestamp }.forEach { span ->
            if (total <= limit) return@forEach
            runCatching { current.removeSpan(span) }.let {}
            total -= span.length
        }
    }

    fun dataSourceFactory(context: Context): DataSource.Factory {
        ensureContext(context)
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(UA)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)

        val webdavHttp = DefaultHttpDataSource.Factory()
            .setUserAgent(UA)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(30_000)

        val upstream = DefaultDataSource.Factory(
            context.applicationContext,
            GdStreamDataSource.Factory(http, webdavHttp),
        )

        val cached = CacheDataSource.Factory()
            .setCache(cache(context))
            .setUpstreamDataSourceFactory(upstream)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        return LocalAwareDataSource.Factory(context.applicationContext, cached, upstream)
    }

    fun usageBytes(context: Context): Long {
        ensureContext(context)
        return runCatching { cache(context).cacheSpace }.getOrDefault(0L)
    }

    fun removeByLocalUris(context: Context, uris: Collection<String>) {
        if (uris.isEmpty()) return
        ensureContext(context)
        runCatching {
            val c = cache(context)
            c.keys.toList().forEach { key ->
                if (key in uris) c.removeResource(key)
            }
        }.let {}
    }

    fun clear(context: Context) {
        ensureContext(context)

        runCatching {
            val c = cache(context)
            c.keys.toList().forEach { key -> c.removeResource(key) }
        }.let {}
        clearSuspects(context)
        StreamApi.clearHttpCache()
    }

    fun removeVirtualKey(context: Context, key: String) {
        ensureContext(context)
        runCatching {
            val c = cache(context)

            c.removeResource(key)
            if (key in c.keys) {
                val normalized = cacheKeyOf(key)
                if (normalized != key) c.removeResource(normalized)
            }
            if (key in c.keys || cacheKeyOf(key) in c.keys) {
                val target = Uri.parse(key)
                val id = target.getQueryParameter("id") ?: return@runCatching
                val br = target.getQueryParameter("br")
                val source = target.getQueryParameter("source")
                c.keys.toList().forEach { candidate ->
                    val parsed = runCatching { Uri.parse(candidate) }.getOrNull() ?: return@forEach
                    if (parsed.getQueryParameter("id") == id &&
                        parsed.getQueryParameter("br") == br &&
                        parsed.getQueryParameter("source") == source
                    ) {
                        c.removeResource(candidate)
                    }
                }
            }
        }.let {}
    }

    private const val SUSPECT_PREFS = "stream_suspect"
    private const val SUSPECT_KEY = "keys"

    @Volatile private var suspectKeys: MutableSet<String>? = null

    private fun suspectSet(context: Context): MutableSet<String> {
        suspectKeys?.let { return it }
        synchronized(this) {
            suspectKeys?.let { return it }
            val stored = context.applicationContext
                .getSharedPreferences(SUSPECT_PREFS, Context.MODE_PRIVATE)
                .getStringSet(SUSPECT_KEY, null)
                .orEmpty()
            val set = HashSet(stored)
            suspectKeys = set
            return set
        }
    }

    private fun persistSuspects(context: Context, set: MutableSet<String>) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(SUSPECT_PREFS, Context.MODE_PRIVATE)
                .edit().putStringSet(SUSPECT_KEY, HashSet(set)).apply()
        }.let {}
    }

    private fun cacheKeyOf(uri: String): String =
        runCatching { Uri.parse(uri).toString() }.getOrDefault(uri)

    fun markSuspect(context: Context, uri: String) {
        ensureContext(context)
        val set = suspectSet(context)
        synchronized(this) {
            if (set.add(cacheKeyOf(uri))) persistSuspects(context, set)
        }
    }

    fun clearSuspect(context: Context, uri: String) {
        ensureContext(context)
        val set = suspectSet(context)
        synchronized(this) {
            if (set.remove(cacheKeyOf(uri))) persistSuspects(context, set)
        }
    }

    fun isSuspect(context: Context, uri: String): Boolean =
        suspectSet(context).contains(cacheKeyOf(uri))

    private fun clearSuspects(context: Context) {
        synchronized(this) {
            suspectKeys = HashSet()
            runCatching {
                context.applicationContext
                    .getSharedPreferences(SUSPECT_PREFS, Context.MODE_PRIVATE)
                    .edit().clear().apply()
            }.let {}
        }
    }

    private class GdStreamDataSource(
        private val upstreamFactory: DataSource.Factory,
        private val webdavFactory: DataSource.Factory,
    ) : DataSource {
        private var delegate: DataSource? = null
        private var listener: TransferListener? = null

        private var streamId: String? = null
        private var streamBr: Int = 0
        private var streamSource: String = ""
        private var bytesRemainingCheck: Long = C.LENGTH_UNSET.toLong()

        override fun addTransferListener(listener: TransferListener) {
            this.listener = listener
            delegate?.addTransferListener(listener)
        }

        private fun attach(dataSource: DataSource): DataSource {
            listener?.let { dataSource.addTransferListener(it) }
            delegate = dataSource
            return dataSource
        }

        override fun open(dataSpec: DataSpec): Long {
            streamId = null
            bytesRemainingCheck = C.LENGTH_UNSET.toLong()
            val uri = dataSpec.uri
            if (WebDavApi.isCloudUrl(uri.toString())) {
                val headers = WebDavApi.authorizationHeader()
                    ?.let { mapOf("Authorization" to it) }.orEmpty()
                return attach(webdavFactory.createDataSource())
                    .open(dataSpec.buildUpon().setHttpRequestHeaders(headers).build())
            }
            if (!uri.toString().contains("types=url", ignoreCase = true)) {
                return attach(upstreamFactory.createDataSource()).open(dataSpec)
            }
            val id = uri.getQueryParameter("id")
            val br = uri.getQueryParameter("br")?.toIntOrNull() ?: 320
            val source = uri.getQueryParameter("source").orEmpty()
            if (id.isNullOrBlank()) {
                return attach(upstreamFactory.createDataSource()).open(dataSpec)
            }

            fun totalAudioSize(ds: DataSource): Long {
                val headers = ds.responseHeaders
                for ((k, v) in headers) {
                    if (k.equals("Content-Range", ignoreCase = true)) {
                        val total = v.firstOrNull()?.substringAfterLast('/')
                            ?.trim()?.toLongOrNull()
                        if (total != null && total > 0L) return total
                    }
                }
                return headers.entries
                    .firstOrNull { it.key.equals("Content-Length", ignoreCase = true) }
                    ?.value?.firstOrNull()?.trim()?.toLongOrNull() ?: 0L
            }

            fun openResolved(real: String): Long {
                val ds = attach(upstreamFactory.createDataSource())
                val extra = StreamApi.streamHeaders(id, br, source)
                val target = dataSpec.buildUpon().setUri(Uri.parse(real))
                if (extra.isNotEmpty()) target.setHttpRequestHeaders(extra)
                val opened = ds.open(target.build())

                val length = if (opened >= 0L && dataSpec.length >= 0L) {
                    minOf(opened, dataSpec.length)
                } else {
                    opened
                }
                val type = ds.responseHeaders.entries
                    .firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
                    ?.value?.firstOrNull().orEmpty()
                if (type.contains("text/html", true) || type.contains("application/json", true)) {
                    ds.close()
                    delegate = null
                    throw IOException("非音频响应: $type")
                }

                val total = totalAudioSize(ds)
                if (total > 0L) {
                    val stored = StreamApi.storedStreamSizeFor(id, br, source)
                    if (stored != total) StreamApi.rememberStreamSize(id, br, source, total)
                    if (stored > 0L && stored != total) {
                        ds.close()
                        delegate = null
                        MediaCache.removeVirtualKey(MegurineApp.instance, uri.toString())
                        MediaCache.markSuspect(MegurineApp.instance, uri.toString())
                        StreamApi.invalidateStreamUrl(id, br, source)
                        throw IOException("上游文件已更换: $stored -> $total")
                    }
                }

                if (total > 0L && dataSpec.length == C.LENGTH_UNSET.toLong()) {
                    val cacheKey = uri.toString()
                    val indexed = runCatching {
                        ContentMetadata.getContentLength(
                            cache(MegurineApp.instance).getContentMetadata(cacheKey),
                        )
                    }.getOrDefault(C.LENGTH_UNSET.toLong())
                    if (indexed != C.LENGTH_UNSET.toLong() && indexed != total) {
                        runCatching {
                            val mutations = ContentMetadataMutations()
                            mutations.remove(ContentMetadata.KEY_CONTENT_LENGTH)
                            cache(MegurineApp.instance)
                                .applyContentMetadataMutations(cacheKey, mutations)
                        }.let {}
                        MediaCache.markSuspect(MegurineApp.instance, cacheKey)
                    }
                }

                if (length > 0L) {
                    streamId = id
                    streamBr = br
                    streamSource = source
                    bytesRemainingCheck = length
                }
                return length
            }

            val title = uri.getQueryParameter("title").orEmpty()
            val artist = uri.getQueryParameter("artist").orEmpty()
            val album = uri.getQueryParameter("album").orEmpty()
            val preferredPlugin = uri.getQueryParameter("sp").orEmpty()
            val real = resolveBlocking(id, br, source, title, artist, album, preferredPlugin)
            if (real.isNullOrBlank()) {
                // 虚拟地址 musicfree.local 不能直接交给 ExoPlayer 联网，否则只会报误导性的 UnknownHostException。
                throw IOException("无法解析在线播放地址: id=$id source=$source br=$br title=$title artist=$artist")
            }
            return try {
                openResolved(real)
            } catch (e: Exception) {
                Log.e(TAG, "open resolved stream failed: $real", e)
                StreamApi.invalidateStreamUrl(id, br, source)
                val fresh = resolveBlocking(id, br, source, title, artist, album, preferredPlugin)
                if (fresh.isNullOrBlank()) throw e
                openResolved(fresh)
            }
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val result = delegate?.read(buffer, offset, length)
                ?: throw IOException("DataSource 尚未打开")
            if (bytesRemainingCheck != C.LENGTH_UNSET.toLong()) {
                if (result == C.RESULT_END_OF_INPUT) {
                    val id = streamId
                    if (id != null) StreamApi.invalidateStreamUrl(id, streamBr, streamSource)
                    throw IOException("上游提前断流，还差 $bytesRemainingCheck 字节")
                }
                bytesRemainingCheck -= result
                if (bytesRemainingCheck <= 0L) bytesRemainingCheck = C.LENGTH_UNSET.toLong()
            }
            return result
        }

        override fun getUri(): Uri = delegate?.uri ?: Uri.EMPTY

        override fun getResponseHeaders(): Map<String, List<String>> =
            delegate?.responseHeaders ?: emptyMap()

        override fun close() {
            delegate?.close()
            delegate = null
        }

        class Factory(
            private val upstreamFactory: DataSource.Factory,
            private val webdavFactory: DataSource.Factory,
        ) : DataSource.Factory {
            override fun createDataSource(): DataSource =
                GdStreamDataSource(upstreamFactory, webdavFactory)
        }
    }

    private class LocalAwareDataSource(
        private val context: Context,
        private val cachedFactory: DataSource.Factory,
        private val directFactory: DataSource.Factory,
    ) : DataSource {
        private var delegate: DataSource? = null
        private var transferListener: TransferListener? = null

        override fun addTransferListener(listener: TransferListener) {
            transferListener = listener
            delegate?.addTransferListener(listener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val scheme = dataSpec.uri.scheme?.lowercase()
            val host = dataSpec.uri.host.orEmpty()
            val liveStream = host.equals("listen.moe", ignoreCase = true) ||
                host.endsWith(".listen.moe", ignoreCase = true)

            val offlineCloud = MusicLibrary.settings.value.webdavCacheWhileListening &&
                WebDavApi.isCloudUrl(dataSpec.uri.toString())

            val suspect = MediaCache.isSuspect(context, dataSpec.uri.toString())
            val factory = if (scheme == "file" || scheme == "content" || liveStream || offlineCloud || suspect) {
                directFactory
            } else {
                cachedFactory
            }
            val ds = factory.createDataSource()
            transferListener?.let { ds.addTransferListener(it) }
            delegate = ds
            val opened = ds.open(dataSpec)

            if (suspect) MediaCache.clearSuspect(context, dataSpec.uri.toString())
            return opened
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            delegate?.read(buffer, offset, length)
                ?: throw IOException("DataSource 尚未打开")

        override fun getUri(): Uri = delegate?.uri ?: Uri.EMPTY

        override fun getResponseHeaders(): Map<String, List<String>> =
            delegate?.responseHeaders ?: emptyMap()

        override fun close() {
            delegate?.close()
            delegate = null
        }

        class Factory(
            private val context: Context,
            private val cachedFactory: DataSource.Factory,
            private val directFactory: DataSource.Factory,
        ) : DataSource.Factory {
            override fun createDataSource(): DataSource =
                LocalAwareDataSource(context, cachedFactory, directFactory)
        }
    }

    private fun resolveBlocking(
        id: String,
        br: Int,
        source: String = "",
        title: String = "",
        artist: String = "",
        album: String = "",
        preferredPlugin: String = "",
    ): String? {
        StreamApi.cachedStreamUrl(id, br, source)?.let { return it }
        return runBlocking {
            runCatching {
                if (source == StreamApi.AUTO_SOURCE) {
                    StreamApi.resolveAutoStreamUrl(id, br, title, artist, album)
                } else {
                    StreamApi.resolveStreamUrl(id, br, source, force = true, title, artist, preferredPlugin)
                }
            }.onFailure { e ->
                Log.e(
                    TAG,
                    "resolve url failed: id=$id br=$br source=$source title=$title artist=$artist sp=$preferredPlugin",
                    e,
                )
            }.getOrNull().also { url ->
                if (url.isNullOrBlank()) {
                    Log.e(
                        TAG,
                        "resolve url empty: id=$id br=$br source=$source title=$title artist=$artist sp=$preferredPlugin",
                    )
                }
            }
        }
    }
}
