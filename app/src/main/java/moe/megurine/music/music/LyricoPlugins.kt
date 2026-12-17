package moe.megurine.music.music
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import moe.megurine.music.HyperApp
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject

data class LyricoPlugin(
    val platform: String,
    val id: String,
    val name: String,
    val versionName: String,
    val versionCode: Int,
    val dir: File,
    val entry: String,
    val scriptType: String,
    val includeDirs: List<String>,
    val config: Map<String, String>,
) {
    val label: String get() = LyricoPlatforms.label(platform)
}

data class LyricoState(
    val plugins: List<LyricoPlugin> = emptyList(),
    val versionName: String = "",
    val updatedAt: Long = 0L,
    val busy: Boolean = false,
    val failed: Boolean = false,
) {
    val installed: Boolean get() = plugins.isNotEmpty()
}

object LyricoPlatforms {
    const val QQ = "qq"
    const val NETEASE = "netease"
    const val KUGOU = "kugou"
    const val KUWO = "kuwo"
    const val QISHUI = "qishui"
    const val APPLE = "apple"

    val ORDER = listOf(QQ, NETEASE, KUGOU, KUWO, QISHUI, APPLE)

    private val PLUGIN_IDS = mapOf(
        "com.qqmusic.source" to QQ,
        "com.neteasecloudmusic.source" to NETEASE,
        "com.kugou.source" to KUGOU,
        "com.kuwo.source" to KUWO,
        "com.sodamusic.source" to QISHUI,
        "com.applemusic.source" to APPLE,
    )

    private val LABELS = mapOf(
        QQ to "QQ",
        NETEASE to "网易",
        KUGOU to "酷狗",
        KUWO to "酷我",
        QISHUI to "汽水",
        APPLE to "Apple Music",
    )

    fun platformOf(pluginId: String): String? = PLUGIN_IDS[pluginId.trim()]

    fun label(platform: String): String = LABELS[platform] ?: platform

    fun orderOf(platform: String): Int {
        val index = ORDER.indexOf(platform)
        return if (index < 0) ORDER.size else index
    }
}

object LyricoPlugins {
    private const val REPO = "https://github.com/Replica0110/Lyrico-Plugins"
    private const val DOWNLOAD_PATH = "/releases/download/"
    private const val LATEST_CATALOG = REPO + "/releases/latest/download/catalog.json"
    private const val LATEST_MANIFEST = REPO + "/releases/latest/download/release-manifest.json"
    private const val RELEASES_API =
        "https://api.github.com/repos/Replica0110/Lyrico-Plugins/releases?per_page=5"
    private val MIRRORS = listOf("https://v4.gh-proxy.com/", "https://gh-proxy.com/")
    private const val DIR = "lyrico_plugins"
    private const val TEMP_DIR = "lyrico_plugins.tmp"
    private const val META = "meta.json"
    private const val MANIFEST = "manifest.json"
    private const val MANIFEST_CATALOG = "catalog.json"
    private const val MAX_ENTRIES = 400
    private const val MAX_ENTRY_BYTES = 6 * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 24 * 1024 * 1024
    private const val FETCH_TIMEOUT_MS = 30_000
    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36"
    private const val TAG_PATTERN = "/download/([^/]+)/"

    private val _state = MutableStateFlow(LyricoState())
    val state: StateFlow<LyricoState> = _state

    private val loadLock = Any()
    @Volatile private var loaded = false

    private data class PluginEntry(val id: String, val url: String, val sha256: String)

    private data class Catalog(val version: String, val entries: List<PluginEntry>)

    private class Fetched(val bytes: ByteArray, val tag: String)

    private val root: File
        get() = File(HyperApp.instance.filesDir, DIR).apply { if (!exists()) mkdirs() }

    private val tempRoot: File get() = File(HyperApp.instance.filesDir, TEMP_DIR)

    fun preloadAsync() {
        if (loaded) return
        Thread({
            runCatching { load() }.let {}
        }, "lyrico-plugin-preload").start()
    }

    fun load() {
        if (loaded) return
        synchronized(loadLock) {
            if (loaded) return
            refresh()
            loaded = true
        }
    }

    fun plugins(): List<LyricoPlugin> {
        load()
        return _state.value.plugins
    }

    fun plugin(platform: String): LyricoPlugin? {
        load()
        return _state.value.plugins.firstOrNull { it.platform == platform }
    }

    fun reload() {
        loaded = false
        load()
    }

    fun clear() {
        deleteDir(root)
        deleteDir(tempRoot)
        loaded = false
        _state.value = LyricoState()
        LyricoRuntime.reset()
    }

