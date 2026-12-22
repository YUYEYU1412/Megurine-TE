package moe.megurine.music.ui.components
import moe.megurine.music.ui.actions.LocalAppActions
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.R
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.MetadataEditBridge
import moe.megurine.music.music.playback.MiPlayAudioManager
import moe.megurine.music.music.plugin.MusicFreePlatforms
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.store.CoverLoader
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.LocalIsWideScreen
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.glassSurfaceMaterial
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import moe.megurine.music.ui.screens.LibraryEmptyState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.NewWindow
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.OverseasMusic
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.ReplyAll
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.SoundWave
import top.yukonga.miuix.kmp.icon.symbol.StereoSpeaker
import top.yukonga.miuix.kmp.icon.symbol.Stopwatch
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical


@Composable
fun SourceSwitchSheet(
    visible: Boolean,
    song: Song?,
    onDismiss: () -> Unit,
) {
    val appActions = LocalAppActions.current
    var lastSong by remember { mutableStateOf<Song?>(null) }
    if (song != null) lastSong = song
    val target = lastSong
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val plugins = MusicFreePluginStore.enabledPlugins()
    val currentPluginId = target?.let { appActions.stream.streamPluginId(it) }
    val state = remember(plugins) {
        PickerSheetState(
            if (plugins.isEmpty()) {
                PickerSheetPhase.Empty(MiuixIcons.Symbol.SoundWave.toImageVector(), "没有可用音源")
            } else {
                PickerSheetPhase.Content
            },
        )
    }

    PickerSheet(
        visible = visible && target != null,
        title = "选择音源",
        onDismiss = onDismiss,
        state = state,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        plugins.forEach { plugin ->
            val selected = plugin.id == currentPluginId
            AppEntry(
                icon = MiuixIcons.Symbol.SoundWave.toImageVector(),
                text = plugin.displayName,
                iconSize = AppIconSize,
                selected = selected,
                trailing = if (selected) {
                    {
                        Image(
                            painter = rememberVectorPainter(
                                MiuixIcons.Symbol.Ok.toImageVector(SymbolWeights.Max),
                            ),
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = GlassPopupDefaults.ItemIconGap)
                                .size(GlassPopupDefaults.ItemTickSize),
                            colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.primary),
                        )
                    }
                } else {
                    null
                },
            ) {
                onDismiss()
                val current = lastSong ?: return@AppEntry
                scope.launch {
                    val matched = withContext(Dispatchers.IO) {
                        runCatching { appActions.stream.matchInPlugin(plugin.id, current) }.getOrNull()
                    }
                    if (matched != null) {
                        appActions.stream.setPreferredSource(current, plugin.id, matched)
                        appActions.playback.applySourceSwitch(
                            current.id,
                            appActions.stream.adoptSourceMetadata(current, matched),
                            plugin.id,
                        )
                    } else {
                        Toast.makeText(context, "未找到同名歌曲", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppEntry(
    icon: ImageVector,
    text: String,
    iconSize: Dp = AppIconSize,
    enabled: Boolean = true,
    selected: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    AppEntry(rememberVectorPainter(icon), text, iconSize, enabled, selected, trailing, onClick)
}

@Composable
internal fun AppEntry(
    icon: Painter,
    text: String,
    iconSize: Dp = AppIconSize,
    enabled: Boolean = true,
    selected: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val tint = when {
        !enabled -> MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.4f)
        selected -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.onSurface
    }
    AppEntryContent(text, onClick, enabled, selected, trailing) {
        Image(
            painter = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            colorFilter = ColorFilter.tint(tint),
        )
    }
}

internal val AppIconSize = 24.dp

@Composable
internal fun AppEntryContent(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    selected: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    icon: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(AppIconSize), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(16.dp))
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            color = when {
                !enabled -> MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.4f)
                selected -> MiuixTheme.colorScheme.primary
                else -> MiuixTheme.colorScheme.onSurface
            },
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

