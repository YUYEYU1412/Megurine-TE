package moe.megurine.music.music.store
import android.content.Context
import android.content.SharedPreferences
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import moe.megurine.music.music.AudioQuality
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.FollowedArtist
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.ProfileSection
import moe.megurine.music.music.ProfileSectionItem
import moe.megurine.music.music.DEFAULT_PROFILE_LAYOUT
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.SearchHistoryStore
import moe.megurine.music.music.api.WebDavApi
import moe.megurine.music.music.matchesAlbum
import moe.megurine.music.music.playback.PlayMode
import moe.megurine.music.music.playback.PlaybackController
import moe.megurine.music.music.lyrics.desktop.DesktopLyricService
import moe.megurine.music.MegurineApp
import moe.megurine.music.ui.utils.LibrarySortKey
import moe.megurine.music.ui.utils.LibrarySortSelection
import moe.megurine.music.ui.utils.LibrarySortState
import moe.megurine.music.ui.utils.LibrarySortTarget
import moe.megurine.music.ui.utils.ThemePrefsFile
import org.json.JSONObject

object MusicLibrary {
    private const val PREFS = "music_prefs"
    private const val KEY_HISTORY = "history"
    private const val KEY_PLAYLISTS = "playlists"
    private const val KEY_FAVORITES = "favorites"
    private const val KEY_FOLLOWED_ARTISTS = "followed_artists"
    private const val KEY_FAVORITE_ALBUMS = "favorite_albums"
    private const val KEY_QUALITY = "quality"
    private const val KEY_VOLUME = "volume"
    private const val KEY_PLAYBACK_SPEED = "playback_speed"
    private const val KEY_BUFFER_WAIT = "buffer_wait_seconds"
    private const val KEY_COVER_RADIUS = "cover_corner_radius"
    private const val KEY_COVER_CIRCLE = "cover_circle"
    private const val KEY_COVER_ROTATE = "cover_rotate"
    private const val KEY_LYRIC_CENTERED = "lyric_centered"
    private const val KEY_IMMERSIVE_COVER = "immersive_cover"
    private const val KEY_PLAYER_BACKGROUND = "player_background"
    private const val KEY_FLOW_STYLE = "flow_style"
    private const val KEY_LYRIC_FONT_SIZE = "lyric_font_size"
    private const val KEY_LYRIC_FONT_WEIGHT = "lyric_font_weight"
    private const val KEY_DROP_EMPTY_LYRIC_LINES = "drop_empty_lyric_lines"
    private const val KEY_DESKTOP_LYRIC_ENABLED = "desktop_lyric_enabled"
    private const val KEY_DESKTOP_LYRIC_LOCKED = "desktop_lyric_locked"
    private const val KEY_DESKTOP_LYRIC_FONT_SIZE = "desktop_lyric_font_size"
    private const val KEY_DESKTOP_LYRIC_OPACITY = "desktop_lyric_opacity"
    private const val KEY_DESKTOP_LYRIC_BG = "desktop_lyric_background"
    private const val KEY_DESKTOP_LYRIC_BG_OPACITY = "desktop_lyric_bg_opacity"
    private const val KEY_DESKTOP_LYRIC_CORNER = "desktop_lyric_corner_radius"
    private const val KEY_DESKTOP_LYRIC_WIDTH = "desktop_lyric_width_percent"
    private const val KEY_DESKTOP_LYRIC_TEXT_COLOR = "desktop_lyric_text_color"
    private const val KEY_DESKTOP_LYRIC_WEIGHT = "desktop_lyric_font_weight"
    private const val KEY_DESKTOP_LYRIC_ALIGN = "desktop_lyric_align"
    private const val KEY_DESKTOP_LYRIC_GRADIENT = "desktop_lyric_gradient"
    private const val KEY_DESKTOP_LYRIC_GRADIENT_END = "desktop_lyric_gradient_end"
    private const val KEY_DESKTOP_LYRIC_GRADIENT_VERTICAL = "desktop_lyric_gradient_vertical"
    private const val KEY_DESKTOP_LYRIC_TRANSLATION = "desktop_lyric_translation_mode"
    private const val KEY_DESKTOP_LYRIC_CONTEXT_BEFORE = "desktop_lyric_context_before"
    private const val KEY_DESKTOP_LYRIC_CONTEXT_AFTER = "desktop_lyric_context_after"
    private const val KEY_DESKTOP_LYRIC_AUTO_HIDE = "desktop_lyric_auto_hide_menu"
    private const val KEY_DESKTOP_LYRIC_CLICK_THROUGH = "desktop_lyric_click_through"
    private const val KEY_TITLE_CENTERED = "title_centered"
    private const val KEY_LYRIC_TRANSLATION = "lyric_translation"
    private const val KEY_PLAY_BAR_LYRICS = "play_bar_lyrics"
    private const val KEY_PLAY_BAR_LYRICS_TRANSLATION = "play_bar_lyrics_translation"
    private const val KEY_ADVANCED_MATERIAL = "advanced_material"
    private const val KEY_DYNAMIC_COLOR = "dynamic_color"
    private const val KEY_DYNAMIC_COLOR_SOURCE = "dynamic_color_source"
    private const val KEY_PREDICTIVE_BACK = "predictive_back"
    private const val KEY_DEFAULT_HOME_TAB = "default_home_tab"
    private const val KEY_SORT_LOCAL_KEY = "library_sort_local_key"
    private const val KEY_SORT_LOCAL_DESCENDING = "library_sort_local_descending"
    private const val KEY_SORT_CLOUD_KEY = "library_sort_cloud_key"
    private const val KEY_SORT_CLOUD_DESCENDING = "library_sort_cloud_descending"
    private const val KEY_SORT_FOLDER_KEY = "library_sort_folder_key"
    private const val KEY_SORT_FOLDER_DESCENDING = "library_sort_folder_descending"
    private const val KEY_ADVANCED_MATERIAL_MODE = "advanced_material_mode"
    private const val KEY_EQUALIZER_BAND_PREFIX = "equalizer_band_"
    private const val KEY_EQUALIZER_PRESET = "equalizer_preset"
    private const val KEY_EQUALIZER_BAND_COUNT_MARKER = "equalizer_band_count_marker"
    private const val KEY_AUTO_EQ_PROFILE = "auto_eq_profile"
    private const val KEY_KARAOKE_ENABLED = "karaoke_enabled"
    private const val KEY_KARAOKE_STRENGTH = "karaoke_strength"
    private const val KEY_ADVANCED_EFFECTS_ENABLED = "advanced_effects_enabled"
    private const val KEY_ADVANCED_EFFECT = "advanced_effect"
    private const val KEY_AUDIO_FOCUS = "audio_focus"
    private const val KEY_ALLOW_PLAY_WITH_OTHERS = "allow_play_with_others"
    private const val KEY_HIGH_PRECISION_OUTPUT = "high_precision_output"
    private const val KEY_LIVE_LYRIC = "live_lyric"
    private const val KEY_LIVE_LYRIC_NOTIFICATION = "live_lyric_notification"
    private const val KEY_LIVE_LYRIC_NOTIFICATION_TRANSLATION = "live_lyric_notification_translation"
    private const val KEY_MODERN_STANDBY = "modern_standby"
    private const val KEY_XIAOMI_SUPER_ISLAND_ENABLED = "xiaomi_super_island_enabled"
    private const val KEY_XIAOMI_SUPER_ISLAND_MODE = "xiaomi_super_island_mode"
    private const val KEY_XIAOMI_SUPER_ISLAND_COVER = "xiaomi_super_island_cover"
    private const val KEY_XIAOMI_SUPER_ISLAND_THEME_COLOR = "xiaomi_super_island_theme_color"
    private const val KEY_AUTO_RESUME = "auto_resume"
    private const val KEY_AUDIO_FADE = "audio_fade"
    private const val KEY_NATIVE_PREVIOUS = "native_previous_switch"
    private const val KEY_LYRIC_ROMAN_MODE = "lyric_roman_mode"
    // 旧版「显示音译」开关（已废弃），仅用于一次性迁移到 lyricRomanMode。
    private const val KEY_SHOW_LYRIC_ROMAN_LEGACY = "show_lyric_roman"
    private const val KEY_SEARCH_PLUGIN_ID = "search_plugin_id"
    private const val KEY_SHOW_SOURCE_TAGS = "show_source_tags"
    private const val KEY_FALLBACK_SOURCE = "fallback_source_on_failure"
    private const val KEY_SKIP_SHORT_PREVIEW = "skip_short_preview"
    private const val KEY_PLAYLIST_PREFERENCE_ENABLED = "playlist_preference_enabled"
    private const val KEY_PLAYLIST_PREFERENCES = "playlist_preferences"
    private const val KEY_DOWNLOAD_QUALITY = "download_quality"
    private const val KEY_DOWNLOAD_METADATA = "download_metadata"
    private const val KEY_DOWNLOAD_NAME_PATTERN = "download_name_pattern"
    private const val KEY_DOWNLOAD_PATH = "download_path"
    private const val KEY_DOWNLOAD_TREE_URI = "download_tree_uri"
    private const val KEY_HIDE_SONG_DURATION = "hide_song_duration"
    private const val KEY_HIDE_CONTROLLER_ICONS = "hide_controller_icons"
    private const val KEY_CONTROLLER_RIGHT_ICON = "controller_right_icon"
    private const val KEY_WEBDAV_URL = "webdav_url"
    private const val KEY_WEBDAV_USERNAME = "webdav_username"
    private const val KEY_WEBDAV_PASSWORD = "webdav_password"
    private const val KEY_WEBDAV_CACHE_WHILE_LISTENING = "webdav_cache_while_listening"
    private const val KEY_WEBDAV_FULL_SCAN = "webdav_full_scan"
    private const val KEY_SHOW_CLOUD_TAB = "show_cloud_tab"
    private const val KEY_SCAN_SKIP_SHORT_AUDIO = "scan_skip_short_audio"
    private const val KEY_SHORT_AUDIO_MIN_SECONDS = "short_audio_min_seconds"