    suspend fun downloadAll(): Boolean = withContext(Dispatchers.IO) {
        if (_state.value.busy) return@withContext false
        _state.update { it.copy(busy = true, failed = false) }
        var success = false
        try {
            deleteDir(tempRoot)
            if (!tempRoot.mkdirs()) return@withContext false
            val catalog = resolveCatalog() ?: return@withContext false
            var installed = 0
            for (entry in catalog.entries) {
                val platform = LyricoPlatforms.platformOf(entry.id) ?: continue
                val fetched = fetch(entry.url) ?: return@withContext false
                if (entry.sha256.isNotEmpty() && !entry.sha256.equals(sha256(fetched.bytes), ignoreCase = true)) {
                    return@withContext false
                }
                if (!unzip(fetched.bytes, File(tempRoot, platform))) return@withContext false
                installed++
            }
            if (installed == 0) return@withContext false
            val meta = JSONObject()
                .put("versionName", catalog.version.ifBlank { versionOf(tempRoot) })
                .put("updatedAt", System.currentTimeMillis())
            File(tempRoot, META).writeText(meta.toString())
            deleteDir(root)
            if (!tempRoot.renameTo(root)) return@withContext false
            loaded = false
            refresh()
            success = _state.value.plugins.isNotEmpty()
            success
        } catch (_: Throwable) {
            false
        } finally {
            deleteDir(tempRoot)
            _state.update { it.copy(busy = false, failed = !success) }
        }
    }

    private fun refresh() {
        val dir = root
        val plugins = ArrayList<LyricoPlugin>()
        dir.listFiles()?.forEach { child ->
            if (!child.isDirectory) return@forEach
            readPlugin(child)?.let { plugins += it }
        }
        val sorted = plugins.sortedBy { LyricoPlatforms.orderOf(it.platform) }
        val meta = runCatching {
            val file = File(dir, META)
            if (file.isFile) JSONObject(file.readText()) else null
        }.getOrNull()
        _state.update {
            it.copy(
                plugins = sorted,
                versionName = meta?.optString("versionName").orEmpty(),
                updatedAt = meta?.optLong("updatedAt", 0L) ?: 0L,
            )
        }
    }

    private fun readPlugin(dir: File): LyricoPlugin? {
        val manifest = runCatching { JSONObject(File(dir, MANIFEST).readText()) }.getOrNull() ?: return null
        val id = manifest.optString("id").trim()
        val platform = LyricoPlatforms.platformOf(id) ?: return null
        val entry = manifest.optString("entry").ifBlank { "source.js" }
        if (!File(dir, entry).isFile) return null
        val includeDirs = manifest.optJSONArray("includeDirs")?.let { array ->
            (0 until array.length()).mapNotNull { array.optString(it).trim().ifBlank { null } }
        }.orEmpty()
        val config = LinkedHashMap<String, String>()
        val fields = manifest.optJSONArray("configFields")
        if (fields != null) {
            for (index in 0 until fields.length()) {
                val field = fields.optJSONObject(index) ?: continue
                val key = field.optString("key").trim()
                if (key.isBlank()) continue
                if (field.optString("type").equals("markdown", ignoreCase = true)) continue
                config[key] = field.optString("defaultValue")
            }
        }
        return LyricoPlugin(
            platform = platform,
            id = id,
            name = manifest.optString("name").ifBlank { LyricoPlatforms.label(platform) },
            versionName = manifest.optString("versionName").ifBlank { "0.0.0" },
            versionCode = manifest.optInt("versionCode", 0),
            dir = dir,
            entry = entry,
            scriptType = manifest.optString("scriptType").ifBlank { "script" },
            includeDirs = includeDirs,
            config = config,
        )
    }

    private fun versionOf(dir: File): String {
        val versions = dir.listFiles().orEmpty().mapNotNull { child ->
            if (!child.isDirectory) null else runCatching {
                JSONObject(File(child, MANIFEST).readText()).optString("versionName")
            }.getOrNull()
        }.filter { it.isNotBlank() }
        return versions.maxOrNull().orEmpty()
    }

    private fun resolveCatalog(): Catalog? {
        catalogAt(LATEST_CATALOG)?.let { return it }
        val tag = newestCatalogTag()
        if (tag.isNotBlank()) {
            catalogAt(REPO + DOWNLOAD_PATH + tag + "/catalog.json")?.let { return it }
        }
        return manifestCatalog()
    }

