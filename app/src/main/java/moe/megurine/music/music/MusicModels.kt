package moe.megurine.music.music

import moe.megurine.music.music.api.ListenMoeSong
import moe.megurine.music.music.api.SongText
import moe.megurine.music.music.api.StreamApi
import moe.megurine.music.music.api.WebDavApi
import moe.megurine.music.music.plugin.MusicFreePlatforms
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.plugin.MusicFreeRuntime
import kotlin.math.roundToInt

data class Song(
    val id: String,
    val name: String,
    val artists: List<String>,
    val album: String,
    val picId: String,
    val lyricId: String,
    val durationMs: Long = 0L,
    val source: String = "netease",
    val cover: String = "",
    val artistIds: List<String> = emptyList(),
    val popularity: Int = 0,

    val albumId: String = "",

    val albumMid: String = "",

    val songMid: String = "",

    val localUri: String = "",
    val remotePath: String = "",

    val folderPath: String = "",

    val fileSizeBytes: Long = 0L,

    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val qualityLabel: String = "",

    val addedAtMs: Long = 0L,
) {
    val isLocal: Boolean get() = localUri.isNotBlank()
    val isCloud: Boolean get() = source == WebDavApi.SOURCE
    val isRadio: Boolean get() = source == ListenMoeSong.SOURCE
    val isMusicFree: Boolean get() = source.startsWith("mf@")
    val isAutoSource: Boolean get() = source == StreamApi.AUTO_SOURCE

    val isOnline: Boolean
        get() = !isLocal && !isCloud && !isRadio && id.isNotBlank()

    val platformKey: String get() = when {
        isMusicFree -> MusicFreePlatforms.normalize(
            source.removePrefix("mf@").split("@").firstOrNull().orEmpty(),
        )
        isAutoSource -> MusicFreePlatforms.normalize(StreamApi.actualPlatform(id))
        else -> ""
    }
    val platformLabel: String get() = when {
        isMusicFree -> MusicFreePlatforms.label(
            platformKey,
            MusicFreeRuntime.parseSource(source)?.second
                ?.let { id -> MusicFreePluginStore.pluginById(id)?.name?.let { MusicFreePlatforms.label(it) } }
                .orEmpty(),
        )
        isAutoSource -> MusicFreePlatforms.label(platformKey)
        else -> ""
    }

    val isNonPrimarySource: Boolean
        get() = (isMusicFree || isAutoSource) && !MusicFreePlatforms.isPrimary(platformKey)
    val artistText: String get() = artists.joinToString(" / ").ifBlank { "未知艺术家" }
    val albumText: String get() = album.ifBlank { "未知专辑" }
    val subtitle: String get() = "$artistText - $albumText"
}

data class SongComment(
    val userName: String,
    val content: String,
    val timeMs: Long,
    val dateText: String,
    val likedCount: Int,
    val commentId: Long = 0L,
    val isHot: Boolean = false,
    val location: String = "",
)

data class CommentPage(
    val comments: List<SongComment> = emptyList(),
    val cursor: Long = 0L,
    val endReached: Boolean = false,
)

data class StreamInfo(
    val url: String,
    val durationMs: Long = 0L,
)

data class Playlist(
    val id: String,
    val name: String,
    val songs: List<Song> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val cover: String = "",
)

data class FollowedArtist(
    val name: String,
    val id: String = "",
    val pluginId: String = "",
    val avatar: String = "",
)

data class FavoriteAlbum(
    val id: String,
    val name: String,
    val artist: String = "",
    val cover: String = "",
    val mid: String = "",
    val pluginId: String = "",
    val addedAt: Long = System.currentTimeMillis(),
) {
    val stableKey: String
        get() = listOf(
            pluginId,
            id.substringAfterLast("~").trim(),
            mid.substringAfterLast("~").trim(),
            name.trim().lowercase(),
            artist.trim().lowercase(),
        ).joinToString("\u0000")
}

private fun albumKeyTokens(id: String, mid: String): Set<String> =
    listOf(id, mid)
        .map { it.substringAfterLast("~").trim() }
        .filter { it.isNotBlank() }
        .toSet()

fun FavoriteAlbum.matchesAlbum(
    albumId: String = "",
    albumMid: String = "",
    albumName: String = "",
    albumArtist: String = "",
    albumPluginId: String = "",
): Boolean {
    if (pluginId.isNotBlank() && albumPluginId.isNotBlank() && pluginId != albumPluginId) return false
    val own = albumKeyTokens(id, mid)
    val other = albumKeyTokens(albumId, albumMid)
    if (own.any { it in other }) return true
    if (albumName.isBlank()) return false
    return SongText.sameTitle(name, albumName) &&
        artist.isNotBlank() &&
        albumArtist.isNotBlank() &&
        SongText.sameTitle(artist, albumArtist)
}

