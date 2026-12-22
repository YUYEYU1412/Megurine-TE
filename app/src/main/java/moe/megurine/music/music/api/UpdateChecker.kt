package moe.megurine.music.music.api
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

data class UpdateInfo(
    val version: String,
    val releaseName: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val downloadUrl: String,
    val notes: String,
    val htmlUrl: String,
    val isPrerelease: Boolean = false,
)

sealed interface UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

private enum class VersionStage(val rank: Int, val label: String) {
    OTHER(0, ""),
    BETA(1, "Beta"),
    RC(2, "RC"),
    RELEASE(3, ""),
}

private fun String.toLabel(): String = lowercase().replaceFirstChar { it.uppercase() }

private data class AppVersion(
    val numbers: List<Int>,
    val stage: VersionStage = VersionStage.RELEASE,
    val stageIndex: Int = 0,
    val suffix: String = "",
) {
    val display: String
        get() {
            val base = numbers.joinToString(".")
            return when (stage) {
                VersionStage.RELEASE -> base
                VersionStage.OTHER -> if (suffix.isBlank()) base else "$base ${suffix.toLabel()}"
                else -> "$base ${stage.label}${if (stageIndex > 0) stageIndex.toString() else ""}"
            }
        }
}

object UpdateChecker {
    private const val RELEASES_API =
        "https://api.github.com/repos/YUYEYU1412/Megurine-TE/releases?per_page=10"
    private const val USER_AGENT = "MegurineTE-Android"
    private const val DOWNLOAD_MIRROR = "https://v4.gh-proxy.com/"
    private const val PREFS_NAME = "music_prefs"
    private const val KEY_INCLUDE_PRERELEASE = "update_include_prerelease"

    private const val DOWNLOAD_IO_TIMEOUT_MS = 30_000

    private val VERSION_PATTERN =
        Regex("""(\d+(?:\.\d+)+)(?:[\s\-_.]?([A-Za-z][A-Za-z0-9.]*))?""")

    private val IGNORED_SUFFIXES = setOf(
        "arm", "arm64", "arm64v8a", "armeabi", "v7a", "v8a", "x86", "x86_64",
        "universal", "release", "debug", "signed", "unsigned", "apk", "all", "android",
    )

    fun includePrerelease(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_INCLUDE_PRERELEASE, false)

