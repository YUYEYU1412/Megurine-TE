package moe.megurine.music.music.tag

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 在线模式 / 底部第二页设置项存储。
 *
 * 独立 SharedPreferences 文件（tag_settings_prefs）+ StateFlow，
 * 模式与 MusicLibrary 一致。UI 侧一律读 [state]，写走 setter。
 */
enum class BottomSecondTab(val key: String, val label: String) {
    /** 在线榜单页（现有底部第 2 页）。 */
    RANKING("ranking", "榜单"),

    /** 本地专辑页（离线模式下强制替代页）。 */
    ALBUM("album", "专辑"),
    ;

    companion object {
        fun of(key: String?): BottomSecondTab =
            entries.firstOrNull { it.key == key } ?: RANKING
    }
}

data class TagSettingsState(
    /** 在线播放总开关。默认 false（离线优先）。 */
    val onlinePlaybackEnabled: Boolean = false,

    /** 底部第 2 页选择（榜单/专辑）；仅 onlinePlaybackEnabled = true 时生效。 */
    val bottomSecondTab: BottomSecondTab = BottomSecondTab.RANKING,
)

object TagSettings {
    private const val PREFS = "tag_settings_prefs"

    private const val KEY_ONLINE_PLAYBACK = "online_playback_enabled"
    private const val KEY_BOTTOM_SECOND_TAB = "bottom_second_tab"

    private val _state = MutableStateFlow(TagSettingsState())

    /** 唯一可观察入口；UI 组合处 collectAsState 读取。 */
    val state: StateFlow<TagSettingsState> = _state.asStateFlow()

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        val created = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = created
        _state.value = TagSettingsState(
            onlinePlaybackEnabled = created.getBoolean(KEY_ONLINE_PLAYBACK, false),
            bottomSecondTab = BottomSecondTab.of(created.getString(KEY_BOTTOM_SECOND_TAB, null)),
        )
    }

    fun setOnlinePlaybackEnabled(enabled: Boolean) = update { it.copy(onlinePlaybackEnabled = enabled) }

    fun setBottomSecondTab(tab: BottomSecondTab) = update { it.copy(bottomSecondTab = tab) }

    /**
     * UI 联动用的有效底部第 2 页：
     *  - onlinePlaybackEnabled = false → 恒为 ALBUM（本地专辑页）；
     *  - true → bottomSecondTab。
     * MainActivity / HyperBottomBar 第二页渲染以此为准，不要自己组合判断。
     */
    fun effectiveSecondTab(): BottomSecondTab {
        val s = _state.value
        return if (s.onlinePlaybackEnabled) s.bottomSecondTab else BottomSecondTab.ALBUM
    }

    private fun update(transform: (TagSettingsState) -> TagSettingsState) {
        val next = transform(_state.value)
        _state.value = next
        val editor = prefs?.edit() ?: return
        editor.putBoolean(KEY_ONLINE_PLAYBACK, next.onlinePlaybackEnabled)
        editor.putString(KEY_BOTTOM_SECOND_TAB, next.bottomSecondTab.key)
        editor.apply()
    }
}
