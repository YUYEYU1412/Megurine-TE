package moe.megurine.music.music

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import moe.megurine.music.ui.utils.LibrarySortKey
import moe.megurine.music.ui.utils.LibrarySortSelection
import moe.megurine.music.ui.utils.LibrarySortState
import moe.megurine.music.ui.utils.LibrarySortTarget
import moe.megurine.music.ui.utils.ThemePrefsFile
import kotlin.math.roundToInt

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
    private const val KEY_COVER_FLIP = "cover_flip_animation"
    private const val KEY_PLAYER_BACKGROUND = "player_background"
    private const val KEY_FLOW_STYLE = "flow_style"
    private const val KEY_LYRIC_FONT_SIZE = "lyric_font_size"
    private const val KEY_LYRIC_FONT_WEIGHT = "lyric_font_weight"
    private const val KEY_DROP_EMPTY_LYRIC_LINES = "drop_empty_lyric_lines"
    private const val KEY_TITLE_CENTERED = "title_centered"
    private const val KEY_LYRIC_TRANSLATION = "lyric_translation"
    private const val KEY_PLAY_BAR_LYRICS = "play_bar_lyrics"
    private const val KEY_PLAY_BAR_LYRICS_TRANSLATION = "play_bar_lyrics_translation"
    private const val KEY_ADVANCED_MATERIAL = "advanced_material"
    private const val KEY_DYNAMIC_COLOR = "dynamic_color"
    private const val KEY_DYNAMIC_COLOR_SOURCE = "dynamic_color_source"
    private const val KEY_PREDICTIVE_BACK = "predictive_back"
    private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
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
    private const val KEY_XIAOMI_SUPER_ISLAND_ENABLED = "xiaomi_super_island_enabled"
    private const val KEY_XIAOMI_SUPER_ISLAND_MODE = "xiaomi_super_island_mode"
    private const val KEY_XIAOMI_SUPER_ISLAND_COVER = "xiaomi_super_island_cover"
    private const val KEY_XIAOMI_SUPER_ISLAND_THEME_COLOR = "xiaomi_super_island_theme_color"
    private const val KEY_AUTO_RESUME = "auto_resume"
    private const val KEY_AUDIO_FADE = "audio_fade"
    private const val KEY_NATIVE_PREVIOUS = "native_previous_switch"
    private const val KEY_SHOW_LYRIC_ROMAN = "show_lyric_roman"
    private const val KEY_LYRIC_ROMAN_MODE = "lyric_roman_mode"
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
    private const val KEY_SCAN_SKIP_SHORT_AUDIO = "scan_skip_short_audio"
    private const val KEY_SHORT_AUDIO_MIN_SECONDS = "short_audio_min_seconds"

    val SHORT_AUDIO_OPTIONS = listOf(15, 30, 45, 60, 90)
    private const val KEY_SCAN_FOLDERS = "scan_folders"
    private const val KEY_SESSION_QUEUE = "session_queue"
    private const val KEY_SESSION_INDEX = "session_index"
    private const val KEY_SESSION_POSITION = "session_position"
    private const val KEY_SESSION_MODE = "session_mode"
    private const val KEY_RADIO_SESSION = "radio_session_station"

    private const val MAX_HISTORY = 200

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
        WebDavApi.init(context)

        _settings.value = loadSettings()
        _defaultHomeTab.value = prefs.getInt(KEY_DEFAULT_HOME_TAB, 0).coerceIn(0, 2)
        _librarySort.value = loadLibrarySort()

        val generation = ++dataGeneration
        initScope.launch {
            val history = decodeSongs(prefs.getString(KEY_HISTORY, null))
            val playlists = decodePlaylists(prefs.getString(KEY_PLAYLISTS, null))
            val favorites = decodeSongs(prefs.getString(KEY_FAVORITES, null))
            val followedArtists = decodeFollowedArtists(prefs.getString(KEY_FOLLOWED_ARTISTS, null))
            val favoriteAlbums = decodeFavoriteAlbums(prefs.getString(KEY_FAVORITE_ALBUMS, null))
            if (generation != dataGeneration) return@launch
            _history.value = history
            _playlists.value = playlists
            _favorites.value = favorites
            _followedArtists.value = followedArtists
            _favoriteAlbums.value = favoriteAlbums
        }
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
        coverCircular = prefs.getBoolean(KEY_COVER_CIRCLE, false),
        coverRotate = prefs.getBoolean(KEY_COVER_ROTATE, false),
        lyricCentered = prefs.getBoolean(KEY_LYRIC_CENTERED, true),
        immersiveCover = prefs.getBoolean(KEY_IMMERSIVE_COVER, false),
        coverFlipAnimation = prefs.getBoolean(KEY_COVER_FLIP, false),
        playerBackground = prefs.getString(KEY_PLAYER_BACKGROUND, "blur") ?: "blur",
        flowStyle = prefs.getString(KEY_FLOW_STYLE, "system") ?: "system",
        lyricFontSize = prefs.getFloat(KEY_LYRIC_FONT_SIZE, 24f).coerceIn(14f, 36f),
        lyricFontWeight = prefs.getInt(KEY_LYRIC_FONT_WEIGHT, 500).coerceIn(300, 900),
        dropEmptyLyricLines = prefs.getBoolean(KEY_DROP_EMPTY_LYRIC_LINES, true),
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
        keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false),
        equalizerGains = List(MusicSettings.EQUALIZER_BAND_COUNT) { band ->
            prefs.getFloat(keyEqualizerBand(band), 0f)
                .coerceIn(-MusicSettings.EQUALIZER_GAIN_LIMIT, MusicSettings.EQUALIZER_GAIN_LIMIT)
        },
        equalizerPreset = prefs.getInt(KEY_EQUALIZER_PRESET, MusicSettings.EQUALIZER_PRESET_CUSTOM)
            .coerceIn(0, MusicSettings.EQUALIZER_PRESET_TABS.lastIndex),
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
        xiaomiSuperIslandEnabled = prefs.getBoolean(KEY_XIAOMI_SUPER_ISLAND_ENABLED, false),
        xiaomiSuperIslandMode = prefs.getInt(KEY_XIAOMI_SUPER_ISLAND_MODE, 0).coerceIn(0, 2),
        xiaomiSuperIslandCover = prefs.getBoolean(KEY_XIAOMI_SUPER_ISLAND_COVER, false),
        xiaomiSuperIslandThemeColor = prefs.getBoolean(KEY_XIAOMI_SUPER_ISLAND_THEME_COLOR, false),
        autoResume = prefs.getBoolean(KEY_AUTO_RESUME, false),
        audioFade = prefs.getBoolean(KEY_AUDIO_FADE, true),
        nativePreviousSwitch = prefs.getBoolean(KEY_NATIVE_PREVIOUS, false),
        showLyricRoman = prefs.getBoolean(KEY_SHOW_LYRIC_ROMAN, false),
        lyricRomanMode = prefs.getString(KEY_LYRIC_ROMAN_MODE, "replace") ?: "replace",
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
        skipShortAudio = prefs.getBoolean(KEY_SCAN_SKIP_SHORT_AUDIO, true),
        shortAudioMinSeconds = prefs.getInt(KEY_SHORT_AUDIO_MIN_SECONDS, 30)
            .takeIf { it in SHORT_AUDIO_OPTIONS } ?: 30,
        scanFolders = prefs.getString(KEY_SCAN_FOLDERS, null)
            ?.split('\n')
            ?.filter { it.isNotBlank() }
            ?: emptyList(),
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
        _defaultHomeTab.value = prefs.getInt(KEY_DEFAULT_HOME_TAB, 0).coerceIn(0, 2)
        _librarySort.value = loadLibrarySort()
        _followedArtists.value = decodeFollowedArtists(prefs.getString(KEY_FOLLOWED_ARTISTS, null))
        _favoriteAlbums.value = decodeFavoriteAlbums(prefs.getString(KEY_FAVORITE_ALBUMS, null))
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
        )
        prefs.edit()
            .putFloat(keyEqualizerBand(band), snapped)
            .putInt(KEY_EQUALIZER_PRESET, MusicSettings.EQUALIZER_PRESET_CUSTOM)
            .apply()
    }

    fun selectEqualizerPreset(index: Int) {
        val preset = MusicSettings.EQUALIZER_PRESET_TABS.getOrNull(index) ?: return
        val gains = MusicSettings.EQUALIZER_PRESETS[preset]
        val editor = prefs.edit()
        if (gains == null) {
            _settings.value = _settings.value.copy(
                equalizerPreset = MusicSettings.EQUALIZER_PRESET_CUSTOM,
            )
            editor.putInt(KEY_EQUALIZER_PRESET, MusicSettings.EQUALIZER_PRESET_CUSTOM)
        } else {
            _settings.value = _settings.value.copy(equalizerGains = gains, equalizerPreset = index)
            gains.forEachIndexed { band, gain -> editor.putFloat(keyEqualizerBand(band), gain) }
            editor.putInt(KEY_EQUALIZER_PRESET, index)
        }
        editor.apply()
    }

    fun resetEqualizer() {
        _settings.value = _settings.value.copy(
            equalizerGains = List(MusicSettings.EQUALIZER_BAND_COUNT) { 0f },
            equalizerPreset = MusicSettings.EQUALIZER_PRESET_CUSTOM,
        )
        val editor = prefs.edit()
        repeat(MusicSettings.EQUALIZER_BAND_COUNT) { band ->
            editor.remove(keyEqualizerBand(band))
        }
        editor.putInt(KEY_EQUALIZER_PRESET, MusicSettings.EQUALIZER_PRESET_CUSTOM)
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

    fun setCoverFlipAnimation(enabled: Boolean) {
        _settings.value = _settings.value.copy(coverFlipAnimation = enabled)
        prefs.edit().putBoolean(KEY_COVER_FLIP, enabled).apply()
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
        val v = weight.coerceIn(300, 900)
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

    fun setShowLyricRoman(enabled: Boolean) {
        _settings.value = _settings.value.copy(showLyricRoman = enabled)
        prefs.edit().putBoolean(KEY_SHOW_LYRIC_ROMAN, enabled).apply()
    }

    fun setLyricRomanMode(mode: String) {
        val normalized = if (mode == "parallel") "parallel" else "replace"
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
        StreamApi.invalidateBoards()
    }

    fun setPlaylistPreferences(values: List<String>) {
        val normalized = values.filter { it in MusicSettings.PLAYLIST_PREFERENCES }.distinct()
        _settings.value = _settings.value.copy(playlistPreferences = normalized)
        prefs.edit().putString(KEY_PLAYLIST_PREFERENCES, normalized.joinToString("\n")).apply()
        StreamApi.invalidateBoards()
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
        val normalized = tab.coerceIn(0, 2)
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

    fun setKeepScreenOn(enabled: Boolean) {
        _settings.value = _settings.value.copy(keepScreenOn = enabled)
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled).apply()
    }

    fun setWebDavConfig(url: String, username: String, password: String) {
        val normalized = url.trim().trimEnd('/')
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
    }

    fun setWebDavCacheWhileListening(enabled: Boolean) {
        _settings.value = _settings.value.copy(webdavCacheWhileListening = enabled)
        prefs.edit().putBoolean(KEY_WEBDAV_CACHE_WHILE_LISTENING, enabled).apply()
    }

    fun setWebDavFullScan(enabled: Boolean) {
        _settings.value = _settings.value.copy(webdavFullScan = enabled)
        prefs.edit().putBoolean(KEY_WEBDAV_FULL_SCAN, enabled).apply()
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
        while (list.size > MAX_HISTORY) list.removeAt(0)
        setHistory(list)
        prefs.edit().putString(KEY_HISTORY, encodeSongs(list)).apply()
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
        val trimmed = history.take(MAX_HISTORY)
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
        if (songs.isEmpty()) {
            clearSession()
            return
        }
        val editor = prefs.edit()
            .putString(KEY_SESSION_QUEUE, encodeSongs(songs))
            .putInt(KEY_SESSION_INDEX, index)
            .putLong(KEY_SESSION_POSITION, positionMs)
            .putString(KEY_SESSION_MODE, mode.name)
        if (blocking) editor.commit() else editor.apply()
    }

    fun loadSession(): SavedSession? {
        val songs = decodeSongs(prefs.getString(KEY_SESSION_QUEUE, null))
        if (songs.isEmpty()) return null
        val index = prefs.getInt(KEY_SESSION_INDEX, 0).coerceIn(0, songs.lastIndex)
        val mode = prefs.getString(KEY_SESSION_MODE, null)
            ?.let { runCatching { PlayMode.valueOf(it) }.getOrNull() } ?: PlayMode.ORDER
        return SavedSession(
            songs,
            index,
            prefs.getLong(KEY_SESSION_POSITION, 0L).coerceAtLeast(0L),
            mode,
        )
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_SESSION_QUEUE)
            .remove(KEY_SESSION_INDEX)
            .remove(KEY_SESSION_POSITION)
            .remove(KEY_SESSION_MODE)
            .apply()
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

    private fun encodeSongs(list: List<Song>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        return arr.toString()
    }

    private fun decodeSongs(raw: String?): List<Song> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { songFromJson(it) }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodePlaylists(list: List<Playlist>): String {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("createdAt", p.createdAt)
                    if (p.cover.isNotBlank()) put("cover", p.cover)
                    put("songs", JSONArray().also { a -> p.songs.forEach { a.put(it.toJson()) } })
                }
            )
        }
        return arr.toString()
    }

    private fun encodeFollowedArtists(list: List<FollowedArtist>): String {
        val arr = JSONArray()
        list.forEach { artist ->
            arr.put(
                JSONObject().apply {
                    put("name", artist.name)
                    if (artist.id.isNotBlank()) put("id", artist.id)
                    if (artist.pluginId.isNotBlank()) put("pluginId", artist.pluginId)
                    if (artist.avatar.isNotBlank()) put("avatar", artist.avatar)
                }
            )
        }
        return arr.toString()
    }

    private fun encodeFavoriteAlbums(list: List<FavoriteAlbum>): String {
        val arr = JSONArray()
        list.forEach { album ->
            arr.put(
                JSONObject().apply {
                    put("id", album.id)
                    if (album.mid.isNotBlank()) put("mid", album.mid)
                    put("name", album.name)
                    if (album.artist.isNotBlank()) put("artist", album.artist)
                    if (album.cover.isNotBlank()) put("cover", album.cover)
                    if (album.pluginId.isNotBlank()) put("pluginId", album.pluginId)
                    put("addedAt", album.addedAt)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeFavoriteAlbums(raw: String?): List<FavoriteAlbum> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = o.optString("name")
                if (name.isBlank()) return@mapNotNull null
                FavoriteAlbum(
                    id = o.optString("id"),
                    name = name,
                    artist = o.optString("artist"),
                    cover = o.optString("cover"),
                    mid = o.optString("mid"),
                    pluginId = o.optString("pluginId"),
                    addedAt = o.optLong("addedAt", System.currentTimeMillis()),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun decodeFollowedArtists(raw: String?): List<FollowedArtist> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = o.optString("name")
                if (name.isBlank()) return@mapNotNull null
                FollowedArtist(
                    name = name,
                    id = o.optString("id").orEmpty(),
                    pluginId = o.optString("pluginId").orEmpty(),
                    avatar = o.optString("avatar").orEmpty(),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun decodePlaylists(raw: String?): List<Playlist> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val songsArr = o.optJSONArray("songs")
                val songs = if (songsArr == null) emptyList() else
                    (0 until songsArr.length()).mapNotNull { j ->
                        songsArr.optJSONObject(j)?.let { songFromJson(it) }
                    }
                Playlist(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    songs = songs,
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    cover = o.optString("cover").orEmpty(),
                )
            }
        }.getOrDefault(emptyList())
    }
}

internal fun Song.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("artists", JSONArray().also { a -> artists.forEach { a.put(it) } })
    put("album", album)
    put("picId", picId)
    put("lyricId", lyricId)
    put("duration", durationMs)
    put("source", source)
    put("cover", cover)
    put("localUri", localUri)
    put("remotePath", remotePath)
    if (folderPath.isNotEmpty()) put("folderPath", folderPath)
    if (albumId.isNotEmpty()) put("albumId", albumId)
    if (albumMid.isNotEmpty()) put("albumMid", albumMid)
    if (songMid.isNotEmpty()) put("songMid", songMid)
    if (artistIds.isNotEmpty()) put("artistIds", JSONArray().also { a -> artistIds.forEach { a.put(it) } })
    if (popularity != 0) put("popularity", popularity)
    if (bitrateKbps != 0) put("bitrateKbps", bitrateKbps)
    if (sampleRateHz != 0) put("sampleRateHz", sampleRateHz)
    if (bitDepth != 0) put("bitDepth", bitDepth)
    if (qualityLabel.isNotEmpty()) put("qualityLabel", qualityLabel)
    if (fileSizeBytes > 0L) put("fileSizeBytes", fileSizeBytes)
    if (addedAtMs > 0L) put("addedAtMs", addedAtMs)
}

internal fun songFromJson(o: JSONObject): Song {
    val artistsArr = o.optJSONArray("artists")
    val rawArtists = if (artistsArr == null) emptyList() else
        (0 until artistsArr.length()).mapNotNull { artistsArr.optString(it).ifBlank { null } }

    val artists = rawArtists.flatMap { SongText.splitArtists(it) }.distinct()
    val artistIdsArr = o.optJSONArray("artistIds")
    val rawIds = if (artistIdsArr == null) emptyList() else
        (0 until artistIdsArr.length()).mapNotNull { artistIdsArr.optString(it).ifBlank { null } }

    val artistIds = if (artists.size == rawArtists.size) rawIds else emptyList()
    val source = o.optString("source", "netease").ifBlank { "netease" }
    val localUri = o.optString("localUri")
    val cover = o.optString("cover")
    return Song(
        id = o.optString("id"),
        name = o.optString("name"),
        artists = artists,
        album = o.optString("album"),
        picId = o.optString("picId"),
        lyricId = o.optString("lyricId"),
        durationMs = o.optLong("duration", 0L),
        source = source,
        cover = if (source == "local" && localUri.isNotBlank()) {
            LocalArtwork.uriFor(localUri)
        } else {
            cover
        },
        artistIds = artistIds,
        popularity = o.optInt("popularity", 0),
        albumId = o.optString("albumId"),
        albumMid = o.optString("albumMid"),
        songMid = o.optString("songMid"),
        localUri = localUri,
        remotePath = o.optString("remotePath"),
        folderPath = o.optString("folderPath"),
        bitrateKbps = o.optInt("bitrateKbps", 0),
        sampleRateHz = o.optInt("sampleRateHz", 0),
        bitDepth = o.optInt("bitDepth", 0),
        qualityLabel = o.optString("qualityLabel"),
        fileSizeBytes = o.optLong("fileSizeBytes", 0L),
        addedAtMs = o.optLong("addedAtMs", 0L),
    )
}