    fun setIncludePrerelease(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INCLUDE_PRERELEASE, value)
            .apply()
    }

    private val downloadClient: OkHttpClient by lazy {
        HttpClient.clientFor(
            readMs = DOWNLOAD_IO_TIMEOUT_MS,
            writeMs = DOWNLOAD_IO_TIMEOUT_MS,
        )
    }

    private class ReleaseEntry(
        val index: Int,
        val version: AppVersion,
        val apkName: String,
        val apkSize: Long,
        val downloadUrl: String,
        val notes: String,
        val htmlUrl: String,
        val releaseName: String,
        val isPrerelease: Boolean,
    )

    suspend fun check(
        currentVersion: String,
        includePrerelease: Boolean = false,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val body = HttpClient.text(
            RELEASES_API,
            headers = mapOf(
                "Accept" to "application/vnd.github+json",
                "User-Agent" to USER_AGENT,
            ),
        ) ?: return@withContext UpdateCheckResult.Failed("网络连接失败")

        try {
            val releases = JSONArray(body)
            val entries = mutableListOf<ReleaseEntry>()
            for (i in 0 until releases.length()) {
                val candidate = releases.optJSONObject(i) ?: continue
                if (candidate.optBoolean("draft", false)) continue
                var apkName = ""
                var apkSize = 0L
                var downloadUrl = ""
                val assets = candidate.optJSONArray("assets")
                if (assets != null) {
                    for (j in 0 until assets.length()) {
                        val asset = assets.optJSONObject(j) ?: continue
                        val name = asset.optString("name").orEmpty()
                        if (!name.endsWith(".apk", ignoreCase = true)) continue
                        apkName = name
                        apkSize = asset.optLong("size", 0L)
                        downloadUrl = asset.optString("browser_download_url").orEmpty()
                        break
                    }
                }
                val tag = candidate.optString("tag_name").orEmpty()
                val releaseName = candidate.optString("name").orEmpty()

                val version = parseVersion(tag) ?: continue
                entries += ReleaseEntry(
                    index = i,
                    version = version,
                    apkName = apkName,
                    apkSize = apkSize,
                    downloadUrl = downloadUrl,
                    notes = candidate.optString("body").orEmpty(),
                    htmlUrl = candidate.optString("html_url").orEmpty(),
                    releaseName = releaseName.ifBlank { tag },
                    isPrerelease = candidate.optBoolean("prerelease", false),
                )
            }

            val downloadable = entries.filter { it.downloadUrl.isNotBlank() }
            val selected = if (includePrerelease) {
                downloadable.firstOrNull { it.isPrerelease }
                    ?: downloadable.firstOrNull { !it.isPrerelease }
            } else {
                downloadable.firstOrNull { !it.isPrerelease }
            } ?: return@withContext UpdateCheckResult.Failed("未找到更新信息")

            val info = UpdateInfo(
                version = selected.version.display,
                releaseName = selected.releaseName,
                apkName = selected.apkName,
                apkSizeBytes = selected.apkSize,
                downloadUrl = selected.downloadUrl,
                notes = selected.notes,
                htmlUrl = selected.htmlUrl,
                isPrerelease = selected.isPrerelease,
            )

            if (currentVersion == "9.9.9.9") return@withContext UpdateCheckResult.Available(info)

            val current = parseVersion(currentVersion)
                ?: return@withContext UpdateCheckResult.Available(info)

            if (includePrerelease && selected.isPrerelease) {
                val byNumbers = compareNumbers(selected.version.numbers, current.numbers)
                if (byNumbers > 0 || (byNumbers == 0 && !sameVersion(selected.version, current))) {
                    return@withContext UpdateCheckResult.Available(info)
                }
                return@withContext UpdateCheckResult.UpToDate
            }

            if (hasUpdate(selected, current, entries)) {
                UpdateCheckResult.Available(info)
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (_: Throwable) {
            UpdateCheckResult.Failed("解析更新信息失败")
        }
    }

    private fun hasUpdate(
        remote: ReleaseEntry,
        current: AppVersion,
        entries: List<ReleaseEntry>,
    ): Boolean {
        val byNumbers = compareNumbers(remote.version.numbers, current.numbers)
        if (byNumbers != 0) return byNumbers > 0

        val remoteStage = remote.version.stage
        val currentStage = current.stage
        val bothKnown = remoteStage != VersionStage.OTHER && currentStage != VersionStage.OTHER
        if (bothKnown) {
            if (remoteStage.rank != currentStage.rank) return remoteStage.rank > currentStage.rank
            val sequential = remoteStage == VersionStage.RC || remoteStage == VersionStage.BETA
            if (sequential && remote.version.stageIndex != current.stageIndex) {
                return remote.version.stageIndex > current.stageIndex
            }
        }

        val currentEntry = entries.firstOrNull { sameVersion(it.version, current) } ?: return false
        return remote.index < currentEntry.index
    }

    private fun compareNumbers(a: List<Int>, b: List<Int>): Int {
        val size = maxOf(a.size, b.size)
        for (i in 0 until size) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return if (left > right) 1 else -1
        }
        return 0
    }

    private fun sameVersion(a: AppVersion, b: AppVersion): Boolean =
        compareNumbers(a.numbers, b.numbers) == 0 &&
            a.stage == b.stage &&
            a.stageIndex == b.stageIndex &&
            a.suffix.equals(b.suffix, ignoreCase = true)

    private fun parseVersion(source: String): AppVersion? {
        if (source.isBlank()) return null
        val match = VERSION_PATTERN.find(source) ?: return null
        val numbers = match.groupValues[1].split('.').map { it.toIntOrNull() ?: 0 }
        if (numbers.isEmpty()) return null

        val raw = match.groupValues[2].trim().trim('-', '_', '.')
        if (raw.isEmpty()) return AppVersion(numbers)
        val lower = raw.lowercase()
        if (lower in IGNORED_SUFFIXES) return AppVersion(numbers)

        val head = lower.takeWhile { it.isLetter() }
        val stageIndex = lower.dropWhile { it.isLetter() }
            .trim('-', '_', '.')
            .toIntOrNull() ?: 0
        return when (head) {
            "rc" -> AppVersion(numbers, VersionStage.RC, stageIndex)
            "beta" -> AppVersion(numbers, VersionStage.BETA, stageIndex)
            "release", "final", "stable" -> AppVersion(numbers, VersionStage.RELEASE)
            else -> AppVersion(numbers, VersionStage.OTHER, 0, raw)
        }
    }

    suspend fun download(
        context: Context,
        url: String,
        displayName: String,
        onProgress: (Float) -> Unit,
    ): Uri? = withContext(Dispatchers.IO) {
        var target: Uri? = null
        try {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.android.package-archive")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext null
            target = uri
            val out = resolver.openOutputStream(uri) ?: return@withContext null
            val request = Request.Builder()
                .url(mirrorUrl(url))
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body() ?: return@withContext null
                val total = body.contentLength()
                val input = body.byteStream()
                var lastPercent = -1
                out.use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read: Int
                    var done = 0L
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0L) {
                            val percent = (done * 100L / total).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                val progress = percent / 100f
                                withContext(Dispatchers.Main) { onProgress(progress) }
                            }
                        }
                    }
                    output.flush()
                }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            target
        } catch (_: Throwable) {
            target?.let { runCatching { context.contentResolver.delete(it, null, null) }.let {} }
            null
        }
    }

    private fun mirrorUrl(url: String): String =
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
            DOWNLOAD_MIRROR + url
        } else {
            url
        }
}
