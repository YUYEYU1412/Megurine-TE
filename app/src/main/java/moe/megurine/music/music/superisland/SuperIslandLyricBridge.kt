package moe.megurine.music.music.superisland
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.Icon
import android.os.SystemClock
import androidx.compose.ui.graphics.toArgb
import com.xzakota.hyper.notification.focus.FocusNotification
import com.xzakota.hyper.notification.island.model.TextInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import moe.megurine.music.R
import moe.megurine.music.music.*
import moe.megurine.music.music.ShizukuXmsfNetworkHelper
import moe.megurine.music.music.Song
import moe.megurine.music.ui.activities.MainActivity
import moe.megurine.music.ui.theme.extractArtworkColor

internal class SuperIslandLyricBridge(
    context: Context,
    private val scope: CoroutineScope,
) {
    companion object {
        const val CHANNEL_ID = "super_island_lyric_v2"
        const val NOTIFICATION_ID = 0x4D454752
        const val MODE_SPLIT = 0
        const val MODE_BILINGUAL = 1
        const val MODE_SCROLL = 2
        private const val DEFAULT_ACCENT = 0xFF3482FF.toInt()
        private const val MIN_RENDER_INTERVAL_MS = 1_500L
        private const val SCROLL_INTERVAL_MS = 2_500L
        private const val XMSF_DURATION_MS = 100L
    }

    data class Config(
        val mode: Int,
        val showCover: Boolean,
        val themeColor: Boolean,
    )

    private data class RenderRequest(
        val song: Song,
        val primary: String,
        val secondary: String,
        val subText: String,
        val progressPercent: Int,
        val accentColor: Int,
        val artwork: Bitmap?,
        val config: Config,
        val trackKey: String,
    )

    private data class ArtworkResources(
        val source: Bitmap,
        val coverBitmap: Bitmap,
        val cover: Icon,
        val island: Icon,
        val smallIsland: Icon,
    )

    private val appContext = context.applicationContext
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val appIcon by lazy {
        Icon.createWithResource(appContext, R.mipmap.ic_launcher)
    }
    private val networkMutex = Mutex()
    private val contentIntent by lazy {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        PendingIntent.getActivity(
            appContext,
            3600,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    @Volatile
    private var enabled = false
    private var config = Config(MODE_SPLIT, showCover = false, themeColor = false)
    private var lastPayloadKey: String? = null
    private var networkJob: Job? = null
    private var pauseDismissJob: Job? = null
    private var pendingRenderJob: Job? = null
    private var pendingRenderRequest: RenderRequest? = null
    private var lastRenderElapsedMs = 0L
    private var dispatchGeneration = 0L
    private var xmsfNetworkingBlocked = false
    private var artworkResources: ArtworkResources? = null
    private var scrollAnchorMs = SystemClock.elapsedRealtime()

    @Synchronized
    private fun cachedArtworkResources(artwork: Bitmap?): ArtworkResources? {
        if (artwork == null || artwork.isRecycled) return null
        artworkResources?.takeIf { it.source === artwork }?.let { return it }
        val coverBitmap = roundedArtwork(
            artwork,
            192,
            30f,
        )
        val resources = ArtworkResources(
            source = artwork,
            coverBitmap = coverBitmap,
            cover = Icon.createWithBitmap(coverBitmap),
            island = Icon.createWithBitmap(roundedArtwork(artwork, 120, 18f)),
            smallIsland = Icon.createWithBitmap(roundedArtwork(artwork, 88, 10f)),
        )
        artworkResources = resources
        return resources
    }

    private fun roundedArtwork(source: Bitmap, size: Int, radius: Float): Bitmap {
        val scaled = if (source.width == size && source.height == size) {
            source
        } else {
            Bitmap.createScaledBitmap(source, size, size, true)
        }
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(
                scaled,
                Shader.TileMode.CLAMP,
                Shader.TileMode.CLAMP,
            )
        }
        Canvas(output).drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), radius, radius, paint)
        return output
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        lastPayloadKey = null
        if (value) ensureChannel() else clear()
    }

    fun setConfig(value: Config) {
        config = value
        lastPayloadKey = null
    }

    fun isEnabled(): Boolean = enabled

    fun sendLyric(
        song: Song,
        original: String,
        translation: String,
        subText: String,
        positionMs: Long,
        durationMs: Long,
        artwork: Bitmap?,
    ) {
        if (!enabled) return
        pauseDismissJob?.cancel()
        val activeConfig = config
        val scrollPhase = ((SystemClock.elapsedRealtime() - scrollAnchorMs) / SCROLL_INTERVAL_MS) % 2
        val primary: String
        val secondary: String
        when (activeConfig.mode) {
            MODE_BILINGUAL -> {
                primary = original.ifBlank { song.name }
                secondary = translation.ifBlank { primary }
            }
            MODE_SCROLL -> {
                val showOriginal = scrollPhase == 0L
                val chosen = if (showOriginal) original else translation
                primary = chosen.ifBlank { original.ifBlank { song.name } }
                secondary = ""
            }
            else -> {
                primary = original.ifBlank { song.name }
                secondary = ""
            }
        }
        val progress = if (durationMs > 0L) {
            ((positionMs.coerceIn(0L, durationMs) * 100L) / durationMs).toInt().coerceIn(0, 100)
        } else {
            0
        }
        val accentColor = artwork?.let { runCatching { it.extractArtworkColor()?.toArgb() }.getOrNull() }
            ?: DEFAULT_ACCENT
        val trackKey = listOf(song.id, song.name, song.artistText).joinToString("|")
        val payloadKey = listOf(
            trackKey,
            primary,
            secondary,
            activeConfig.hashCode(),
            accentColor,
            if (activeConfig.mode == MODE_SCROLL) scrollPhase else 0L,
        ).joinToString("|")
        synchronized(this) {
            if (!enabled || payloadKey == lastPayloadKey) return
            lastPayloadKey = payloadKey
        }
        renderThrottled(
            RenderRequest(
                song = song,
                primary = primary,
                secondary = secondary,
                subText = subText,
                progressPercent = progress,
                accentColor = accentColor,
                artwork = artwork,
                config = activeConfig,
                trackKey = trackKey,
            )
        )
    }

    fun onPlaybackPaused() {
        restoreXmsfNetworkingAsync()
        clear()
    }

    fun clear() {
        pauseDismissJob?.cancel()
        pauseDismissJob = null
        pendingRenderJob?.cancel()
        pendingRenderJob = null
        pendingRenderRequest = null
        lastRenderElapsedMs = 0L
        lastPayloadKey = null
        artworkResources = null
        SuperIslandLyricService.stop(appContext)
        notificationManager.cancel(NOTIFICATION_ID)
        networkJob?.cancel()
        val generation = synchronized(this) { ++dispatchGeneration }
        networkJob = scope.launch(Dispatchers.IO) {
            networkMutex.withLock {
                if (generation == dispatchGeneration) restoreXmsfNetworking()
            }
        }
    }

    fun destroy() {
        enabled = false
        clear()
    }

    private fun renderThrottled(request: RenderRequest) {
        val now = SystemClock.elapsedRealtime()
        val remaining = (lastRenderElapsedMs + MIN_RENDER_INTERVAL_MS - now).coerceAtLeast(0L)
        if (remaining == 0L) {
            pendingRenderJob?.cancel()
            pendingRenderJob = null
            pendingRenderRequest = null
            lastRenderElapsedMs = now
            renderAndDispatch(request)
            return
        }
        pendingRenderRequest = request
        pendingRenderJob?.cancel()
        pendingRenderJob = scope.launch {
            delay(remaining)
            val latestRequest = pendingRenderRequest ?: return@launch
            pendingRenderRequest = null
            pendingRenderJob = null
            lastRenderElapsedMs = SystemClock.elapsedRealtime()
            renderAndDispatch(latestRequest)
        }
    }

    private fun renderAndDispatch(request: RenderRequest) {
        val notification = buildNotification(request)
        dispatch(notification, request.trackKey)
    }

    private fun dispatch(notification: Notification, trackKey: String) {
        val generation = synchronized(this) { ++dispatchGeneration }
        networkJob?.cancel()
        networkJob = scope.launch(Dispatchers.IO) {
            networkMutex.withLock {
                if (generation != dispatchGeneration || !enabled) return@withLock
                if (!xmsfNetworkingBlocked) blockXmsfNetworking()
                if (generation != dispatchGeneration || !enabled) return@withLock
                SuperIslandLyricService.publish(appContext, notification)
                try {
                    delay(XMSF_DURATION_MS)
                } catch (_: CancellationException) {
                }
                if (generation == dispatchGeneration) restoreXmsfNetworking()
            }
        }
    }

    private suspend fun blockXmsfNetworking() {
        val blocked = withContext(NonCancellable) {
            ShizukuXmsfNetworkHelper.setXmsfNetworkingEnabled(appContext, false)
        }
        xmsfNetworkingBlocked = blocked
    }

    private fun restoreXmsfNetworkingAsync() {
        scope.launch(Dispatchers.IO) {
            networkMutex.withLock {
                restoreXmsfNetworking()
            }
        }
    }

    private suspend fun restoreXmsfNetworking() {
        if (!xmsfNetworkingBlocked) return
        withContext(NonCancellable) {
            ShizukuXmsfNetworkHelper.setXmsfNetworkingEnabled(appContext, true)
        }
        xmsfNetworkingBlocked = false
    }

    private fun buildNotification(request: RenderRequest): Notification {
        val cached = cachedArtworkResources(request.artwork)
        val hexColor = String.format("#FF%06X", 0xFFFFFF and request.accentColor)
        val highlightColor = if (request.config.themeColor) hexColor else "#757575"
        val showHighlight = request.config.themeColor

        val focusExtras = FocusNotification.buildV3 {
            business = "lyric_display"
            isShowNotification = true
            enableFloat = false
            updatable = true
            islandFirstFloat = false
            aodTitle = request.primary.take(20).ifBlank { "♪" }

            val avatarKey = cached?.cover?.let { createPicture("miui.focus.pic_avatar", it) }
            val islandKey = cached?.island?.let { createPicture("miui.focus.pic_island", it) }
            val smallIslandKey = cached?.smallIsland?.let { createPicture("miui.land.pic_island", it) }
            val appKey = createPicture("miui.focus.pic_app", appIcon)

            ticker = request.primary.ifBlank { request.song.name }
            tickerPic = cached?.cover?.let {
                createPicture("miui.focus.pic_notification_cover", it)
            } ?: appKey

            chatInfo {
                picProfile = avatarKey
                title = request.primary
                content = request.subText
                appIconPkg = appContext.packageName
            }

            progressInfo {
                progress = request.progressPercent
                colorProgress = hexColor
                colorProgressEnd = hexColor
            }

            island {
                islandProperty = 1
                if (showHighlight) this.highlightColor = hexColor
                bigIslandArea {
                    val showLeftCover = request.config.showCover && islandKey != null
                    val leftWeight = SuperIslandLyricLayout.weightForCharacters(
                        if (showLeftCover) 6 else 8,
                    )
                    val rightWeight = SuperIslandLyricLayout.weightForCharacters(7)
                    val text = if (request.secondary.isNotBlank()) {
                        SuperIslandLyricLayout.Split(
                            left = SuperIslandLyricLayout.takeByWeight(request.primary, leftWeight),
                            right = SuperIslandLyricLayout.takeByWeight(request.secondary, rightWeight),
                        )
                    } else {
                        SuperIslandLyricLayout.splitFullLyric(
                            text = request.primary,
                            showLeftCover = showLeftCover,
                            leftMaxWeight = leftWeight,
                            rightMaxWeight = rightWeight,
                        )
                    }
                    imageTextInfoLeft {
                        type = 1
                        if (showLeftCover) {
                            picInfo {
                                type = 1
                                pic = islandKey
                            }
                        }
                        textInfo {
                            title = text.left.ifBlank { "♪" }
                            this.showHighlightColor = showHighlight
                            narrowFont = false
                        }
                    }
                    this.textInfo = TextInfo().apply {
                        title = text.right.ifBlank { "♪" }
                        this.showHighlightColor = showHighlight
                        narrowFont = false
                    }
                }
                smallIslandArea {
                    combinePicInfo {
                        if (request.config.showCover && smallIslandKey != null) {
                            picInfo {
                                type = 1
                                pic = smallIslandKey
                            }
                        }
                        progressInfo {
                            progress = request.progressPercent
                            colorReach = hexColor
                            colorUnReach = "#333333"
                        }
                    }
                }
            }
        }

        val notificationExtras = focusExtras
        val builder = Notification.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(cached?.coverBitmap)
            .setContentTitle(request.primary)
            .setContentText(request.subText)
            .setSubText(appContext.packageName)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setLocalOnly(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setColor(request.accentColor)
            .addExtras(notificationExtras)
        builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        return builder.build()
    }

    private fun ensureChannel() {
        if (notificationManager.getNotificationChannel(CHANNEL_ID) != null) return
        notificationManager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "小米超级岛歌词",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "HyperOS Super Island lyric updates"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
    }
}