    private fun catalogAt(url: String): Catalog? {
        val fetched = fetch(url) ?: return null
        val text = runCatching { String(fetched.bytes, Charsets.UTF_8) }.getOrNull() ?: return null
        val array = runCatching { JSONObject(text).optJSONArray("plugins") }.getOrNull() ?: return null
        val entries = ArrayList<PluginEntry>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id").trim()
            val link = item.optString("downloadUrl").trim()
            if (id.isBlank() || link.isBlank()) continue
            entries += PluginEntry(id, link, item.optString("sha256").trim())
        }
        if (entries.isEmpty()) return null
        return Catalog(fetched.tag.ifBlank { releaseTag(url) }, entries)
    }

    private fun manifestCatalog(): Catalog? {
        val fetched = fetch(LATEST_MANIFEST) ?: return null
        val text = runCatching { String(fetched.bytes, Charsets.UTF_8) }.getOrNull() ?: return null
        val array = runCatching { JSONObject(text).optJSONArray("plugins") }.getOrNull() ?: return null
        val base = LATEST_MANIFEST.substringBeforeLast('/') + "/"
        val entries = ArrayList<PluginEntry>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id").trim()
            val asset = item.optString("asset").trim()
            if (id.isBlank() || asset.isBlank()) continue
            entries += PluginEntry(id, base + asset, "")
        }
        if (entries.isEmpty()) return null
        return Catalog(fetched.tag, entries)
    }

    private fun newestCatalogTag(): String {
        val fetched = fetch(RELEASES_API) ?: return ""
        val array = runCatching { JSONArray(String(fetched.bytes, Charsets.UTF_8)) }.getOrNull() ?: return ""
        for (index in 0 until array.length()) {
            val release = array.optJSONObject(index) ?: continue
            val assets = release.optJSONArray("assets") ?: continue
            val tag = release.optString("tag_name").trim()
            if (tag.isBlank()) continue
            val hasCatalog = (0 until assets.length()).any { assets.optJSONObject(it)?.optString("name") == MANIFEST_CATALOG }
            if (hasCatalog) return tag
        }
        return ""
    }

    private fun releaseTag(url: String): String {
        val value = Regex(TAG_PATTERN).find(url)?.groupValues?.getOrNull(1).orEmpty()
        return if (value.equals("latest", ignoreCase = true)) "" else value
    }

    private fun mirrorOf(url: String): Boolean {
        val host = runCatching { URI(url).host }.getOrNull().orEmpty().lowercase()
        return host == "github.com" || host == "raw.githubusercontent.com" || host == "api.github.com"
    }

    private fun fetch(url: String): Fetched? {
        if (mirrorOf(url)) {
            MIRRORS.forEach { mirror -> fetchOnce(mirror + url)?.let { return it } }
        }
        return fetchOnce(url)
    }

    private fun fetchOnce(url: String): Fetched? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Accept", "*/*")
            .build()
        HttpClient.clientFor(FETCH_TIMEOUT_MS, FETCH_TIMEOUT_MS, FETCH_TIMEOUT_MS)
            .newCall(request)
            .execute()
            .use { response ->
                if (response.isSuccessful) {
                    response.body()?.bytes()?.let { Fetched(it, tagOf(response)) }
                } else {
                    null
                }
            }
    }.getOrNull()

    private fun tagOf(response: Response): String {
        var current: Response? = response
        while (current != null) {
            val tag = releaseTag(current.request().url().toString())
            if (tag.isNotBlank()) return tag
            current = current.priorResponse()
        }
        return ""
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return buildString {
            digest.forEach { byte -> append(((byte.toInt() and 0xff) + 0x100).toString(16).substring(1)) }
        }
    }

    private fun unzip(bytes: ByteArray, target: File): Boolean {
        val files = LinkedHashMap<String, ByteArray>()
        var total = 0L
        runCatching {
            ZipInputStream(bytes.inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name.replace('\\', '/')
                    if (!entry.isDirectory) {
                        if (name.contains("..")) return false
                        if (files.size >= MAX_ENTRIES) return false
                        val data = zip.readBytes()
                        if (data.size > MAX_ENTRY_BYTES) return false
                        total += data.size
                        if (total > MAX_TOTAL_BYTES) return false
                        files[name] = data
                    }
                    zip.closeEntry()
                }
            }
        }.getOrElse { return false }
        val manifestPath = files.keys.firstOrNull { it == MANIFEST || it.endsWith("/$MANIFEST") } ?: return false
        val prefix = manifestPath.removeSuffix(MANIFEST)
        if (!target.isDirectory && !target.mkdirs()) return false
        for ((name, data) in files) {
            if (!name.startsWith(prefix)) return false
            val relative = name.removePrefix(prefix)
            if (relative.isBlank()) continue
            val out = File(target, relative)
            val parent = out.parentFile
            if (parent != null && !parent.isDirectory && !parent.mkdirs()) return false
            if (!runCatching { out.writeBytes(data) }.isSuccess) return false
        }
        return File(target, MANIFEST).isFile
    }

    private fun deleteDir(dir: File) {
        runCatching {
            if (dir.isDirectory) dir.deleteRecursively() else dir.delete()
        }.let {}
    }
}