    val SHORT_AUDIO_OPTIONS = listOf(15, 30, 45, 60, 90)
    private const val KEY_SCAN_FOLDERS = "scan_folders"
    private const val KEY_PROFILE_LAYOUT = "profile_layout"
    private const val KEY_SESSION_QUEUE = "session_queue"
    private const val KEY_SESSION_INDEX = "session_index"
    private const val KEY_SESSION_POSITION = "session_position"
    private const val KEY_SESSION_MODE = "session_mode"
    private const val KEY_RADIO_SESSION = "radio_session_station"

    private const val SETTINGS_THEME_PREFS = ThemePrefsFile
    private const val SETTINGS_WALLPAPER_PREFS = WallpaperManager.PREFS_FILE
    private const val SETTINGS_SEARCH_HISTORY_PREFS = SearchHistoryStore.PREFS_FILE

    private val BACKUP_FLOAT_KEYS = setOf(
        KEY_VOLUME,
        KEY_PLAYBACK_SPEED,
        KEY_COVER_RADIUS,
        KEY_LYRIC_FONT_SIZE,
        "blur",
        "dim",
        "card_opacity",
        "card_blur",
    )

    private val BACKUP_EXCLUDED_SETTINGS = setOf(
        KEY_HISTORY,
        KEY_PLAYLISTS,
        KEY_FAVORITES,
        KEY_FAVORITE_ALBUMS,
        KEY_WEBDAV_URL,
        KEY_WEBDAV_USERNAME,
        KEY_WEBDAV_PASSWORD,
        KEY_DOWNLOAD_TREE_URI,
        KEY_SESSION_QUEUE,
        KEY_SESSION_INDEX,
        KEY_SESSION_POSITION,
        KEY_SESSION_MODE,
        KEY_RADIO_SESSION,
    )

    private lateinit var appContext: Context
    private lateinit var prefs: SharedPreferences

    private val _history = MutableStateFlow<List<Song>>(emptyList())
    val history: StateFlow<List<Song>> = _history

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists

    private val _favorites = MutableStateFlow<List<Song>>(emptyList())
    val favorites: StateFlow<List<Song>> = _favorites

    private val _followedArtists = MutableStateFlow<List<FollowedArtist>>(emptyList())
    val followedArtists: StateFlow<List<FollowedArtist>> = _followedArtists

    private val _favoriteAlbums = MutableStateFlow<List<FavoriteAlbum>>(emptyList())
    val favoriteAlbums: StateFlow<List<FavoriteAlbum>> = _favoriteAlbums

    private val _settings = MutableStateFlow(MusicSettings())
    val settings: StateFlow<MusicSettings> = _settings

    private val _defaultHomeTab = MutableStateFlow(0)
    val defaultHomeTab: StateFlow<Int> = _defaultHomeTab

    private val _librarySort = MutableStateFlow(LibrarySortState())
    val librarySort: StateFlow<LibrarySortState> = _librarySort

    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var dataGeneration = 0

    fun init(context: Context) {
        appContext = context.applicationContext
        prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        HomeRecommendStore.load()

        _settings.value = loadSettings()
        WebDavApi.init(context)
        _defaultHomeTab.value = prefs.getInt(KEY_DEFAULT_HOME_TAB, 0).coerceIn(0, 3)
        _librarySort.value = loadLibrarySort()

        val generation = ++dataGeneration
        initScope.launch {
            val historyRaw = prefs.getString(KEY_HISTORY, null)
            val playlistsRaw = prefs.getString(KEY_PLAYLISTS, null)
            val favoritesRaw = prefs.getString(KEY_FAVORITES, null)
            val followedRaw = prefs.getString(KEY_FOLLOWED_ARTISTS, null)
            val albumsRaw = prefs.getString(KEY_FAVORITE_ALBUMS, null)
            val history = decodeSongsChecked(historyRaw).also { backupIfCorrupt(KEY_HISTORY, historyRaw, it.failed) }
            val playlists = decodePlaylistsChecked(playlistsRaw).also { backupIfCorrupt(KEY_PLAYLISTS, playlistsRaw, it.failed) }
            val favorites = decodeSongsChecked(favoritesRaw).also { backupIfCorrupt(KEY_FAVORITES, favoritesRaw, it.failed) }
            val followedArtists = decodeFollowedArtistsChecked(followedRaw).also { backupIfCorrupt(KEY_FOLLOWED_ARTISTS, followedRaw, it.failed) }
            val favoriteAlbums = decodeFavoriteAlbumsChecked(albumsRaw).also { backupIfCorrupt(KEY_FAVORITE_ALBUMS, albumsRaw, it.failed) }
            if (generation != dataGeneration) return@launch
            _history.value = history.items
            _playlists.value = playlists.items
            _favorites.value = favorites.items
            _followedArtists.value = followedArtists.items
            _favoriteAlbums.value = favoriteAlbums.items
        }
    }

    private fun backupIfCorrupt(key: String, raw: String?, failed: Boolean) {
        if (!failed || raw.isNullOrBlank() || !::appContext.isInitialized) return
        runCatching {
            val dir = File(appContext.filesDir, "corrupt_backup")
            if (!dir.isDirectory) dir.mkdirs()
            File(dir, "$key-${System.currentTimeMillis()}.json").writeText(raw)
        }.let {}
    }

    private fun loadLibrarySort(): LibrarySortState = LibrarySortState(
        local = loadLibrarySortSelection(KEY_SORT_LOCAL_KEY, KEY_SORT_LOCAL_DESCENDING),
        cloud = loadLibrarySortSelection(KEY_SORT_CLOUD_KEY, KEY_SORT_CLOUD_DESCENDING),
        folder = loadLibrarySortSelection(KEY_SORT_FOLDER_KEY, KEY_SORT_FOLDER_DESCENDING),
    )

    private fun loadLibrarySortSelection(
        keyName: String,
        descendingName: String,
    ): LibrarySortSelection {
        val key = runCatching {
            LibrarySortKey.valueOf(prefs.getString(keyName, null).orEmpty())
        }.getOrNull() ?: LibrarySortKey.TITLE
        return LibrarySortSelection(key, prefs.getBoolean(descendingName, false))
    }

    fun setLibrarySort(
        target: LibrarySortTarget,
        key: LibrarySortKey,
        descending: Boolean,
    ) {
        val (keyName, descendingName) = when (target) {
            LibrarySortTarget.LOCAL -> KEY_SORT_LOCAL_KEY to KEY_SORT_LOCAL_DESCENDING
            LibrarySortTarget.CLOUD -> KEY_SORT_CLOUD_KEY to KEY_SORT_CLOUD_DESCENDING
            LibrarySortTarget.FOLDER -> KEY_SORT_FOLDER_KEY to KEY_SORT_FOLDER_DESCENDING
        }
        prefs.edit()
            .putString(keyName, key.name)
            .putBoolean(descendingName, descending)
            .apply()
        val selection = LibrarySortSelection(key, descending)
        _librarySort.value = when (target) {
            LibrarySortTarget.LOCAL -> _librarySort.value.copy(local = selection)
            LibrarySortTarget.CLOUD -> _librarySort.value.copy(cloud = selection)
            LibrarySortTarget.FOLDER -> _librarySort.value.copy(folder = selection)
        }
    }

    private fun setHistory(list: List<Song>) {
        dataGeneration++
        _history.value = list
    }

    private fun setFavorites(list: List<Song>) {
        dataGeneration++
        _favorites.value = list
    }

    private fun setPlaylists(list: List<Playlist>) {
        dataGeneration++
        _playlists.value = list
    }

    private fun setFavoriteAlbums(list: List<FavoriteAlbum>) {
        dataGeneration++
        _favoriteAlbums.value = list
    }

    private fun setFollowedArtists(list: List<FollowedArtist>) {
        dataGeneration++
        _followedArtists.value = list
        if (::appContext.isInitialized) {
            val context = appContext
            initScope.launch {
                list.forEach { artist -> FollowedArtistAvatarCache.ensure(context, artist) }
                FollowedArtistAvatarCache.prune(context, list)
            }
        }
    }

    fun replaceFollowedArtists(list: List<FollowedArtist>) {
        setFollowedArtists(list)
        prefs.edit().putString(KEY_FOLLOWED_ARTISTS, encodeFollowedArtists(list)).apply()
    }

    fun replaceFavoriteAlbums(list: List<FavoriteAlbum>) {
        setFavoriteAlbums(list)
        prefs.edit().putString(KEY_FAVORITE_ALBUMS, encodeFavoriteAlbums(list)).apply()
    }

    /**
     * 读取罗马音模式，并兼容旧版「显示音译」开关的一次性迁移：
     * 若新 key 从未写过、而旧开关为 true，则映射为「开」并落库，随后清掉旧 key。
     * 迁移只发生一次，之后完全由新 key 决定。
     */
    private fun readLyricRomanModeWithMigration(): String {
        val saved = prefs.getString(KEY_LYRIC_ROMAN_MODE, null)
        if (saved != null) {
            return MusicSettings.normalizeLyricRomanMode(saved)
        }
        val legacyOn = prefs.getBoolean(KEY_SHOW_LYRIC_ROMAN_LEGACY, false)
        val migrated = if (legacyOn) {
            MusicSettings.LYRIC_ROMAN_MODE_ON
        } else {
            MusicSettings.LYRIC_ROMAN_MODE_OFF
        }
        prefs.edit()
            .putString(KEY_LYRIC_ROMAN_MODE, migrated)
            .remove(KEY_SHOW_LYRIC_ROMAN_LEGACY)
            .apply()
        return migrated
    }

