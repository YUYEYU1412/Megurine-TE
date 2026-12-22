package moe.megurine.music.music.plugin
import android.annotation.SuppressLint
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import moe.megurine.music.MegurineApp
import moe.megurine.music.music.api.HttpClient
import okhttp3.MediaType
import okhttp3.Request
import okhttp3.RequestBody
import org.json.JSONArray
import org.json.JSONObject

object MusicFreeRuntime {
    private const val CALL_TIMEOUT_MS = 25_000L
    private const val SOURCE_PREFIX = "mf@"

    private const val RELOAD_BATCH_CHARS = 400_000

    private const val RELOAD_BATCH_TIMEOUT_MS = 8_000L

    private const val RELOAD_TOTAL_BUDGET_MS = 20_000L

    private const val PROBE_TIMEOUT_MS = 8_000L

    private const val SHIM_ASSET = "plugin.js"

    private const val UNWRAP_DEFAULT_JS =
        "if(m&&m.default&&typeof m.search!=='function'&&" +
            "(typeof m.default==='object'||typeof m.default==='function'))m=m.default;"

    private val seq = AtomicLong(0L)
    private val pending = ConcurrentHashMap<String, CompletableDeferred<String?>>()
    private val loadedIds = ConcurrentHashMap.newKeySet<String>()
    private val loadLock = Mutex()

    @Volatile
    private var webView: WebView? = null

    private var pageReady = CompletableDeferred<Unit>()