enum class AudioQuality(val br: Int, val label: String, val bitrateText: String) {
    STANDARD(128, "标准", "128Kbps"),
    HIGH(192, "高品", "192Kbps"),
    HIGHER(320, "极高", "320Kbps"),
    LOSSLESS(999, "无损", "FLAC"),
}

data class MusicSettings(
    val quality: AudioQuality = AudioQuality.HIGH,
    val volume: Float = 1f,
    val playbackSpeed: Float = 1f,
    val bufferWaitSeconds: Int = DEFAULT_BUFFER_WAIT_SECONDS,
    val autoResume: Boolean = false,
    val audioFade: Boolean = true,

    val nativePreviousSwitch: Boolean = false,
    val coverCornerRadius: Float = 12f,

    val coverCircular: Boolean = true,
    val coverRotate: Boolean = false,
    val lyricCentered: Boolean = true,
    val immersiveCover: Boolean = false,

    val playerBackground: String = "blur",
    val flowStyle: String = "system",
    val lyricFontSize: Float = 24f,

    val lyricFontWeight: Int = LYRIC_FONT_WEIGHT_DEFAULT,

    val dropEmptyLyricLines: Boolean = true,
    /** 桌面歌词开关。 */
    val desktopLyricEnabled: Boolean = false,
    /** 桌面歌词锁定（锁定后仅保留歌词，长按歌词解锁）。 */
    val desktopLyricLocked: Boolean = false,
    val desktopLyricFontSize: Float = 20f,
    val desktopLyricOpacity: Float = 1f,
    /** 桌面歌词外观（移植自 lyrics-android）——背景模式 transparent / low / medium / high。 */
    val desktopLyricBackground: String = "transparent",
    val desktopLyricBackgroundOpacity: Int = 60,
    val desktopLyricCornerRadius: Int = 18,
    val desktopLyricWidthPercent: Int = 90,
    val desktopLyricTextColor: String = "#F4F6FA",
    val desktopLyricFontWeight: Int = 400,
    val desktopLyricAlign: String = "center",
    val desktopLyricGradient: Boolean = false,
    val desktopLyricGradientEnd: String = "#9FD8FF",
    val desktopLyricGradientVertical: Boolean = false,
    val desktopLyricTranslationMode: String = "bilingual",
    val desktopLyricContextBefore: Int = 0,
    val desktopLyricContextAfter: Int = 1,
    val desktopLyricAutoHideMenu: Boolean = true,
    /** 锁定时点击穿透（与长按解锁互斥，开启后从通知栏/设置页解锁）。 */
    val desktopLyricClickThrough: Boolean = false,
    val titleCentered: Boolean = true,
    val showLyricsTranslation: Boolean = true,
    // 日语歌词罗马音三态（椒盐式设置项「日语歌词罗马音」）："off" / "auto" / "on"。
    // 直接透传给 buildLyrics(romanMode = ...)，不再有独立的「显示罗马音」开关。
    val lyricRomanMode: String = LYRIC_ROMAN_MODE_OFF,

    val playBarLyrics: Boolean = false,
    val playBarLyricsTranslation: Boolean = false,
    val advancedMaterial: Boolean = true,

    val dynamicColor: Boolean = false,

    val dynamicColorSource: String = DYNAMIC_COLOR_SOURCE_ARTWORK,

    val predictiveBack: Boolean = false,

    val equalizerGains: List<Float> = List(EQUALIZER_BAND_COUNT) { 0f },

    val equalizerPreset: Int = 0,
    /** 当前应用的 AutoEQ 耳机补偿曲线名（空表示未应用）。 */
    val autoEqProfileName: String = "",

    val karaokeEnabled: Boolean = false,
    val karaokeStrength: Float = KARAOKE_STRENGTH_DEFAULT,

    val advancedEffectsEnabled: Boolean = false,
    val advancedEffect: Int = 0,

    val allowPlayWithOthers: Boolean = false,
    val highPrecisionOutput: Boolean = false,
    val liveLyric: Boolean = false,
    val liveLyricNotification: Boolean = false,
    val liveLyricNotificationTranslation: Boolean = false,
    val modernStandby: Boolean = false,
    val xiaomiSuperIslandEnabled: Boolean = false,
    val xiaomiSuperIslandMode: Int = 0,
    val xiaomiSuperIslandCover: Boolean = false,
    val xiaomiSuperIslandThemeColor: Boolean = false,
    val searchPluginId: String = "",
    val showSourceTags: Boolean = true,

    val fallbackSourceOnFailure: Boolean = true,
    val skipShortPreview: Boolean = false,
    val playlistPreferenceEnabled: Boolean = false,
    val playlistPreferences: List<String> = emptyList(),
    val downloadQuality: AudioQuality = AudioQuality.STANDARD,
    val downloadMetadata: Boolean = true,
    val downloadNamePattern: String = DOWNLOAD_NAME_SONG_ARTIST,
    val downloadPath: String = DEFAULT_DOWNLOAD_PATH,
    val downloadTreeUri: String = "",
    val hideSongDuration: Boolean = false,
    val hideControllerIcons: Boolean = false,
    val controllerRightIcon: String = CONTROLLER_ICON_FAVORITE,
    val webdavUrl: String = "",
    val webdavUsername: String = "",
    val webdavPassword: String = "",
    val webdavCacheWhileListening: Boolean = false,
    val webdavFullScan: Boolean = false,
    /** 是否在曲库顶部显示「云端」页签（可在云端服务器设置中关闭）。 */
    val showCloudTab: Boolean = false,

    val skipShortAudio: Boolean = true,

    val shortAudioMinSeconds: Int = 30,

    val scanFolders: List<String> = emptyList(),

    val profileLayout: List<ProfileSectionItem> = DEFAULT_PROFILE_LAYOUT,
) {
    companion object {
        const val DEFAULT_DOWNLOAD_PATH = "/storage/emulated/0/Music/"
        const val DOWNLOAD_NAME_SONG_ARTIST = "song_artist"
        const val DOWNLOAD_NAME_ARTIST_SONG = "artist_song"
        const val DOWNLOAD_NAME_SONG = "song"
        const val CONTROLLER_ICON_FAVORITE = "favorite"
        const val CONTROLLER_ICON_CLOSE = "close"
        const val DYNAMIC_COLOR_SOURCE_ARTWORK = "artwork"
        const val DYNAMIC_COLOR_SOURCE_DESKTOP = "desktop"

        const val LYRIC_ROMAN_MODE_OFF = "off"
        const val LYRIC_ROMAN_MODE_AUTO = "auto"
        const val LYRIC_ROMAN_MODE_ON = "on"
        val LYRIC_ROMAN_MODES = listOf(
            LYRIC_ROMAN_MODE_AUTO,
            LYRIC_ROMAN_MODE_ON,
            LYRIC_ROMAN_MODE_OFF,
        )
        /** 归一化罗马音模式：只接受 off / auto / on，其余（含历史值 replace/parallel）一律回落 off。 */
        fun normalizeLyricRomanMode(mode: String?): String =
            mode?.trim()?.lowercase()?.takeIf { it in LYRIC_ROMAN_MODES } ?: LYRIC_ROMAN_MODE_OFF

        val DYNAMIC_COLOR_SOURCES = listOf(
            DYNAMIC_COLOR_SOURCE_ARTWORK,
            DYNAMIC_COLOR_SOURCE_DESKTOP,
        )
        val DYNAMIC_COLOR_SOURCE_LABELS = listOf("歌曲封面", "桌面壁纸")
        const val DEFAULT_BUFFER_WAIT_SECONDS = 15
        const val LYRIC_FONT_WEIGHT_MIN = 100
        const val LYRIC_FONT_WEIGHT_MAX = 900
        const val LYRIC_FONT_WEIGHT_STEP = 100
        const val LYRIC_FONT_WEIGHT_DEFAULT = 600

        fun normalizeLyricFontWeight(weight: Int): Int =
            ((weight.coerceIn(LYRIC_FONT_WEIGHT_MIN, LYRIC_FONT_WEIGHT_MAX) +
                LYRIC_FONT_WEIGHT_STEP / 2) / LYRIC_FONT_WEIGHT_STEP) * LYRIC_FONT_WEIGHT_STEP

        val PLAYLIST_PREFERENCES = listOf(
            "华语",
            "粤语",
            "欧美",
            "日语",
            "韩语",
            "流行",
            "ACG",
            "网络",
            "影视",
            "民谣",
            "爵士",
            "电音",
            "摇滚",
            "说唱",
            "校园",
            "怀旧",
        )

        const val EQUALIZER_BAND_COUNT = 32
        const val EQUALIZER_GAIN_LIMIT = 12f
        const val EQUALIZER_GAIN_STEP = 0.5f
        /** 32 段对数频点：20Hz ~ 20kHz（1/31 十倍频程间隔）。 */
        val EQUALIZER_FREQUENCIES: List<Int> = List(EQUALIZER_BAND_COUNT) { band ->
            (20.0 * Math.pow(1000.0, band / (EQUALIZER_BAND_COUNT - 1).toDouble())).roundToInt()
        }
        private val LEGACY_EQ_FREQUENCIES = listOf(141.0, 234.0, 469.0, 844.0, 1300.0, 2200.0, 3700.0, 5800.0, 9000.0, 13800.0)
        /** 旧版 10 段增益迁移到 32 段（在对数频率域线性插值）。 */
        fun resampleLegacyEqualizerGains(values: List<Float>): List<Float> {
            if (values.size == EQUALIZER_BAND_COUNT) return values
            if (values.size != LEGACY_EQ_FREQUENCIES.size) return List(EQUALIZER_BAND_COUNT) { 0f }
            return EQUALIZER_FREQUENCIES.map { freq ->
                val f = freq.toDouble()
                val index = when {
                    f <= LEGACY_EQ_FREQUENCIES.first() -> 0
                    f >= LEGACY_EQ_FREQUENCIES.last() -> LEGACY_EQ_FREQUENCIES.lastIndex - 1
                    else -> (0 until LEGACY_EQ_FREQUENCIES.lastIndex).first {
                        f <= LEGACY_EQ_FREQUENCIES[it + 1]
                    }
                }
                val lo = LEGACY_EQ_FREQUENCIES[index]
                val hi = LEGACY_EQ_FREQUENCIES[index + 1]
                val ratio = ((Math.log(f) - Math.log(lo)) / (Math.log(hi) - Math.log(lo)))
                    .coerceIn(0.0, 1.0)
                ((values[index] * (1 - ratio) + values[index + 1] * ratio) * 2).toInt() / 2f
            }
        }
        const val EQUALIZER_PRESET_CUSTOM = 0
        const val KARAOKE_STRENGTH_DEFAULT = 0.85f
        val ADVANCED_EFFECT_TITLES = listOf(
            "超重低音",
            "弹性低频",
            "悦耳人声",
            "深夜轻听",
            "LiveHouse",
            "大会堂演奏厅",
        )
        val EQUALIZER_PRESET_TABS = listOf(
            "自定义",
            "摇滚",
            "爵士",
            "流行",
            "古典",
            "嘻哈",
            "布鲁斯",
            "电子音乐",
            "金属",
        )
        private val LEGACY_EQUALIZER_PRESETS: Map<String, List<Float>> = mapOf(
            "摇滚" to listOf(4f, 1f, -2f, 0f, 0f, -2f, 0f, -2f, 1f, 4f),
            "爵士" to listOf(0f, 0f, 0f, -1f, -1f, -3f, 0f, 0f, 0f, 0f),
            "流行" to listOf(-2f, 0f, -5f, -1f, 0f, 0f, 0f, -3f, 0f, 0f),
            "古典" to listOf(0f, 0f, 0f, 0f, 1f, 3f, 1f, 6f, 2f, 6f),
            "嘻哈" to listOf(3f, 0f, -3f, 0f, 0f, -3f, 0f, 0f, 0f, 2f),
            "布鲁斯" to listOf(2f, 2f, -6f, -2f, 3f, 1f, 0f, 1f, 0f, 2f),
            "电子音乐" to listOf(3f, 1f, -1f, 0f, 0f, -3f, 0f, 0f, 0f, 0f),
            "金属" to listOf(2f, 0f, 0f, -1f, -1f, -4f, 0f, 0f, 0f, 0f),
        )
        val EQUALIZER_PRESETS: Map<String, List<Float>> =
            LEGACY_EQUALIZER_PRESETS.mapValues { (_, gains) -> resampleLegacyEqualizerGains(gains) }

        val BUFFER_WAIT_OPTIONS = listOf(5, 10, 15, 20, 25, 30)
        val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1f, 1.5f, 2f)
        val PLAYBACK_SPEED_LABELS = listOf("0.5×", "0.75×", "1×", "1.5×", "2×")
        val DOWNLOAD_NAME_PATTERNS = listOf(
            DOWNLOAD_NAME_SONG_ARTIST,
            DOWNLOAD_NAME_ARTIST_SONG,
            DOWNLOAD_NAME_SONG,
        )
        val DOWNLOAD_NAME_PATTERN_LABELS = listOf("歌曲名 - 歌手", "歌手 - 歌曲名", "歌曲名")
    }
}
