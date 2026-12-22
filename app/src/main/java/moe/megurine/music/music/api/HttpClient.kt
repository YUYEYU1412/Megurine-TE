package moe.megurine.music.music.api
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response

internal object HttpClient {
    const val DEFAULT_CONNECT_MS = 12_000
    const val DEFAULT_READ_MS = 15_000

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()

            .connectionPool(ConnectionPool(8, 5L, TimeUnit.MINUTES))
            .connectTimeout(DEFAULT_CONNECT_MS.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(DEFAULT_READ_MS.toLong(), TimeUnit.MILLISECONDS)
            .writeTimeout(DEFAULT_READ_MS.toLong(), TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    internal fun clientFor(
        connectMs: Int = DEFAULT_CONNECT_MS,
        readMs: Int = DEFAULT_READ_MS,
        writeMs: Int = readMs,
    ): OkHttpClient =
        if (connectMs == DEFAULT_CONNECT_MS && readMs == DEFAULT_READ_MS && writeMs == DEFAULT_READ_MS) {
            client
        } else {
            client.newBuilder()
                .connectTimeout(connectMs.toLong(), TimeUnit.MILLISECONDS)
                .readTimeout(readMs.toLong(), TimeUnit.MILLISECONDS)
                .writeTimeout(writeMs.toLong(), TimeUnit.MILLISECONDS)
                .build()
        }

    private val imageClient: OkHttpClient by lazy {
        client.newBuilder()
            .dispatcher(
                Dispatcher().apply {
                    maxRequests = 64
                    maxRequestsPerHost = 16
                },
            )
            .connectionPool(ConnectionPool(32, 5L, TimeUnit.MINUTES))
            .build()
    }

    private val sourceClient: OkHttpClient by lazy {
        client.newBuilder()
            .dispatcher(
                Dispatcher().apply {
                    maxRequests = 32
                    maxRequestsPerHost = 8
                },
            )
            .connectionPool(ConnectionPool(32, 5L, TimeUnit.MINUTES))
            .build()
    }

    private fun mediaTypeOf(headers: Map<String, String>): MediaType? =
        headers.entries
            .firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
            ?.value
            ?.let { runCatching { MediaType.parse(it) }.getOrNull() }

    private inline fun <T> execute(
        url: String,
        method: String,
        connectMs: Int,
        readMs: Int,
        headers: Map<String, String>,
        body: String? = null,
        client: OkHttpClient? = null,
        onError: T,
        block: (Response) -> T,
    ): T {
        if (url.isBlank()) return onError
        return try {
            val builder = Request.Builder().url(url).method(
                method,
                body?.let { RequestBody.create(mediaTypeOf(headers), it) },
            )
            headers.forEach { (k, v) -> builder.header(k, v) }
            val http = client ?: clientFor(connectMs, readMs)
            http.newCall(builder.build()).execute().use { response ->
                if (response.isSuccessful) block(response) else onError
            }
        } catch (_: Throwable) {
            onError
        }
    }

    fun text(
        url: String,
        connectMs: Int = DEFAULT_CONNECT_MS,
        readMs: Int = DEFAULT_READ_MS,
        headers: Map<String, String> = emptyMap(),
    ): String? = execute(url, "GET", connectMs, readMs, headers, onError = null) { response ->
        response.body()?.string()
    }

    fun sourceText(url: String, headers: Map<String, String> = emptyMap()): String? =
        execute(url, "GET", DEFAULT_CONNECT_MS, DEFAULT_READ_MS, headers, client = sourceClient, onError = null) { response ->
            response.body()?.string()
        }

    fun post(
        url: String,
        body: String,
        connectMs: Int = DEFAULT_CONNECT_MS,
        readMs: Int = DEFAULT_READ_MS,
        headers: Map<String, String> = emptyMap(),
    ): String? = execute(url, "POST", connectMs, readMs, headers, body = body, onError = null) { response ->
        response.body()?.string()
    }

    fun probeMedia(
        url: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 2_500,
    ): Boolean {
        if (url.isBlank()) return false
        val probeClient = clientFor(timeoutMs, timeoutMs, timeoutMs)
        return try {
            val builder = Request.Builder().url(url).get().header("Range", "bytes=0-0")
            headers.forEach { (k, v) -> builder.header(k, v) }
            probeClient.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) return false
                val stream = response.body()?.byteStream() ?: return false
                stream.use { it.read() }
                true
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun bytes(
        url: String,
        connectMs: Int = DEFAULT_CONNECT_MS,
        readMs: Int = DEFAULT_READ_MS,
        headers: Map<String, String> = emptyMap(),
    ): ByteArray? = execute(url, "GET", connectMs, readMs, headers, onError = null) { response ->
        response.body()?.bytes()
    }

    fun imageBytes(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): ByteArray? {
        if (url.isBlank()) return null
        return try {
            val builder = Request.Builder().url(url).get()
            headers.forEach { (k, v) -> builder.header(k, v) }
            imageClient.newCall(builder.build()).execute().use { response ->
                if (response.isSuccessful) response.body()?.bytes() else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun imageBounds(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): Pair<Int, Int>? {
        if (url.isBlank()) return null
        return try {
            val builder = Request.Builder().url(url).get()
            headers.forEach { (k, v) -> builder.header(k, v) }
            imageClient.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) return null
                val stream = response.body()?.byteStream() ?: return null
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                stream.use { BitmapFactory.decodeStream(it, null, options) }
                val width = options.outWidth
                val height = options.outHeight
                if (width > 0 && height > 0) width to height else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun downloadTo(
        url: String,
        target: File,
        connectMs: Int = DEFAULT_CONNECT_MS,
        readMs: Int = DEFAULT_READ_MS,
        headers: Map<String, String> = emptyMap(),
    ): Int = try {
        val builder = Request.Builder().url(url).get()
        headers.forEach { (k, v) -> builder.header(k, v) }
        clientFor(connectMs, readMs).newCall(builder.build()).execute().use { response ->
            if (response.isSuccessful) {
                response.body()?.byteStream()?.use { input ->
                    target.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
                }
            }
            response.code()
        }
    } catch (_: Throwable) {
        -1
    }
}