    /** 读取 EQ 增益；旧版 10 段配置一次性迁移到 32 段，避免频段错位。 */
    private fun loadEqualizerGains(): List<Float> {
        val count = MusicSettings.EQUALIZER_BAND_COUNT
        val legacy = (0 until 10).map { band ->
            prefs.getFloat(keyEqualizerBand(band), 0f)
        }
        val migrated = if (prefs.getInt(KEY_EQUALIZER_BAND_COUNT_MARKER, 0) == count) {
            List(count) { band ->
                prefs.getFloat(keyEqualizerBand(band), 0f)
                    .coerceIn(-MusicSettings.EQUALIZER_GAIN_LIMIT, MusicSettings.EQUALIZER_GAIN_LIMIT)
            }
        } else {
            MusicSettings.resampleLegacyEqualizerGains(legacy)
        }
        if (prefs.getInt(KEY_EQUALIZER_BAND_COUNT_MARKER, 0) != count) {
            prefs.edit().apply {
                migrated.forEachIndexed { band, gain -> putFloat(keyEqualizerBand(band), gain) }
                putInt(KEY_EQUALIZER_BAND_COUNT_MARKER, count)
            }.apply()
        }
        return migrated
    }

    private fun loadSettings(): MusicSettings = MusicSettings(
        quality = AudioQuality.entries.firstOrNull { it.br == prefs.getInt(KEY_QUALITY, 192) }
            ?: AudioQuality.HIGH,
        volume = prefs.getFloat(KEY_VOLUME, 1f),
        playbackSpeed = prefs.getFloat(KEY_PLAYBACK_SPEED, 1f).let { saved ->
            MusicSettings.PLAYBACK_SPEEDS.firstOrNull { it == saved } ?: 1f
        },
        bufferWaitSeconds = prefs.getInt(KEY_BUFFER_WAIT, MusicSettings.DEFAULT_BUFFER_WAIT_SECONDS)
            .takeIf { it in MusicSettings.BUFFER_WAIT_OPTIONS }
            ?: MusicSettings.DEFAULT_BUFFER_WAIT_SECONDS,
        coverCornerRadius = prefs.getFloat(KEY_COVER_RADIUS, 12f),
        coverCircular = prefs.getBoolean(KEY_COVER_CIRCLE, true),
        coverRotate = prefs.getBoolean(KEY_COVER_ROTATE, false),
        lyricCentered = prefs.getBoolean(KEY_LYRIC_CENTERED, true),
        immersiveCover = prefs.getBoolean(KEY_IMMERSIVE_COVER, false),
        playerBackground = prefs.getString(KEY_PLAYER_BACKGROUND, "blur") ?: "blur",
        flowStyle = prefs.getString(KEY_FLOW_STYLE, "system") ?: "system",
        lyricFontSize = prefs.getFloat(KEY_LYRIC_FONT_SIZE, 24f).coerceIn(14f, 36f),
        lyricFontWeight = MusicSettings.normalizeLyricFontWeight(
            prefs.getInt(KEY_LYRIC_FONT_WEIGHT, MusicSettings.LYRIC_FONT_WEIGHT_DEFAULT),
        ),
        dropEmptyLyricLines = prefs.getBoolean(KEY_DROP_EMPTY_LYRIC_LINES, true),
        desktopLyricEnabled = prefs.getBoolean(KEY_DESKTOP_LYRIC_ENABLED, false),
        desktopLyricLocked = prefs.getBoolean(KEY_DESKTOP_LYRIC_LOCKED, false),
        desktopLyricFontSize = prefs.getFloat(KEY_DESKTOP_LYRIC_FONT_SIZE, 20f).coerceIn(10f, 34f),
        desktopLyricOpacity = prefs.getFloat(KEY_DESKTOP_LYRIC_OPACITY, 1f).coerceIn(0.35f, 1f),
        desktopLyricBackground = prefs.getString(KEY_DESKTOP_LYRIC_BG, "transparent")
            ?.takeIf { it in setOf("transparent", "low", "medium", "high") } ?: "transparent",
        desktopLyricBackgroundOpacity = prefs.getInt(KEY_DESKTOP_LYRIC_BG_OPACITY, 60).coerceIn(10, 90),
        desktopLyricCornerRadius = prefs.getInt(KEY_DESKTOP_LYRIC_CORNER, 18).coerceIn(0, 32),
        desktopLyricWidthPercent = prefs.getInt(KEY_DESKTOP_LYRIC_WIDTH, 90).coerceIn(40, 100),
        desktopLyricTextColor = prefs.getString(KEY_DESKTOP_LYRIC_TEXT_COLOR, "#F4F6FA")
            ?.takeIf { Regex("^#[0-9A-Fa-f]{6}$").matches(it) } ?: "#F4F6FA",
        desktopLyricFontWeight = prefs.getInt(KEY_DESKTOP_LYRIC_WEIGHT, 400)
            .takeIf { it in setOf(300, 400, 500, 600, 700, 800) } ?: 400,
        desktopLyricAlign = prefs.getString(KEY_DESKTOP_LYRIC_ALIGN, "center")
            ?.takeIf { it in setOf("center", "left", "right") } ?: "center",
        desktopLyricGradient = prefs.getBoolean(KEY_DESKTOP_LYRIC_GRADIENT, false),
        desktopLyricGradientEnd = prefs.getString(KEY_DESKTOP_LYRIC_GRADIENT_END, "#9FD8FF")
            ?.takeIf { Regex("^#[0-9A-Fa-f]{6}$").matches(it) } ?: "#9FD8FF",
        desktopLyricGradientVertical = prefs.getBoolean(KEY_DESKTOP_LYRIC_GRADIENT_VERTICAL, false),
        desktopLyricTranslationMode = prefs.getString(KEY_DESKTOP_LYRIC_TRANSLATION, "bilingual")
            ?.takeIf { it in setOf("original", "bilingual", "translated") } ?: "bilingual",
        desktopLyricContextBefore = prefs.getInt(KEY_DESKTOP_LYRIC_CONTEXT_BEFORE, 0).coerceIn(0, 2),
        desktopLyricContextAfter = prefs.getInt(KEY_DESKTOP_LYRIC_CONTEXT_AFTER, 1).coerceIn(0, 2),
        desktopLyricAutoHideMenu = prefs.getBoolean(KEY_DESKTOP_LYRIC_AUTO_HIDE, true),
        desktopLyricClickThrough = prefs.getBoolean(KEY_DESKTOP_LYRIC_CLICK_THROUGH, false),
        titleCentered = prefs.getBoolean(KEY_TITLE_CENTERED, true),
        showLyricsTranslation = prefs.getBoolean(KEY_LYRIC_TRANSLATION, true),
        playBarLyrics = prefs.getBoolean(KEY_PLAY_BAR_LYRICS, false),
        playBarLyricsTranslation = prefs.getBoolean(KEY_PLAY_BAR_LYRICS_TRANSLATION, false),
        advancedMaterial = readAdvancedMaterial(),
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false),
        dynamicColorSource = prefs.getString(KEY_DYNAMIC_COLOR_SOURCE, null)
            ?.takeIf { it in MusicSettings.DYNAMIC_COLOR_SOURCES }
            ?: MusicSettings.DYNAMIC_COLOR_SOURCE_ARTWORK,
        predictiveBack = prefs.getBoolean(KEY_PREDICTIVE_BACK, false),
        equalizerGains = loadEqualizerGains(),
        equalizerPreset = prefs.getInt(KEY_EQUALIZER_PRESET, MusicSettings.EQUALIZER_PRESET_CUSTOM)
            .coerceIn(0, MusicSettings.EQUALIZER_PRESET_TABS.lastIndex),
        autoEqProfileName = prefs.getString(KEY_AUTO_EQ_PROFILE, null).orEmpty(),
        karaokeEnabled = prefs.getBoolean(KEY_KARAOKE_ENABLED, false),
        karaokeStrength = prefs.getFloat(KEY_KARAOKE_STRENGTH, MusicSettings.KARAOKE_STRENGTH_DEFAULT)
            .coerceIn(0f, 1f),
        advancedEffectsEnabled = prefs.getBoolean(KEY_ADVANCED_EFFECTS_ENABLED, false),
        advancedEffect = prefs.getInt(KEY_ADVANCED_EFFECT, 0)
            .coerceIn(0, MusicSettings.ADVANCED_EFFECT_TITLES.lastIndex),
        allowPlayWithOthers = readAllowPlayWithOthers(),
        highPrecisionOutput = prefs.getBoolean(KEY_HIGH_PRECISION_OUTPUT, false),
        liveLyric = prefs.getBoolean(KEY_LIVE_LYRIC, false),
        liveLyricNotification = prefs.getBoolean(KEY_LIVE_LYRIC_NOTIFICATION, false),
        liveLyricNotificationTranslation = prefs.getBoolean(KEY_LIVE_LYRIC_NOTIFICATION_TRANSLATION, false),
        modernStandby = prefs.getBoolean(KEY_MODERN_STANDBY, false),
        xiaomiSuperIslandEnabled = prefs.getBoolean(KEY_XIAOMI_SUPER_ISLAND_ENABLED, false),
        xiaomiSuperIslandMode = prefs.getInt(KEY_XIAOMI_SUPER_ISLAND_MODE, 0).coerceIn(0, 2),
        xiaomiSuperIslandCover = prefs.getBoolean(KEY_XIAOMI_SUPER_ISLAND_COVER, false),
        xiaomiSuperIslandThemeColor = prefs.getBoolean(KEY_XIAOMI_SUPER_ISLAND_THEME_COLOR, false),
        autoResume = prefs.getBoolean(KEY_AUTO_RESUME, false),
        audioFade = prefs.getBoolean(KEY_AUDIO_FADE, true),
        nativePreviousSwitch = prefs.getBoolean(KEY_NATIVE_PREVIOUS, false),
        lyricRomanMode = readLyricRomanModeWithMigration(),
        searchPluginId = prefs.getString(KEY_SEARCH_PLUGIN_ID, null).orEmpty(),
        showSourceTags = prefs.getBoolean(KEY_SHOW_SOURCE_TAGS, true),
        fallbackSourceOnFailure = prefs.getBoolean(KEY_FALLBACK_SOURCE, true),
        skipShortPreview = prefs.getBoolean(KEY_SKIP_SHORT_PREVIEW, false),
        playlistPreferenceEnabled = prefs.getBoolean(KEY_PLAYLIST_PREFERENCE_ENABLED, false),
        playlistPreferences = prefs.getString(KEY_PLAYLIST_PREFERENCES, null)
            ?.split('\n')
            ?.map { if (it == "VOCOLOID" || it == "VOCALOID") "网络" else it }
            ?.filter { it in MusicSettings.PLAYLIST_PREFERENCES }
            ?.distinct()
            ?: emptyList(),
        downloadQuality = AudioQuality.entries.firstOrNull {
            it.br == prefs.getInt(KEY_DOWNLOAD_QUALITY, 128)
        } ?: AudioQuality.STANDARD,
        downloadMetadata = prefs.getBoolean(KEY_DOWNLOAD_METADATA, true),
        downloadNamePattern = prefs.getString(KEY_DOWNLOAD_NAME_PATTERN, null)
            ?.takeIf { it in MusicSettings.DOWNLOAD_NAME_PATTERNS }
            ?: MusicSettings.DOWNLOAD_NAME_SONG_ARTIST,
        downloadPath = prefs.getString(KEY_DOWNLOAD_PATH, null)
            ?.takeIf { it.isNotBlank() } ?: MusicSettings.DEFAULT_DOWNLOAD_PATH,
        downloadTreeUri = prefs.getString(KEY_DOWNLOAD_TREE_URI, null) ?: "",
        hideSongDuration = prefs.getBoolean(KEY_HIDE_SONG_DURATION, false),
        hideControllerIcons = prefs.getBoolean(KEY_HIDE_CONTROLLER_ICONS, false),
        controllerRightIcon = prefs.getString(KEY_CONTROLLER_RIGHT_ICON, null)
            ?.takeIf { it in listOf(MusicSettings.CONTROLLER_ICON_FAVORITE, MusicSettings.CONTROLLER_ICON_CLOSE) }
            ?: MusicSettings.CONTROLLER_ICON_FAVORITE,
        webdavUrl = prefs.getString(KEY_WEBDAV_URL, null).orEmpty(),
        webdavUsername = prefs.getString(KEY_WEBDAV_USERNAME, null).orEmpty(),
        webdavPassword = prefs.getString(KEY_WEBDAV_PASSWORD, null).orEmpty(),
        webdavCacheWhileListening = prefs.getBoolean(KEY_WEBDAV_CACHE_WHILE_LISTENING, false),
        webdavFullScan = prefs.getBoolean(KEY_WEBDAV_FULL_SCAN, false),
        showCloudTab = prefs.getBoolean(KEY_SHOW_CLOUD_TAB, false),
        skipShortAudio = prefs.getBoolean(KEY_SCAN_SKIP_SHORT_AUDIO, true),
        shortAudioMinSeconds = prefs.getInt(KEY_SHORT_AUDIO_MIN_SECONDS, 30)
            .takeIf { it in SHORT_AUDIO_OPTIONS } ?: 30,
        scanFolders = prefs.getString(KEY_SCAN_FOLDERS, null)
            ?.split('\n')
            ?.filter { it.isNotBlank() }
            ?: emptyList(),
        profileLayout = decodeProfileLayout(prefs.getString(KEY_PROFILE_LAYOUT, null)),
    )

    fun exportSettingsJson(): org.json.JSONObject {
        val obj = org.json.JSONObject().also { target ->
            prefs.all.forEach { (key, value) ->
                if (key !in BACKUP_EXCLUDED_SETTINGS) putJsonValue(target, key, value)
            }
        }

        obj.put(SETTINGS_THEME_PREFS, exportPrefsJson(SETTINGS_THEME_PREFS))
        obj.put(SETTINGS_WALLPAPER_PREFS, exportPrefsJson(SETTINGS_WALLPAPER_PREFS))
        obj.put(SETTINGS_SEARCH_HISTORY_PREFS, exportPrefsJson(SETTINGS_SEARCH_HISTORY_PREFS))
        return obj
    }

    fun importSettingsJson(json: org.json.JSONObject) {
        val editor = prefs.edit()
        json.keys().forEach { key ->
            val value = json.opt(key)

            if (key in BACKUP_EXCLUDED_SETTINGS || value is org.json.JSONObject) return@forEach
            applyJsonValue(editor, key, value)
        }
        editor.apply()
        importPrefsJson(SETTINGS_THEME_PREFS, json.optJSONObject(SETTINGS_THEME_PREFS))
        importPrefsJson(SETTINGS_WALLPAPER_PREFS, json.optJSONObject(SETTINGS_WALLPAPER_PREFS))
        importPrefsJson(SETTINGS_SEARCH_HISTORY_PREFS, json.optJSONObject(SETTINGS_SEARCH_HISTORY_PREFS))
        SearchHistoryStore.reload()
        _settings.value = loadSettings()
        _defaultHomeTab.value = prefs.getInt(KEY_DEFAULT_HOME_TAB, 0).coerceIn(0, 3)
        _librarySort.value = loadLibrarySort()
        decodeFollowedArtistsChecked(prefs.getString(KEY_FOLLOWED_ARTISTS, null)).let {
            if (!it.failed) _followedArtists.value = it.items
        }
        decodeFavoriteAlbumsChecked(prefs.getString(KEY_FAVORITE_ALBUMS, null)).let {
            if (!it.failed) _favoriteAlbums.value = it.items
        }
        WallpaperManager.reloadSettings()
    }

    private fun exportPrefsJson(name: String): org.json.JSONObject =
        org.json.JSONObject().also { obj ->
            appContext.getSharedPreferences(name, Context.MODE_PRIVATE).all.forEach { (key, value) ->
                putJsonValue(obj, key, value)
            }
        }

    private fun importPrefsJson(name: String, json: org.json.JSONObject?) {
        if (json == null) return
        val editor = appContext.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
        json.keys().forEach { key -> applyJsonValue(editor, key, json.opt(key)) }
        editor.apply()
    }

    private fun putJsonValue(obj: org.json.JSONObject, key: String, value: Any?) {
        when (value) {
            is Boolean -> obj.put(key, value)
            is Int -> obj.put(key, value)
            is Long -> obj.put(key, value)
            is Float -> obj.put(key, value)
            is String -> obj.put(key, value)
        }
    }

    private fun applyJsonValue(editor: SharedPreferences.Editor, key: String, value: Any?) {
        if (key in BACKUP_FLOAT_KEYS && value is Number) {
            editor.putFloat(key, value.toFloat())
            return
        }
        when (value) {
            is Boolean -> editor.putBoolean(key, value)
            is Int -> editor.putInt(key, value)
            is Long -> editor.putLong(key, value)
            is Float -> editor.putFloat(key, value)
            is Double -> editor.putFloat(key, value.toFloat())
            is String -> editor.putString(key, value)
        }
    }

    fun setQuality(quality: AudioQuality) {
        _settings.value = _settings.value.copy(quality = quality)
        prefs.edit().putInt(KEY_QUALITY, quality.br).apply()
    }

    fun setVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        _settings.value = _settings.value.copy(volume = v)
        prefs.edit().putFloat(KEY_VOLUME, v).apply()
    }

    fun setPlaybackSpeed(speed: Float) {
        val v = MusicSettings.PLAYBACK_SPEEDS.firstOrNull { it == speed } ?: 1f
        _settings.value = _settings.value.copy(playbackSpeed = v)
        prefs.edit().putFloat(KEY_PLAYBACK_SPEED, v).apply()
    }

    fun setBufferWaitSeconds(seconds: Int) {
        val v = seconds.takeIf { it in MusicSettings.BUFFER_WAIT_OPTIONS }
            ?: MusicSettings.DEFAULT_BUFFER_WAIT_SECONDS
        _settings.value = _settings.value.copy(bufferWaitSeconds = v)
        prefs.edit().putInt(KEY_BUFFER_WAIT, v).apply()
    }

    fun setCoverCircular(circular: Boolean) {
        _settings.value = _settings.value.copy(coverCircular = circular)
        prefs.edit().putBoolean(KEY_COVER_CIRCLE, circular).apply()
    }

    fun setCoverRotate(enabled: Boolean) {
        _settings.value = _settings.value.copy(coverRotate = enabled)
        prefs.edit().putBoolean(KEY_COVER_ROTATE, enabled).apply()
    }

    private fun keyEqualizerBand(band: Int): String = "$KEY_EQUALIZER_BAND_PREFIX$band"

    fun setEqualizerGain(band: Int, gain: Float) {
        if (band !in 0 until MusicSettings.EQUALIZER_BAND_COUNT) return
        val snapped = ((gain / MusicSettings.EQUALIZER_GAIN_STEP).roundToInt() *
            MusicSettings.EQUALIZER_GAIN_STEP)
            .coerceIn(-MusicSettings.EQUALIZER_GAIN_LIMIT, MusicSettings.EQUALIZER_GAIN_LIMIT)
        val current = _settings.value.equalizerGains
        if (current.getOrNull(band) == snapped) return
        val updated = current.toMutableList()
        updated[band] = snapped
        _settings.value = _settings.value.copy(
            equalizerGains = updated,
            equalizerPreset = MusicSettings.EQUALIZER_PRESET_CUSTOM,
            autoEqProfileName = "",
        )
        prefs.edit()
            .putFloat(keyEqualizerBand(band), snapped)
            .putInt(KEY_EQUALIZER_PRESET, MusicSettings.EQUALIZER_PRESET_CUSTOM)
            .putString(KEY_AUTO_EQ_PROFILE, "")
            .apply()
    }

    fun selectEqualizerPreset(index: Int) {
        val preset = MusicSettings.EQUALIZER_PRESET_TABS.getOrNull(index) ?: return
        val gains = MusicSettings.EQUALIZER_PRESETS[preset]
        val editor = prefs.edit()
        if (gains == null) {
            _settings.value = _settings.value.copy(
                equalizerPreset = MusicSettings.EQUALIZER_PRESET_CUSTOM,
                autoEqProfileName = "",
            )
            editor.putInt(KEY_EQUALIZER_PRESET, MusicSettings.EQUALIZER_PRESET_CUSTOM)
        } else {
            _settings.value = _settings.value.copy(
                equalizerGains = gains,
                equalizerPreset = index,
                autoEqProfileName = "",
            )
            gains.forEachIndexed { band, gain -> editor.putFloat(keyEqualizerBand(band), gain) }
            editor.putInt(KEY_EQUALIZER_PRESET, index)
        }
        editor.putString(KEY_AUTO_EQ_PROFILE, "")
        editor.apply()
    }

    fun applyAutoEqProfile(profileName: String, gains: List<Float>) {
        if (gains.size != MusicSettings.EQUALIZER_BAND_COUNT) return
        val editor = prefs.edit()
        gains.forEachIndexed { band, gain -> editor.putFloat(keyEqualizerBand(band), gain) }
        editor.putInt(KEY_EQUALIZER_PRESET, MusicSettings.EQUALIZER_PRESET_CUSTOM)
        editor.putString(KEY_AUTO_EQ_PROFILE, profileName)
        editor.apply()
        _settings.value = _settings.value.copy(
            equalizerGains = gains,
            equalizerPreset = MusicSettings.EQUALIZER_PRESET_CUSTOM,
            autoEqProfileName = profileName,
        )
    }

    fun resetEqualizer() {
        _settings.value = _settings.value.copy(
            equalizerGains = List(MusicSettings.EQUALIZER_BAND_COUNT) { 0f },
            equalizerPreset = MusicSettings.EQUALIZER_PRESET_CUSTOM,
            autoEqProfileName = "",
        )
        val editor = prefs.edit()
        repeat(MusicSettings.EQUALIZER_BAND_COUNT) { band ->
            editor.remove(keyEqualizerBand(band))
        }
        editor.putInt(KEY_EQUALIZER_PRESET, MusicSettings.EQUALIZER_PRESET_CUSTOM)
        editor.putString(KEY_AUTO_EQ_PROFILE, "")
        editor.apply()
    }

    fun setKaraokeEnabled(enabled: Boolean) {
        if (_settings.value.karaokeEnabled == enabled) return
        _settings.value = _settings.value.copy(karaokeEnabled = enabled)
        prefs.edit().putBoolean(KEY_KARAOKE_ENABLED, enabled).apply()
    }

    fun setKaraokeStrength(strength: Float) {
        val value = strength.coerceIn(0f, 1f)
        if (_settings.value.karaokeStrength == value) return
        _settings.value = _settings.value.copy(karaokeStrength = value)
        prefs.edit().putFloat(KEY_KARAOKE_STRENGTH, value).apply()
    }

    fun setAdvancedEffectsEnabled(enabled: Boolean) {
        if (_settings.value.advancedEffectsEnabled == enabled) return
        _settings.value = _settings.value.copy(advancedEffectsEnabled = enabled)
        prefs.edit().putBoolean(KEY_ADVANCED_EFFECTS_ENABLED, enabled).apply()
    }

    fun setAdvancedEffect(index: Int) {
        val value = index.coerceIn(0, MusicSettings.ADVANCED_EFFECT_TITLES.lastIndex)
        if (_settings.value.advancedEffect == value) return
        _settings.value = _settings.value.copy(advancedEffect = value)
        prefs.edit().putInt(KEY_ADVANCED_EFFECT, value).apply()
    }

    fun setHighPrecisionOutput(enabled: Boolean) {
        _settings.value = _settings.value.copy(highPrecisionOutput = enabled)
        prefs.edit().putBoolean(KEY_HIGH_PRECISION_OUTPUT, enabled).apply()
    }

    fun setLiveLyric(enabled: Boolean) {
        _settings.value = _settings.value.copy(liveLyric = enabled)
        prefs.edit().putBoolean(KEY_LIVE_LYRIC, enabled).apply()
    }

    fun setLiveLyricNotification(enabled: Boolean) {
        _settings.value = _settings.value.copy(liveLyricNotification = enabled)
        prefs.edit().putBoolean(KEY_LIVE_LYRIC_NOTIFICATION, enabled).apply()
        PlaybackController.refreshLiveLyric()
    }

    fun setLiveLyricNotificationTranslation(enabled: Boolean) {
        _settings.value = _settings.value.copy(liveLyricNotificationTranslation = enabled)
        prefs.edit().putBoolean(KEY_LIVE_LYRIC_NOTIFICATION_TRANSLATION, enabled).apply()
    }

    fun setModernStandby(enabled: Boolean) {
        _settings.value = _settings.value.copy(modernStandby = enabled)
        prefs.edit().putBoolean(KEY_MODERN_STANDBY, enabled).apply()
    }

    fun setXiaomiSuperIslandEnabled(enabled: Boolean) {
        _settings.value = _settings.value.copy(xiaomiSuperIslandEnabled = enabled)
        prefs.edit().putBoolean(KEY_XIAOMI_SUPER_ISLAND_ENABLED, enabled).apply()
        PlaybackController.refreshLiveLyric()
    }

    fun setXiaomiSuperIslandMode(mode: Int) {
        val value = mode.coerceIn(0, 2)
        _settings.value = _settings.value.copy(xiaomiSuperIslandMode = value)
        prefs.edit().putInt(KEY_XIAOMI_SUPER_ISLAND_MODE, value).apply()
    }

    fun setXiaomiSuperIslandCover(enabled: Boolean) {
        _settings.value = _settings.value.copy(xiaomiSuperIslandCover = enabled)
        prefs.edit().putBoolean(KEY_XIAOMI_SUPER_ISLAND_COVER, enabled).apply()
    }

    fun setXiaomiSuperIslandThemeColor(enabled: Boolean) {
        _settings.value = _settings.value.copy(xiaomiSuperIslandThemeColor = enabled)
        prefs.edit().putBoolean(KEY_XIAOMI_SUPER_ISLAND_THEME_COLOR, enabled).apply()
    }

    fun setDownloadQuality(quality: AudioQuality) {
        _settings.value = _settings.value.copy(downloadQuality = quality)
        prefs.edit().putInt(KEY_DOWNLOAD_QUALITY, quality.br).apply()
    }

    fun setDownloadMetadata(enabled: Boolean) {
        _settings.value = _settings.value.copy(downloadMetadata = enabled)
        prefs.edit().putBoolean(KEY_DOWNLOAD_METADATA, enabled).apply()
    }

    fun setDownloadPath(path: String, treeUri: String? = null) {
        val uri = treeUri ?: ""
        val normalized = path.trim().ifBlank { MusicSettings.DEFAULT_DOWNLOAD_PATH }
            .let { if (it.endsWith('/')) it else "$it/" }
        _settings.value = _settings.value.copy(downloadPath = normalized, downloadTreeUri = uri)
        prefs.edit()
            .putString(KEY_DOWNLOAD_TREE_URI, uri)
            .putString(KEY_DOWNLOAD_PATH, normalized)
            .apply()
    }

    fun setImmersiveCover(enabled: Boolean) {
        _settings.value = _settings.value.copy(immersiveCover = enabled)
        prefs.edit().putBoolean(KEY_IMMERSIVE_COVER, enabled).apply()
    }

    fun setPlayerBackground(mode: String) {
        _settings.value = _settings.value.copy(playerBackground = mode)
        prefs.edit().putString(KEY_PLAYER_BACKGROUND, mode).apply()
    }

    fun setFlowStyle(style: String) {
        _settings.value = _settings.value.copy(flowStyle = style)
        prefs.edit().putString(KEY_FLOW_STYLE, style).apply()
    }

    fun setLyricCentered(centered: Boolean) {
        _settings.value = _settings.value.copy(lyricCentered = centered)
        prefs.edit().putBoolean(KEY_LYRIC_CENTERED, centered).apply()
    }

    fun setLyricFontWeight(weight: Int) {
        val v = MusicSettings.normalizeLyricFontWeight(weight)
        _settings.value = _settings.value.copy(lyricFontWeight = v)
        prefs.edit().putInt(KEY_LYRIC_FONT_WEIGHT, v).apply()
    }

    fun setLyricFontSize(size: Float) {
        val v = size.coerceIn(14f, 36f)
        _settings.value = _settings.value.copy(lyricFontSize = v)
        prefs.edit().putFloat(KEY_LYRIC_FONT_SIZE, v).apply()
    }

    fun setDropEmptyLyricLines(enabled: Boolean) {
        _settings.value = _settings.value.copy(dropEmptyLyricLines = enabled)
        prefs.edit().putBoolean(KEY_DROP_EMPTY_LYRIC_LINES, enabled).apply()
        PlaybackController.refreshLiveLyric()
    }

    fun setDesktopLyricEnabled(enabled: Boolean) {
        _settings.value = _settings.value.copy(desktopLyricEnabled = enabled)
        prefs.edit().putBoolean(KEY_DESKTOP_LYRIC_ENABLED, enabled).apply()
        if (enabled) PlaybackController.refreshLiveLyric()
        DesktopLyricService.sync(MegurineApp.instance, enabled)
    }

    fun setDesktopLyricLocked(locked: Boolean) {
        _settings.value = _settings.value.copy(desktopLyricLocked = locked)
        prefs.edit().putBoolean(KEY_DESKTOP_LYRIC_LOCKED, locked).apply()
    }

    fun setDesktopLyricFontSize(size: Float) {
        val v = size.coerceIn(10f, 34f)
        _settings.value = _settings.value.copy(desktopLyricFontSize = v)
        prefs.edit().putFloat(KEY_DESKTOP_LYRIC_FONT_SIZE, v).apply()
    }

    fun setDesktopLyricOpacity(opacity: Float) {
        val v = opacity.coerceIn(0.35f, 1f)
        _settings.value = _settings.value.copy(desktopLyricOpacity = v)
        prefs.edit().putFloat(KEY_DESKTOP_LYRIC_OPACITY, v).apply()
    }

    fun resetDesktopLyricPosition() {
        MegurineApp.instance.getSharedPreferences("megurine_desktop_lyric_overlay", Context.MODE_PRIVATE)
            .edit().remove("compact_x_v1").remove("compact_y_v1").apply()
        DesktopLyricService.resetPosition()
    }

    fun setDesktopLyricBackground(mode: String) {
        val v = mode.takeIf { it in setOf("transparent", "low", "medium", "high") } ?: "transparent"
        _settings.value = _settings.value.copy(desktopLyricBackground = v)
        prefs.edit().putString(KEY_DESKTOP_LYRIC_BG, v).apply()
    }

    fun setDesktopLyricBackgroundOpacity(value: Int) {
        val v = value.coerceIn(10, 90)
        _settings.value = _settings.value.copy(desktopLyricBackgroundOpacity = v)
        prefs.edit().putInt(KEY_DESKTOP_LYRIC_BG_OPACITY, v).apply()
    }

    fun setDesktopLyricCornerRadius(value: Int) {
        val v = value.coerceIn(0, 32)
        _settings.value = _settings.value.copy(desktopLyricCornerRadius = v)
        prefs.edit().putInt(KEY_DESKTOP_LYRIC_CORNER, v).apply()
    }

    fun setDesktopLyricWidthPercent(value: Int) {
        val v = value.coerceIn(40, 100)
        _settings.value = _settings.value.copy(desktopLyricWidthPercent = v)
        prefs.edit().putInt(KEY_DESKTOP_LYRIC_WIDTH, v).apply()
    }

    fun setDesktopLyricTextColor(color: String) {
        val v = color.takeIf { Regex("^#[0-9A-Fa-f]{6}$").matches(it) } ?: "#F4F6FA"
        _settings.value = _settings.value.copy(desktopLyricTextColor = v)
        prefs.edit().putString(KEY_DESKTOP_LYRIC_TEXT_COLOR, v).apply()
    }

    fun setDesktopLyricFontWeight(weight: Int) {
        val v = weight.takeIf { it in setOf(300, 400, 500, 600, 700, 800) } ?: 400
        _settings.value = _settings.value.copy(desktopLyricFontWeight = v)
        prefs.edit().putInt(KEY_DESKTOP_LYRIC_WEIGHT, v).apply()
    }

    fun setDesktopLyricAlign(align: String) {
        val v = align.takeIf { it in setOf("center", "left", "right") } ?: "center"
        _settings.value = _settings.value.copy(desktopLyricAlign = v)
        prefs.edit().putString(KEY_DESKTOP_LYRIC_ALIGN, v).apply()
    }

    fun setDesktopLyricGradient(enabled: Boolean) {
        _settings.value = _settings.value.copy(desktopLyricGradient = enabled)
        prefs.edit().putBoolean(KEY_DESKTOP_LYRIC_GRADIENT, enabled).apply()
    }

    fun setDesktopLyricGradientEnd(color: String) {
        val v = color.takeIf { Regex("^#[0-9A-Fa-f]{6}$").matches(it) } ?: "#9FD8FF"
        _settings.value = _settings.value.copy(desktopLyricGradientEnd = v)
        prefs.edit().putString(KEY_DESKTOP_LYRIC_GRADIENT_END, v).apply()
    }

    fun setDesktopLyricGradientVertical(enabled: Boolean) {
        _settings.value = _settings.value.copy(desktopLyricGradientVertical = enabled)
        prefs.edit().putBoolean(KEY_DESKTOP_LYRIC_GRADIENT_VERTICAL, enabled).apply()
    }

    fun setDesktopLyricTranslationMode(mode: String) {
        val v = mode.takeIf { it in setOf("original", "bilingual", "translated") } ?: "bilingual"
        _settings.value = _settings.value.copy(desktopLyricTranslationMode = v)
        prefs.edit().putString(KEY_DESKTOP_LYRIC_TRANSLATION, v).apply()
    }

    fun setDesktopLyricContextBefore(count: Int) {
        val v = count.coerceIn(0, 2)
        _settings.value = _settings.value.copy(desktopLyricContextBefore = v)
        prefs.edit().putInt(KEY_DESKTOP_LYRIC_CONTEXT_BEFORE, v).apply()
    }

    fun setDesktopLyricContextAfter(count: Int) {
        val v = count.coerceIn(0, 2)
        _settings.value = _settings.value.copy(desktopLyricContextAfter = v)
        prefs.edit().putInt(KEY_DESKTOP_LYRIC_CONTEXT_AFTER, v).apply()
    }

    fun setDesktopLyricAutoHideMenu(enabled: Boolean) {
        _settings.value = _settings.value.copy(desktopLyricAutoHideMenu = enabled)
        prefs.edit().putBoolean(KEY_DESKTOP_LYRIC_AUTO_HIDE, enabled).apply()
    }

    fun setDesktopLyricClickThrough(enabled: Boolean) {
        _settings.value = _settings.value.copy(desktopLyricClickThrough = enabled)
        prefs.edit().putBoolean(KEY_DESKTOP_LYRIC_CLICK_THROUGH, enabled).apply()
    }

    fun setTitleCentered(centered: Boolean) {
        _settings.value = _settings.value.copy(titleCentered = centered)
        prefs.edit().putBoolean(KEY_TITLE_CENTERED, centered).apply()
    }

    fun setShowLyricsTranslation(show: Boolean) {
        _settings.value = _settings.value.copy(showLyricsTranslation = show)
        prefs.edit().putBoolean(KEY_LYRIC_TRANSLATION, show).apply()
    }

    fun setPlayBarLyrics(enabled: Boolean) {
        _settings.value = _settings.value.copy(playBarLyrics = enabled)
        prefs.edit().putBoolean(KEY_PLAY_BAR_LYRICS, enabled).apply()
        PlaybackController.refreshLiveLyric()
    }

    fun setPlayBarLyricsTranslation(enabled: Boolean) {
        _settings.value = _settings.value.copy(playBarLyricsTranslation = enabled)
        prefs.edit().putBoolean(KEY_PLAY_BAR_LYRICS_TRANSLATION, enabled).apply()
    }

    fun setAllowPlayWithOthers(allowed: Boolean) {
        _settings.value = _settings.value.copy(allowPlayWithOthers = allowed)
        prefs.edit().putBoolean(KEY_ALLOW_PLAY_WITH_OTHERS, allowed).apply()
    }

    fun setAutoResume(enabled: Boolean) {
        _settings.value = _settings.value.copy(autoResume = enabled)
        prefs.edit().putBoolean(KEY_AUTO_RESUME, enabled).apply()
    }

    fun setAudioFade(enabled: Boolean) {
        _settings.value = _settings.value.copy(audioFade = enabled)
        prefs.edit().putBoolean(KEY_AUDIO_FADE, enabled).apply()
    }

    fun setNativePreviousSwitch(enabled: Boolean) {
        _settings.value = _settings.value.copy(nativePreviousSwitch = enabled)
        prefs.edit().putBoolean(KEY_NATIVE_PREVIOUS, enabled).apply()
    }

    fun setLyricRomanMode(mode: String) {
        val normalized = MusicSettings.normalizeLyricRomanMode(mode)
        _settings.value = _settings.value.copy(lyricRomanMode = normalized)
        prefs.edit().putString(KEY_LYRIC_ROMAN_MODE, normalized).apply()
    }

    fun setSearchPluginId(id: String) {
        val normalized = id.trim()
        if (_settings.value.searchPluginId == normalized) return
        _settings.value = _settings.value.copy(searchPluginId = normalized)
        prefs.edit().putString(KEY_SEARCH_PLUGIN_ID, normalized).apply()
    }

    fun setShowSourceTags(show: Boolean) {
        _settings.value = _settings.value.copy(showSourceTags = show)
        prefs.edit().putBoolean(KEY_SHOW_SOURCE_TAGS, show).apply()
    }

    fun setFallbackSourceOnFailure(enabled: Boolean) {
        _settings.value = _settings.value.copy(fallbackSourceOnFailure = enabled)
        prefs.edit().putBoolean(KEY_FALLBACK_SOURCE, enabled).apply()
    }

    fun setSkipShortPreview(enabled: Boolean) {
        _settings.value = _settings.value.copy(skipShortPreview = enabled)
        prefs.edit().putBoolean(KEY_SKIP_SHORT_PREVIEW, enabled).apply()
    }

    fun setPlaylistPreferenceEnabled(enabled: Boolean) {
        _settings.value = _settings.value.copy(playlistPreferenceEnabled = enabled)
        prefs.edit().putBoolean(KEY_PLAYLIST_PREFERENCE_ENABLED, enabled).apply()
    }

    fun setPlaylistPreferences(values: List<String>) {
        val normalized = values.filter { it in MusicSettings.PLAYLIST_PREFERENCES }.distinct()
        _settings.value = _settings.value.copy(playlistPreferences = normalized)
        prefs.edit().putString(KEY_PLAYLIST_PREFERENCES, normalized.joinToString("\n")).apply()
    }

    fun setDownloadNamePattern(pattern: String) {
        val normalized = pattern.takeIf { it in MusicSettings.DOWNLOAD_NAME_PATTERNS }
            ?: MusicSettings.DOWNLOAD_NAME_SONG_ARTIST
        _settings.value = _settings.value.copy(downloadNamePattern = normalized)
        prefs.edit().putString(KEY_DOWNLOAD_NAME_PATTERN, normalized).apply()
    }

    fun setHideSongDuration(hide: Boolean) {
        _settings.value = _settings.value.copy(hideSongDuration = hide)
        prefs.edit().putBoolean(KEY_HIDE_SONG_DURATION, hide).apply()
    }

    fun setHideControllerIcons(hide: Boolean) {
        _settings.value = _settings.value.copy(hideControllerIcons = hide)
        prefs.edit().putBoolean(KEY_HIDE_CONTROLLER_ICONS, hide).apply()
    }

    fun setControllerRightIcon(icon: String) {
        val normalized = icon.takeIf {
            it in listOf(MusicSettings.CONTROLLER_ICON_FAVORITE, MusicSettings.CONTROLLER_ICON_CLOSE)
        } ?: MusicSettings.CONTROLLER_ICON_FAVORITE
        _settings.value = _settings.value.copy(controllerRightIcon = normalized)
        prefs.edit().putString(KEY_CONTROLLER_RIGHT_ICON, normalized).apply()
    }

    fun setDefaultHomeTab(tab: Int) {
        val normalized = tab.coerceIn(0, 3)
        _defaultHomeTab.value = normalized
        prefs.edit().putInt(KEY_DEFAULT_HOME_TAB, normalized).apply()
    }

    fun setAdvancedMaterial(enabled: Boolean) {
        _settings.value = _settings.value.copy(advancedMaterial = enabled)
        prefs.edit().putBoolean(KEY_ADVANCED_MATERIAL, enabled).apply()
    }

    fun setDynamicColor(enabled: Boolean) {
        _settings.value = _settings.value.copy(dynamicColor = enabled)
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
    }

    fun setDynamicColorSource(source: String) {
        val normalized = source.takeIf { it in MusicSettings.DYNAMIC_COLOR_SOURCES }
            ?: MusicSettings.DYNAMIC_COLOR_SOURCE_ARTWORK
        _settings.value = _settings.value.copy(dynamicColorSource = normalized)
        prefs.edit().putString(KEY_DYNAMIC_COLOR_SOURCE, normalized).apply()
    }

    fun setPredictiveBack(enabled: Boolean) {
        _settings.value = _settings.value.copy(predictiveBack = enabled)
        prefs.edit().putBoolean(KEY_PREDICTIVE_BACK, enabled).apply()
    }

    fun setWebDavConfig(url: String, username: String, password: String) {
        val normalized = url.trim().trimEnd('/')
        val previousUrl = _settings.value.webdavUrl
        _settings.value = _settings.value.copy(
            webdavUrl = normalized,
            webdavUsername = username.trim(),
            webdavPassword = password,
        )
        prefs.edit()
            .putString(KEY_WEBDAV_URL, normalized)
            .putString(KEY_WEBDAV_USERNAME, username.trim())
            .putString(KEY_WEBDAV_PASSWORD, password)
            .apply()
        if (normalized.isBlank()) {
            WebDavApi.clearSongs()
        } else if (normalized != previousUrl) {
            initScope.launch { WebDavApi.refresh() }
        }
    }

    fun setWebDavCacheWhileListening(enabled: Boolean) {
        _settings.value = _settings.value.copy(webdavCacheWhileListening = enabled)
        prefs.edit().putBoolean(KEY_WEBDAV_CACHE_WHILE_LISTENING, enabled).apply()
    }

    fun setWebDavFullScan(enabled: Boolean) {
        _settings.value = _settings.value.copy(webdavFullScan = enabled)
        prefs.edit().putBoolean(KEY_WEBDAV_FULL_SCAN, enabled).apply()
    }

    fun setShowCloudTab(enabled: Boolean) {
        _settings.value = _settings.value.copy(showCloudTab = enabled)
        prefs.edit().putBoolean(KEY_SHOW_CLOUD_TAB, enabled).apply()
    }

    fun setSkipShortAudio(enabled: Boolean) {
        _settings.value = _settings.value.copy(skipShortAudio = enabled)
        prefs.edit().putBoolean(KEY_SCAN_SKIP_SHORT_AUDIO, enabled).apply()
    }

    fun setShortAudioMinSeconds(seconds: Int) {
        val normalized = if (seconds in SHORT_AUDIO_OPTIONS) seconds else 30
        _settings.value = _settings.value.copy(shortAudioMinSeconds = normalized)
        prefs.edit().putInt(KEY_SHORT_AUDIO_MIN_SECONDS, normalized).apply()
    }

    fun setScanFolders(folders: List<String>) {
        val normalized = folders.filter { it.isNotBlank() }.distinct()
        _settings.value = _settings.value.copy(scanFolders = normalized)
        prefs.edit().putString(KEY_SCAN_FOLDERS, normalized.joinToString("\n")).apply()
    }

    fun setProfileLayout(layout: List<ProfileSectionItem>) {
        val normalized = normalizeProfileLayout(layout)
        if (_settings.value.profileLayout == normalized) return
        _settings.value = _settings.value.copy(profileLayout = normalized)
        val encoded = normalized.joinToString(",") { "${it.section.name}:${if (it.visible) 1 else 0}" }
        prefs.edit().putString(KEY_PROFILE_LAYOUT, encoded).apply()
    }

    private fun readAllowPlayWithOthers(): Boolean = when {
        prefs.contains(KEY_ALLOW_PLAY_WITH_OTHERS) ->
            prefs.getBoolean(KEY_ALLOW_PLAY_WITH_OTHERS, false)
        prefs.contains(KEY_AUDIO_FOCUS) -> !prefs.getBoolean(KEY_AUDIO_FOCUS, false)
        else -> false
    }

    private fun readAdvancedMaterial(): Boolean {
        val legacy = prefs.getString(KEY_ADVANCED_MATERIAL_MODE, null)
        if (legacy != null) {
            val enabled = legacy != "OFF"
            prefs.edit()
                .putBoolean(KEY_ADVANCED_MATERIAL, enabled)
                .remove(KEY_ADVANCED_MATERIAL_MODE)
                .apply()
            return enabled
        }
        return prefs.getBoolean(KEY_ADVANCED_MATERIAL, true)
    }

    fun addHistory(song: Song) {
        val current = _history.value
        if (current.any { it.id == song.id }) return
        val list = current.toMutableList()
        list.add(song)
        val limit = AppCache.maxHistoryCount(appContext)
        while (list.size > limit) list.removeAt(0)
        setHistory(list)
        prefs.edit().putString(KEY_HISTORY, encodeSongs(list)).apply()
    }

    fun trimHistory() {
        if (!::appContext.isInitialized) return
        val limit = AppCache.maxHistoryCount(appContext)
        val current = _history.value
        if (current.size <= limit) return
        val trimmed = current.takeLast(limit)
        setHistory(trimmed)
        prefs.edit().putString(KEY_HISTORY, encodeSongs(trimmed)).apply()
    }

    fun removeHistory(songId: String) {
        val list = _history.value.filterNot { it.id == songId }
        setHistory(list)
        prefs.edit().putString(KEY_HISTORY, encodeSongs(list)).apply()
    }

    fun patchSongMetadata(song: Song) {
        val patch: (Song) -> Song = { old ->
            if (old.id != song.id) {
                old
            } else {
                old.copy(
                    name = song.name.ifBlank { old.name },
                    artists = song.artists.ifEmpty { old.artists },
                    album = song.album.ifBlank { old.album },
                    cover = song.cover.ifBlank { old.cover },
                )
            }
        }

        val history = _history.value
        val patchedHistory = history.map(patch)
        if (patchedHistory != history) {
            setHistory(patchedHistory)
            prefs.edit().putString(KEY_HISTORY, encodeSongs(patchedHistory)).apply()
        }

        val favorites = _favorites.value
        val patchedFavorites = favorites.map(patch)
        if (patchedFavorites != favorites) {
            setFavorites(patchedFavorites)
            prefs.edit().putString(KEY_FAVORITES, encodeSongs(patchedFavorites)).apply()
        }

        var playlistsChanged = false
        val patchedPlaylists = _playlists.value.map { playlist ->
            val songs = playlist.songs.map(patch)
            if (songs == playlist.songs) {
                playlist
            } else {
                playlistsChanged = true
                playlist.copy(songs = songs)
            }
        }
        if (playlistsChanged) {
            setPlaylists(patchedPlaylists)
            persistPlaylists(patchedPlaylists)
        }
    }

    fun clearHistory() {        setHistory(emptyList())
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    fun replaceAll(
        playlists: List<Playlist>,
        favorites: List<Song>,
        history: List<Song>,
    ) {
        val trimmed = history.takeLast(AppCache.maxHistoryCount(appContext))
        setPlaylists(playlists)
        setFavorites(favorites)
        setHistory(trimmed)
        prefs.edit()
            .putString(KEY_PLAYLISTS, encodePlaylists(playlists))
            .putString(KEY_FAVORITES, encodeSongs(favorites))
            .putString(KEY_HISTORY, encodeSongs(trimmed))
            .apply()
    }

    fun removeByLocalUri(uris: Set<String>) {
        if (uris.isEmpty()) return
        val matched: (Song) -> Boolean = { it.isLocal && it.localUri in uris }

        val newHistory = _history.value.filterNot(matched)
        if (newHistory.size != _history.value.size) {
            setHistory(newHistory)
            prefs.edit().putString(KEY_HISTORY, encodeSongs(newHistory)).apply()
        }

        val newFavorites = _favorites.value.filterNot(matched)
        if (newFavorites.size != _favorites.value.size) {
            setFavorites(newFavorites)
            prefs.edit().putString(KEY_FAVORITES, encodeSongs(newFavorites)).apply()
        }

        var playlistsChanged = false
        val newPlaylists = _playlists.value.map { p ->
            val songs = p.songs.filterNot(matched)
            if (songs.size != p.songs.size) {
                playlistsChanged = true
                p.copy(songs = songs)
            } else p
        }
        if (playlistsChanged) {
            setPlaylists(newPlaylists)
            persistPlaylists(newPlaylists)
        }
    }

    data class SavedSession(
        val songs: List<Song>,
        val index: Int,
        val positionMs: Long,
        val mode: PlayMode,
    )

    fun saveSession(
        songs: List<Song>,
        index: Int,
        positionMs: Long,
        mode: PlayMode,
        blocking: Boolean = false,
    ) {
        SessionPersistence.save(
            prefs, KEY_SESSION_QUEUE, KEY_SESSION_INDEX, KEY_SESSION_POSITION, KEY_SESSION_MODE,
            songs, index, positionMs, mode, blocking,
        )
    }

    fun loadSession(): SavedSession? = SessionPersistence.load(
        prefs, KEY_SESSION_QUEUE, KEY_SESSION_INDEX, KEY_SESSION_POSITION, KEY_SESSION_MODE,
    )?.let { SavedSession(it.songs, it.index, it.positionMs, it.mode) }

    fun clearSession() {
        SessionPersistence.clear(prefs, KEY_SESSION_QUEUE, KEY_SESSION_INDEX, KEY_SESSION_POSITION, KEY_SESSION_MODE)
    }

    fun saveRadioSession(stationKey: String) {
        prefs.edit().putString(KEY_RADIO_SESSION, stationKey).apply()
    }

    fun loadRadioSession(): String? = prefs.getString(KEY_RADIO_SESSION, null)

    fun clearRadioSession() {
        prefs.edit().remove(KEY_RADIO_SESSION).apply()
    }

    fun isFavorite(songId: String): Boolean = _favorites.value.any { it.id == songId }

    fun isFollowedArtist(name: String, pluginId: String): Boolean =
        _followedArtists.value.any { it.name == name && it.pluginId == pluginId }

    fun toggleFollowedArtist(artist: FollowedArtist): Boolean {
        val current = _followedArtists.value
        val exists = current.any { it.name == artist.name && it.pluginId == artist.pluginId }
        val list = if (exists) {
            current.filterNot { it.name == artist.name && it.pluginId == artist.pluginId }
        } else {
            current + artist
        }
        setFollowedArtists(list)
        prefs.edit().putString(KEY_FOLLOWED_ARTISTS, encodeFollowedArtists(list)).apply()
        return !exists
    }

    fun toggleFavoriteAlbum(album: FavoriteAlbum): Boolean {
        val current = _favoriteAlbums.value
        val existing = current.firstOrNull {
            it.matchesAlbum(album.id, album.mid, album.name, album.artist, album.pluginId)
        }
        val list = if (existing != null) current - existing else current + album
        setFavoriteAlbums(list)
        prefs.edit().putString(KEY_FAVORITE_ALBUMS, encodeFavoriteAlbums(list)).apply()
        return existing == null
    }

    fun toggleFavorite(song: Song): Boolean {
        val current = _favorites.value
        val added = current.none { it.id == song.id }
        val list = if (added) current + song else current.filterNot { it.id == song.id }
        setFavorites(list)
        prefs.edit().putString(KEY_FAVORITES, encodeSongs(list)).apply()
        return added
    }

    fun removeFavorite(songId: String) {
        val list = _favorites.value.filterNot { it.id == songId }
        if (list.size == _favorites.value.size) return
        setFavorites(list)
        prefs.edit().putString(KEY_FAVORITES, encodeSongs(list)).apply()
    }

    fun applyFavoriteOrder(ordered: List<Song>) {
        if (ordered.isEmpty()) return
        val current = _favorites.value
        val visibleIds = ordered.mapTo(HashSet(ordered.size)) { it.id }
        var cursor = 0
        val merged = current.map { song ->
            if (song.id in visibleIds) ordered[cursor++] else song
        }
        if (merged.size == current.size && merged.indices.all { merged[it].id == current[it].id }) return
        setFavorites(merged)
        prefs.edit().putString(KEY_FAVORITES, encodeSongs(merged)).apply()
    }

    fun createPlaylist(name: String): Playlist {
        val title = name.trim().ifBlank { "新建歌单" }
        val playlist = Playlist(id = UUID.randomUUID().toString(), name = title)
        val list = _playlists.value + playlist
        setPlaylists(list)
        persistPlaylists(list)
        return playlist
    }

    fun setPlaylistCover(id: String, cover: String) {
        val list = _playlists.value.map {
            if (it.id == id) it.copy(cover = cover) else it
        }
        setPlaylists(list)
        persistPlaylists(list)
    }

    fun renamePlaylist(id: String, name: String) {
        val list = _playlists.value.map {
            if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }) else it
        }
        setPlaylists(list)
        persistPlaylists(list)
    }

    fun deletePlaylist(id: String) {
        val list = _playlists.value.filterNot { it.id == id }
        setPlaylists(list)
        persistPlaylists(list)
    }

    fun deletePlaylists(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val removed = ids.toSet()
        val current = _playlists.value
        val list = current.filterNot { it.id in removed }
        if (list.size == current.size) return
        setPlaylists(list)
        persistPlaylists(list)
    }

    fun addSongToPlaylist(playlistId: String, song: Song): Boolean {
        var added = false
        val list = _playlists.value.map { p ->
            if (p.id == playlistId && p.songs.none { it.id == song.id }) {
                added = true
                p.copy(songs = p.songs + song)
            } else p
        }
        if (added) {
            setPlaylists(list)
            persistPlaylists(list)
        }
        return added
    }

    fun addSongsToPlaylist(playlistId: String, songs: List<Song>): Int {
        if (songs.isEmpty()) return 0
        var added = 0
        val list = _playlists.value.map { p ->
            if (p.id != playlistId) return@map p
            val existing = p.songs.mapTo(HashSet()) { it.id }
            val fresh = songs.filter { existing.add(it.id) }
            if (fresh.isEmpty()) p else {
                added = fresh.size
                p.copy(songs = p.songs + fresh)
            }
        }
        if (added > 0) {
            setPlaylists(list)
            persistPlaylists(list)
        }
        return added
    }

    fun removeSongFromPlaylist(playlistId: String, songId: String) {
        val list = _playlists.value.map { p ->
            if (p.id == playlistId) p.copy(songs = p.songs.filterNot { it.id == songId }) else p
        }
        setPlaylists(list)
        persistPlaylists(list)
    }

    fun applyPlaylistCardsOrder(ordered: List<Playlist>) {
        if (ordered.isEmpty()) return
        val visibleIds = ordered.mapTo(HashSet(ordered.size)) { it.id }
        var cursor = 0
        val merged = _playlists.value.map { playlist ->
            if (playlist.id in visibleIds) ordered[cursor++] else playlist
        }
        val current = _playlists.value
        if (merged.size == current.size && merged.indices.all { merged[it].id == current[it].id }) return
        setPlaylists(merged)
        persistPlaylists(merged)
    }

    fun applyPlaylistOrder(playlistId: String, ordered: List<Song>) {
        if (ordered.isEmpty()) return
        val visibleIds = ordered.mapTo(HashSet(ordered.size)) { it.id }
        var changed = false
        val list = _playlists.value.map { p ->
            if (p.id != playlistId) return@map p
            var cursor = 0
            val merged = p.songs.map { song ->
                if (song.id in visibleIds) ordered[cursor++] else song
            }
            if (merged.size == p.songs.size && merged.indices.all { merged[it].id == p.songs[it].id }) {
                p
            } else {
                changed = true
                p.copy(songs = merged)
            }
        }
        if (!changed) return
        setPlaylists(list)
        persistPlaylists(list)
    }

    fun playlist(id: String): Playlist? = _playlists.value.firstOrNull { it.id == id }

    private fun persistPlaylists(list: List<Playlist>) {
        prefs.edit().putString(KEY_PLAYLISTS, encodePlaylists(list)).apply()
    }

}

private fun normalizeProfileLayout(layout: List<ProfileSectionItem>): List<ProfileSectionItem> {
    val seen = mutableSetOf<ProfileSection>()
    val ordered = layout.filter { seen.add(it.section) }
    val missing = ProfileSection.entries.filter { it !in seen }.map { ProfileSectionItem(it, true) }
    return ordered + missing
}

private fun decodeProfileLayout(raw: String?): List<ProfileSectionItem> {
    if (raw.isNullOrBlank()) return DEFAULT_PROFILE_LAYOUT
    val parsed = raw.split(',').mapNotNull { token ->
        val sep = token.lastIndexOf(':')
        if (sep <= 0) return@mapNotNull null
        val section = ProfileSection.entries.firstOrNull { it.name == token.substring(0, sep) }
            ?: return@mapNotNull null
        ProfileSectionItem(section, token.substring(sep + 1) == "1")
    }
    return normalizeProfileLayout(parsed)
}
