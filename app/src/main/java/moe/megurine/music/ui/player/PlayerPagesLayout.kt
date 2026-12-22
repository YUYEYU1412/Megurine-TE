package moe.megurine.music.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.lyrics.LyricLine

@Composable
internal fun PlayerPagesLayout(
    mode: PlayerScreenMode,
    state: PlayerState,
    track: PlayerTrack,
    reveal: PlayerReveal,
    settings: MusicSettings,
    coverScale: Float,
    lyrics: List<LyricLine>,
    lyricIndex: Int,
    lyricsLoading: Boolean,
    showLyrics: Boolean,
    onShowLyricsChange: (Boolean) -> Unit,
    radioMode: Boolean,
    fetchingOnline: Boolean,
    chromeVisible: Boolean,
    coverFlipDirection: Int,
    insets: PlayerInsets,
    scale: Float,
    palette: AlbumPalette?,
    coverBitmap: ImageBitmap?,
    actions: PlayerUiActions,
) {
    val model = PlayerLayoutModel(
        state = state,
        track = track,
        reveal = reveal,
        settings = settings,
        circular = mode.circular,
        pageCorner = mode.pageCorner,
        coverScale = coverScale,
        lyrics = lyrics,
        lyricIndex = lyricIndex,
        lyricsLoading = lyricsLoading,
        showLyrics = showLyrics,
        onShowLyricsChange = onShowLyricsChange,
        radioMode = radioMode,
        fetchingOnline = fetchingOnline,
        chromeVisible = chromeVisible,
        coverFlipEnabled = mode.coverFlipEnabled,
        coverFlipDirection = coverFlipDirection,
    )
    val env = PlayerLayoutEnv(
        insets = insets,
        compact = mode.compact,
        scale = scale,
        palette = palette,
        coverBitmap = coverBitmap,
    )

    when (mode.kind) {
        PlayerScreenKind.Tablet -> TabletPlayerScreen(model, actions, env)
        PlayerScreenKind.Landscape -> LandscapePlayerScreen(model, actions, env)
        PlayerScreenKind.Window -> WindowPlayerScreen(model, actions, env)
        PlayerScreenKind.Normal -> NormalPlayerScreen(
            model = model,
            actions = actions,
            env = env,
            immersive = mode.immersive,
        )
    }
}

@Composable
private fun NormalPlayerScreen(
    model: PlayerLayoutModel,
    actions: PlayerUiActions,
    env: PlayerLayoutEnv,
    immersive: Boolean,
) {
    if (immersive) ImmersivePlayerLayout(model, actions, env)
    else PortraitPlayerLayout(model, actions, env)
}

@Composable
private fun LandscapePlayerScreen(
    model: PlayerLayoutModel,
    actions: PlayerUiActions,
    env: PlayerLayoutEnv,
) = LandscapePlayerLayout(model, actions, env)

@Composable
private fun TabletPlayerScreen(
    model: PlayerLayoutModel,
    actions: PlayerUiActions,
    env: PlayerLayoutEnv,
) = TabletPlayerLayout(model, actions, env)

@Composable
private fun WindowPlayerScreen(
    model: PlayerLayoutModel,
    actions: PlayerUiActions,
    env: PlayerLayoutEnv,
) = PortraitPlayerLayout(model, actions, env)