    private val httpScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val JS_BRIDGE = "MusicFreeHost"

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun ensureWebView(): WebView? = withContext(Dispatchers.Main) {
        webView ?: runCatching {
            val context = MegurineApp.instance.applicationContext
            val shim = runCatching {
                context.assets.open(SHIM_ASSET).bufferedReader().use { it.readText() }
            }.getOrDefault("")
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                settings.allowContentAccess = false
                settings.allowFileAccess = false
                @Suppress("DEPRECATION")
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(target: WebView?, loadedUrl: String?) {
                        val finish = {
                            runCatching { if (pageReady.isActive) pageReady.complete(Unit) }.let {}
                        }
                        if (shim.isNotBlank()) {
                            evaluateJavascript(shim, { finish() })
                        } else {
                            finish()
                        }
                    }
                }
                addJavascriptInterface(HostBridge(), JS_BRIDGE)
                loadDataWithBaseURL(
                    "https://musicfree.local/",
                    "<html><body></body></html>",
                    "text/html",
                    "utf-8",
                    null,
                )
            }
        }.getOrNull().also { webView = it }
    }

    class HostBridge {
        @JavascriptInterface
        fun resolve(callId: String, json: String?) {
            pending.remove(callId)?.let { deferred ->
                runCatching { if (deferred.isActive) deferred.complete(json) }.let {}
            }
        }

        private data class HttpResult(
            val status: Int,
            val body: String?,
            val headers: String,
            val binary: Boolean,
        )

        @JavascriptInterface
        fun httpRequest(
            callId: String,
            url: String,
            method: String,
            headersJson: String,
            body: String?,
            binary: Boolean,
        ) {
            httpScope.launch {
                val result = doHttp(url, method, headersJson, body, binary)
                val js = buildString {
                    append("window.__mfHttpResolve(")
                    append(jsString(callId)).append(',')
                    append(result.status).append(',')
                    append(if (result.body == null) "null" else jsString(result.body)).append(',')
                    append(jsString(result.headers)).append(',')
                    append(if (result.binary) "true" else "false")
                    append(')')
                }
                withContext(Dispatchers.Main) { webView?.evaluateJavascript(js, null) }
            }
        }

        private fun doHttp(
            url: String,
            method: String,
            headersJson: String,
            body: String?,
            binary: Boolean,
        ): HttpResult {
            if (url.isBlank()) return HttpResult(-1, null, "{}", false)
            return runCatching {
                val headers = runCatching { JSONObject(headersJson) }.getOrNull()
                val builder = Request.Builder().url(url)
                var contentType: String? = null
                val names = headers?.names()
                if (names != null) {
                    for (i in 0 until names.length()) {
                        val key = names.optString(i)
                        val value = headers.optString(key)
                        if (key.equals("Accept-Encoding", true)) continue
                        if (key.equals("Content-Length", true)) continue
                        if (key.equals("Content-Type", true)) contentType = value
                        builder.header(key, value)
                    }
                }
                val requestBody: RequestBody? =
                    if (method.equals("GET", true) || method.equals("HEAD", true)) {
                        null
                    } else {
                        val type = contentType
                            ?.takeIf { it.isNotBlank() }
                            ?.let { runCatching { MediaType.parse(it) }.getOrNull() }
                            ?: defaultMediaType(body)
                        RequestBody.create(type, body ?: "")
                    }
                builder.method(method, requestBody)
                HttpClient.clientFor().newCall(builder.build()).execute().use { response ->
                    val headers = JSONObject()
                    response.headers().names().forEach { name ->
                        response.header(name)?.let { headers.put(name.lowercase(), it) }
                    }
                    val responseType = response.header("Content-Type").orEmpty().lowercase()
                    val wantBinary = binary ||
                        responseType.startsWith("audio/") ||
                        responseType.contains("octet-stream") ||
                        responseType.contains("mpeg")
                    val bodyText = if (wantBinary) {
                        response.body()?.bytes()?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
                    } else {
                        response.body()?.string()
                    }
                    HttpResult(response.code(), bodyText, headers.toString(), wantBinary)
                }
            }.getOrDefault(HttpResult(-1, null, "{}", false))
        }

        private fun defaultMediaType(body: String?): MediaType? {
            val text = body?.trimStart()?.takeIf { it.isNotEmpty() } ?: return null
            val mime = when {
                text.startsWith("{") || text.startsWith("[") -> "application/json; charset=utf-8"
                text.contains('=') -> "application/x-www-form-urlencoded; charset=utf-8"
                else -> return null
            }
            return runCatching { MediaType.parse(mime) }.getOrNull()
        }
    }

    fun sourceOf(pluginId: String, platform: String): String =
        "$SOURCE_PREFIX${MusicFreePlatforms.normalize(platform)}@$pluginId"

    fun parseSource(source: String): Pair<String, String>? {
        if (!source.startsWith(SOURCE_PREFIX)) return null
        val rest = source.removePrefix(SOURCE_PREFIX)
        val parts = rest.split("@", limit = 2)
        if (parts.size != 2 || parts[1].isBlank()) return null
        return parts[0] to parts[1]
    }

    fun parseMeta(code: String): MusicFreePluginStore.Meta {
        fun unescape(raw: String): String {
            if (raw.indexOf('\\') < 0) return raw
            val out = StringBuilder(raw.length)
            var i = 0
            while (i < raw.length) {
                val c = raw[i]
                if (c != '\\' || i == raw.length - 1) {
                    out.append(c)
                    i++
                    continue
                }
                when (val next = raw[i + 1]) {
                    'u' -> {
                        val hex = raw.substring(i + 1, (i + 5).coerceAtMost(raw.length)).drop(1)
                        val cp = hex.toIntOrNull(16)
                        if (cp != null) {
                            out.append(cp.toChar())
                            i += 2 + hex.length
                        } else {
                            out.append(next)
                            i += 2
                        }
                    }
                    'x' -> {
                        val hex = raw.substring(i + 1, (i + 3).coerceAtMost(raw.length)).drop(1)
                        val cp = hex.toIntOrNull(16)
                        if (cp != null) {
                            out.append(cp.toChar())
                            i += 2 + hex.length
                        } else {
                            out.append(next)
                            i += 2
                        }
                    }
                    else -> {
                        out.append(next)
                        i += 2
                    }
                }
            }
            return out.toString()
        }

        fun plausible(value: String): Boolean =
            value.isNotBlank() && value.length <= 60 && value.none { it in "{};\\" }

        fun doc(key: String): String {
            val head = code.take(4096)
            return Regex("""@$key\s+([^\r\n*]+)""").find(head)
                ?.groupValues?.getOrNull(1)?.trim().orEmpty()
        }

        fun grab(key: String): String {
            val patterns = listOf(
                Regex("""(?<![\w$])$key\s*:\s*["']([^"']+)["']"""),
                Regex("""["']$key["']\s*:\s*["']([^"']+)["']"""),
            )
            for (regex in patterns) {
                val raw = regex.find(code)?.groupValues?.getOrNull(1) ?: continue
                val value = unescape(raw)
                if (plausible(value)) return value
            }
            return ""
        }
        val types = Regex("""supportedSearchType\s*:\s*\[([^\]]*)]""").find(code)
            ?.groupValues?.getOrNull(1).orEmpty()
            .split(",")
            .map { it.trim().trim('"', '\'') }
            .filter { it in setOf("music", "album", "artist", "playlist", "lyric") }
        return MusicFreePluginStore.Meta(
            name = doc("name").ifBlank { grab("platform") },
            version = doc("version").ifBlank { grab("version") },
            author = doc("author").ifBlank { grab("author") },
            srcUrl = doc("srcUrl").ifBlank { grab("srcUrl") },
            searchTypes = types,
        )
    }

    suspend fun probeMeta(code: String): MusicFreePluginStore.Meta? {
        if (code.isBlank()) return null
        val script = buildString {
            append("(function(){")
            append("var module={exports:{}};var exports=module.exports;")
            append("\n").append(code).append("\n")
            append("var m=module.exports;")
            append(UNWRAP_DEFAULT_JS)
            append("var p=m||{};")
            append("return JSON.stringify({")
            append("platform:p.platform||'',version:p.version||'',author:p.author||'',")
            append("srcUrl:p.srcUrl||'',searchTypes:p.supportedSearchType||[]});")
            append("})()")
        }
        val raw = eval(script, PROBE_TIMEOUT_MS) ?: return null
        val payload = runCatching {
            val value = org.json.JSONTokener(raw).nextValue()
            if (value is String) value else raw
        }.getOrNull() ?: return null
        val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
        val types = root.optJSONArray("searchTypes")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).ifBlank { null } }
        }.orEmpty()
        val meta = MusicFreePluginStore.Meta(
            name = root.optString("platform").trim(),
            version = root.optString("version").trim(),
            author = root.optString("author").trim(),
            srcUrl = root.optString("srcUrl").trim(),
            searchTypes = types,
        )
        return meta.takeIf { it.name.isNotBlank() || it.version.isNotBlank() || it.author.isNotBlank() }
    }

    private fun jsString(raw: String): String = JSONObject.quote(raw)

    private suspend fun eval(script: String, timeoutMs: Long = CALL_TIMEOUT_MS): String? {
        val wv = ensureWebView() ?: return null
        if (withTimeoutOrNull(timeoutMs) { pageReady.await() } == null) return null
        val callId = "mf_${seq.incrementAndGet()}"
        val deferred = CompletableDeferred<String?>()
        pending[callId] = deferred
        val full = buildString {
            append("(function(){var __id=").append(jsString(callId)).append(";")
            append("try{var __r=(").append(script).append(");")
            append("if(__r&&typeof __r.then==='function'){__r.then(function(v){")
            append(JS_BRIDGE).append(".resolve(__id,JSON.stringify(v===undefined?null:v));")
            append("},function(e){").append(JS_BRIDGE).append(".resolve(__id,null);});}")
            append("else{").append(JS_BRIDGE).append(".resolve(__id,JSON.stringify(__r===undefined?null:__r));}")
            append("}catch(e){").append(JS_BRIDGE).append(".resolve(__id,null);}})()")
        }
        withContext(Dispatchers.Main) { wv.evaluateJavascript(full, null) }
        val result = try {
            withTimeoutOrNull(timeoutMs) { deferred.await() }
        } finally {
            pending.remove(callId)
        }
        return result
    }

    suspend fun loadPlugin(plugin: MusicFreePlugin): Boolean = loadLock.withLock {
        if (plugin.id in loadedIds) return@withLock true
        val script = buildString {
            append("(function(){")
            append("var module={exports:{}};var exports=module.exports;")
            append("\n").append(plugin.code).append("\n")
            append("var m=module.exports;")
            append(UNWRAP_DEFAULT_JS)
            append("window.__mfPlugins=window.__mfPlugins||{};")
            append("window.__mfPlugins[").append(jsString(plugin.id)).append("]=m;")
            append("return !!m;})()")
        }
        val ok = eval(script)?.let { it == "true" } ?: false
        if (ok) loadedIds += plugin.id
        ok
    }

    suspend fun reloadAll(): Int {
        val startedAt = System.currentTimeMillis()
        val plugins = MusicFreePluginStore.enabledPlugins()
        loadedIds.clear()
        if (plugins.isEmpty()) return 0
        if (eval("(function(){window.__mfPlugins={};return true;})()", RELOAD_BATCH_TIMEOUT_MS) != "true") return 0
        val ok = mutableListOf<String>()
        var index = 0
        while (index < plugins.size) {
            if (System.currentTimeMillis() - startedAt > RELOAD_TOTAL_BUDGET_MS) break
            val start = index
            var chars = 0
            val script = buildString {
                append("(function(){var ok=[];")
                while (index < plugins.size && (index == start || chars < RELOAD_BATCH_CHARS)) {
                    val p = plugins[index]
                    append("\ntry{var module={exports:{}};var exports=module.exports;eval(")
                    append(jsString(p.code))
                    append(");var m=module.exports;")
                    append(UNWRAP_DEFAULT_JS)
                    append("if(m&&(typeof m==='object'||typeof m==='function')){")
                    append("window.__mfPlugins[").append(jsString(p.id)).append("]=m;")
                    append("ok.push(").append(jsString(p.id)).append(");}}catch(e){}\n")
                    chars += p.code.length
                    index++
                }
                append("return JSON.stringify(ok);})()")
            }
            val raw = eval(script, RELOAD_BATCH_TIMEOUT_MS) ?: break
            val payload = runCatching {
                val value = org.json.JSONTokener(raw).nextValue()
                if (value is String) value else raw
            }.getOrNull() ?: break
            val ids = runCatching { JSONArray(payload) }.getOrNull() ?: break
            for (i in 0 until ids.length()) {
                ids.optString(i).takeIf { it.isNotBlank() }?.let { ok.add(it) }
            }
        }
        loadedIds.addAll(ok)
        return ok.size
    }

    suspend fun call(
        pluginId: String,
        method: String,
        vararg args: Any?,
    ): String? {
        if (pluginId !in loadedIds) {
            val plugin = MusicFreePluginStore.pluginById(pluginId) ?: return null
            if (!loadPlugin(plugin)) return null
        }
        val script = buildString {
            append("(function(){var p=window.__mfPlugins&&window.__mfPlugins[")
            append(jsString(pluginId)).append("];if(!p||typeof p[")
            append(jsString(method)).append("]!=='function')return null;")
            append("return p[").append(jsString(method)).append("].apply(p,[")
            args.forEachIndexed { index, arg ->
                if (index > 0) append(",")
                append(jsArg(arg))
            }
            append("]);})()")
        }
        return eval(script)
    }

    private fun jsArg(value: Any?): String = when (value) {
        null -> "null"
        is String -> jsString(value)
        is Number -> value.toString()
        is Boolean -> value.toString()
        is JSONObject -> "JSON.parse(${jsString(value.toString())})"
        is JSONArray -> "JSON.parse(${jsString(value.toString())})"
        is Map<*, *> -> "JSON.parse(${jsString(JSONObject(value.mapKeys { it.key.toString() }).toString())})"
        else -> jsString(value.toString())
    }

    suspend fun fetchScript(url: String): String? = withContext(Dispatchers.IO) {
        HttpClient.sourceText(
            url.trim(),
            mapOf(
                "User-Agent" to "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36",
                "Accept" to "text/javascript,application/javascript,*/*",
            ),
        )?.takeIf { it.isNotBlank() }
    }

    suspend fun prepare() {
        val plugins = MusicFreePluginStore.enabledPlugins()
        if (plugins.isEmpty()) return
        if (plugins.all { it.id in loadedIds }) return
        reloadAll()
    }
}
