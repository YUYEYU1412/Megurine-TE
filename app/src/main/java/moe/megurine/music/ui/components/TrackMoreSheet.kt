package moe.megurine.music.ui.components
import moe.megurine.music.ui.actions.LocalAppActions
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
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
import androidx.compose.ui.geometry.Rect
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
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import moe.megurine.music.R
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.Song
import moe.megurine.music.music.tag.TagSettings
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
import top.yukonga.miuix.kmp.icon.symbol.WorldClock
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.NewWindow
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.OverseasMusic
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Reply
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
import moe.megurine.music.ui.theme.AppColors

private val TrackHeaderCardLift = 6.dp

private fun launchLyricoEditor(context: Context, song: Song) {
    when (MetadataEditBridge.edit(context, song)) {
        MetadataEditBridge.Result.NotInstalled ->
            Toast.makeText(context, "还没有安装Lyrico", Toast.LENGTH_SHORT).show()
        MetadataEditBridge.Result.Failed ->
            Toast.makeText(context, "无法在Lyrico中编辑该歌曲", Toast.LENGTH_SHORT).show()
        MetadataEditBridge.Result.Launched -> Unit
    }
}


@Composable
fun TrackMoreSheet(
    song: Song?,
    onDismiss: () -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToFavorite: (Song) -> Unit,
    onOpenAlbum: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit,
    onDownload: (Song) -> Unit,
    onShare: (Song) -> Unit,
    onHide: ((Song) -> Unit)? = null,
    onDelete: ((Song) -> Unit)? = null,
    deleteLabel: String = "删除歌曲",
    deleteIcon: ImageVector = MiuixIcons.Symbol.Delete.toImageVector(),
    showFavoriteOption: Boolean = true,
    showSleepTimerEntry: Boolean = false,
    /** 仅在播放页菜单里显示样式切换；列表里的三点菜单不重复出现。 */
    showPlayerStyleOption: Boolean = false,
    onOpenPlayerStyle: () -> Unit = {},
    onShowSongDetails: (Song) -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onUploadToCloud: (Song) -> Unit = {},
    onOpenComments: (Song) -> Unit = {},
    onOpenSourceSwitch: (Song) -> Unit = {},
    onOpenWith: (Song) -> Unit = {},
    backdrop: Backdrop? = null,
) {
    val appActions = LocalAppActions.current
    var lastSong by remember { mutableStateOf<Song?>(null) }
    if (song != null) lastSong = song
    val playbackSong = appActions.playback.state.collectAsStateWithLifecycle().value.song
    val shownSong = playbackSong?.takeIf { it.id == (song ?: lastSong)?.id } ?: song ?: lastSong
    val scheme = MiuixTheme.colorScheme
    val context = LocalContext.current
    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    val favorites by appActions.library.favorites.collectAsStateWithLifecycle()
    var queueAddBounds by remember { mutableStateOf(Rect.Zero) }
    val queueAddExpanded = remember { mutableStateOf(false) }
    val popupBackdrop = rememberPopupBackdrop()
    LaunchedEffect(song) {
        if (song == null) queueAddExpanded.value = false
    }

    fun copyToClipboard(label: String, text: String) {
        if (text.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "已复制$label", Toast.LENGTH_SHORT).show()
    }

    val layoutDirection = LocalLayoutDirection.current

    AppSheet(
        visible = song != null,
        onDismiss = onDismiss,
        backdrop = backdrop,
        innerScroll = true,

        progressiveBlur = true,
        startAction = {
            val headerSong = shownSong
            if (headerSong != null) {
                TrackSummaryHeader(
                    target = headerSong,
                    showSourceTags = settings.showSourceTags,
                )
            }
        },
    ) { innerPadding ->
        val target = shownSong ?: return@AppSheet
        val isFavorite = favorites.any { it.id == target.id }
        Box(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
        val scrollState = rememberScrollState()
        val sheetBottomInset = LocalSheetContentBottomInset.current
        val contentPadding = PaddingValues(
            start = innerPadding.calculateStartPadding(layoutDirection),
            top = (innerPadding.calculateTopPadding() - TrackHeaderCardLift).coerceAtLeast(0.dp),
            end = innerPadding.calculateEndPadding(layoutDirection),
            bottom = innerPadding.calculateBottomPadding(),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .overScrollVertical(isEnabled = { scrollState.maxValue > 0 })
                .verticalScroll(scrollState, overscrollEffect = null)

                .padding(contentPadding)
                .padding(bottom = sheetBottomInset),
        ) {
            val showInfoTiles = !target.isLocal && !target.isCloud &&
                !target.isNonPrimarySource && target.platformKey != MusicFreePlatforms.QISHUI
            if (showInfoTiles) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TrackInfoTile(
                        icon = MiuixIcons.Symbol.ContactsCircle.toImageVector(),
                        label = "艺术家",
                        value = target.artistText,
                        modifier = Modifier.weight(1f),
                        onLongClick = { copyToClipboard("歌手名称", target.artistText) },
                    ) { onDismiss(); onOpenArtist(target) }
                    TrackInfoTile(
                        icon = MiuixIcons.Symbol.Album2.toImageVector(),
                        label = "专辑",
                        value = target.albumText,
                        modifier = Modifier.weight(1f),

                        enabled = target.album.isNotBlank(),
                        onLongClick = { copyToClipboard("专辑名称", target.albumText) },
                    ) { onDismiss(); onOpenAlbum(target) }
                }
                Spacer(Modifier.height(12.dp))
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val tileHeight = if (LocalIsWideScreen.current) {
                TrackActionTileHeight
            } else {
                ((maxWidth - TrackActionTileGap * 3) / 4) * (10f / 16f)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TrackActionTileGap),
            ) {
                TrackActionTile(
                    icon = MiuixIcons.Symbol.StereoSpeaker.toImageVector(),
                    height = tileHeight,
                    modifier = Modifier.weight(1f),
                ) {
                    onDismiss()

                    MiPlayAudioManager.create(context).openRoutePicker()
                }
                if (showSleepTimerEntry) {
                    TrackActionTile(
                        icon = MiuixIcons.Symbol.Stopwatch.toImageVector(SymbolWeights.Normal),
                        height = tileHeight,
                        modifier = Modifier.weight(1f),
                    ) {
                        onDismiss()
                        onOpenSleepTimer()
                    }
                } else if (showFavoriteOption) {
                    TrackActionTileShell(
                        modifier = Modifier.weight(1f),
                        height = tileHeight,
                        onClick = { onAddToFavorite(target) },
                    ) {
                        AnimatedContent(
                            targetState = isFavorite,
                            transitionSpec = { iconSwapTransition() },
                            label = "sheetFavoriteHeart",
                        ) { liked ->
                            Image(
                                imageVector = if (liked) {
                                    MiuixIcons.Symbol.FavoritesFill.toImageVector(SymbolWeights.Demibold)
                                } else {
                                    MiuixIcons.Symbol.Favorites.toImageVector(SymbolWeights.Demibold)
                                },
                                contentDescription = if (liked) "取消收藏" else "加入收藏",
                                modifier = Modifier.size(24.dp),
                                colorFilter = ColorFilter.tint(
                                    if (liked) FavoriteHeartRed else scheme.onSurface.copy(alpha = 0.92f),
                                ),
                            )
                        }
                    }
                }
                TrackActionTile(
                    icon = MiuixIcons.Symbol.AddCircle.toImageVector(SymbolWeights.Demibold),
                    height = tileHeight,
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { queueAddBounds = it.boundsInWindow() },
                ) { queueAddExpanded.value = !queueAddExpanded.value }
                TrackActionTile(
                    icon = MiuixIcons.Symbol.NewWindow.toImageVector(),
                    height = tileHeight,
                    modifier = Modifier.weight(1f),
                ) { onDismiss(); onAddToPlaylist(target) }
            }
            }
            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                MenuEntry(MiuixIcons.Symbol.Add.toImageVector(), "下一首播放") { onDismiss(); onPlayNext(target) }

                if (showPlayerStyleOption) {
                    MenuEntry(
                        icon = MiuixIcons.Symbol.SoundWave.toImageVector(),
                        text = "播放界面样式",
                    ) {
                        onDismiss()
                        onOpenPlayerStyle()
                    }
                }

                if (target.isLocal) {
                    if (settings.showCloudTab) {
                        val cloudReady = settings.webdavUrl.isNotBlank()
                        MenuEntry(
                            icon = MiuixIcons.Symbol.UploadCloud.toImageVector(),
                            text = "上传到云端",
                            tint = if (cloudReady) {
                                scheme.onSurface
                            } else {
                                scheme.onSurfaceSecondary.copy(alpha = 0.4f)
                            },
                            enabled = cloudReady,
                        ) {
                            onDismiss()
                            onUploadToCloud(target)
                        }
                    }
                    MenuEntry(MiuixIcons.Symbol.Edit.toImageVector(), "在 Lyrico 中编辑元数据") {
                        onDismiss()
                        launchLyricoEditor(context, target)
                    }
                    MenuEntry(MiuixIcons.Symbol.Item.toImageVector(), "歌曲详细") {
                        onDismiss()
                        onShowSongDetails(target)
                    }
                    MenuEntry(MiuixIcons.Symbol.OverseasMusic.toImageVector(), "在其他播放器中打开") {
                        onDismiss()
                        onOpenWith(target)
                    }
                }

                if (target.isCloud) {
                } else if (!target.isLocal) {
                    MenuEntry(MiuixIcons.Symbol.Music1.toImageVector(), "切换音源") {
                        onDismiss()
                        onOpenSourceSwitch(target)
                    }
                    MenuEntry(MiuixIcons.Symbol.Reply.toImageVector(), "查看评论") {
                        onDismiss()
                        onOpenComments(target)
                    }
                    MenuEntry(MiuixIcons.Symbol.Download.toImageVector(), "下载到本地") { onDismiss(); onDownload(target) }
                    MenuEntry(MiuixIcons.Symbol.Share.toImageVector(), "分享") { onDismiss(); onShare(target) }
                }

                if (onHide != null && target.isLocal) {
                    MenuEntry(MiuixIcons.Symbol.Hide.toImageVector(), "隐藏歌曲") {
                        onDismiss()
                        onHide(target)
                    }
                }
                if (onDelete != null) {
                    MenuEntry(deleteIcon, deleteLabel, tint = scheme.error) {
                        onDismiss()
                        onDelete(target)
                    }
                }
            }
        }
        }
        }
    }
    shownSong?.let { target ->
        GlassDropdownMenuPopup(
            expanded = queueAddExpanded.value,
            anchorBounds = queueAddBounds,
            backdrop = popupBackdrop,
            onDismiss = { queueAddExpanded.value = false },
            items = listOf(
                GlassMenuEntry(
                    label = "下一首播放",
                    icon = MiuixIcons.Symbol.Add.toImageVector(SymbolWeights.Demibold),
                ) { onPlayNext(target) },
                GlassMenuEntry(
                    label = "插入队列末尾",
                    icon = MiuixIcons.Symbol.Playlist.toImageVector(SymbolWeights.Demibold),
                ) { onAddToQueue(target) },
            ),
        )
    }
}

@Composable
private fun TrackSummaryHeader(
    target: Song,
    showSourceTags: Boolean,
) {
    val appActions2 = LocalAppActions.current
    val scheme = MiuixTheme.colorScheme
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val onlineEnabled = TagSettings.state.collectAsStateWithLifecycle().value.onlinePlaybackEnabled
    Column(
        modifier = Modifier
            .fillMaxWidth()

            .offset(y = -TrackHeaderCardLift)
            .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha), RoundedCornerShape(20.dp))
            .pointerInput(target.name) {
                detectTapGestures(
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("歌曲名称", target.name))
                        Toast.makeText(context, "已复制歌曲名称", Toast.LENGTH_SHORT).show()
                    },
                )
            }
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NetCover(
                url = appActions2.stream.coverUrl(target, CoverSize.SMALL.request).ifBlank { null },
                modifier = Modifier.size(TrackCoverSize),
                corner = TrackCoverSize / 2,
                maxSize = CoverSize.SMALL.decode,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = target.name,
                    color = scheme.onSurface,
                    style = MiuixTheme.textStyles.headline2,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (showSourceTags && onlineEnabled && (target.isMusicFree || target.isAutoSource)) {
                        val platformKey = appActions2.stream.playingPlatformKey(target)
                        appActions2.stream.playingPlatformLabel(target).takeIf { it.isNotBlank() }?.let { label ->
                            SourceBadge(
                                text = label,
                                container = Color(MusicFreePlatforms.brandColorArgb(platformKey)),
                            )
                        }
                    } else if (target.isCloud) {
                        SourceBadge(text = "云端", container = SourceColorCloud)
                    } else if (target.isLocal) {
                        SourceBadge(text = "本地", container = SourceColorLocal)
                    } else if (showSourceTags && onlineEnabled) {
                        SourceBadge(text = "网易", container = SourceColorNetease)
                    }
                    if (target.isLocal) QualityBadge(target.qualityLabel)
                    Text(
                        text = target.subtitle,
                        modifier = Modifier.weight(1f),
                        color = scheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.footnote1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}


@Composable
private fun TrackInfoTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val contentAlpha = if (enabled) 1f else 0.4f
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha))
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                colorFilter = ColorFilter.tint(scheme.onSurfaceSecondary.copy(alpha = contentAlpha)),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = scheme.onSurfaceSecondary.copy(alpha = contentAlpha),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = value.ifBlank { "未知" },
            color = scheme.onSurface.copy(alpha = contentAlpha),
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MenuEntry(
    icon: ImageVector,
    text: String,
    tint: Color = MiuixTheme.colorScheme.onSurface,
    fontSize: TextUnit = 16.sp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(modifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(23.dp),
            colorFilter = ColorFilter.tint(tint.copy(alpha = 0.92f)),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = text,
            color = tint,
            fontSize = fontSize,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val TrackActionTileHeight = 48.dp
private val TrackActionTileGap = 12.dp

internal val FavoriteHeartRed = AppColors.FavoriteHeartRed

@Composable
private fun TrackActionTile(
    icon: ImageVector,
    height: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    TrackActionTileShell(modifier = modifier, height = height, onClick = onClick) {
        Image(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            colorFilter = ColorFilter.tint(scheme.onSurface.copy(alpha = 0.92f)),
        )
    }
}

@Composable
private fun TrackActionTileShell(
    modifier: Modifier = Modifier,
    height: Dp,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Box(
        modifier = modifier

            .height(height)
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

private fun formatSongFileSize(bytes: Long): String {
    if (bytes <= 0L) return "未知"
    var value = bytes.toDouble()
    var unit = "B"
    for (candidate in listOf("KB", "MB", "GB")) {
        if (value < 1024.0) break
        value /= 1024.0
        unit = candidate
    }
    return if (unit == "B") "$bytes B" else String.format(Locale.getDefault(), "%.1f %s", value, unit)
}

private fun formatSongDuration(ms: Long): String {
    if (ms <= 0L) return "未知"
    val total = ms / 1000L
    val hours = total / 3600L
    val minutes = (total % 3600L) / 60L
    val seconds = total % 60L
    return if (hours > 0) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}

private fun formatSongAddedAt(ms: Long): String {
    if (ms <= 0L) return "未知"
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
    }.getOrDefault("未知")
}

private fun localFileDetail(song: Song): Pair<String, String> {
    val decoded = Uri.decode(song.localUri)
    val fromUri = decoded.substringAfterLast('/').substringBefore('?')
    val fileName = fromUri.takeIf { it.isNotBlank() }
        ?: song.folderPath.substringAfterLast('/').ifBlank { "未知文件" }
    val ext = fileName.substringAfterLast('.').takeIf { it.isNotBlank() && it != fileName }
        ?.uppercase(Locale.getDefault())
        ?: song.qualityLabel.ifBlank { "未知" }
    return fileName to ext
}

/** 本地歌曲详情页：只展示曲库已经解析出来的信息，不发起任何网络请求。 */
@Composable
fun SongDetailsSheet(
    song: Song?,
    onDismiss: () -> Unit,
    backdrop: Backdrop? = null,
) {
    val scheme = MiuixTheme.colorScheme
    // 关闭时保留最后一次歌曲，让底部弹窗完整播放缩回动画
    var lastSong by remember { mutableStateOf<Song?>(null) }
    LaunchedEffect(song) { if (song != null) lastSong = song }
    val target = song ?: lastSong
    AppSheet(
        visible = song != null,
        onDismiss = onDismiss,
        title = "歌曲详细",
        backdrop = backdrop,
        progressiveBlur = true,
        bodyScroll = true,
    ) {
        val current = target ?: return@AppSheet
        val (fileName, extension) = localFileDetail(current)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha), RoundedCornerShape(20.dp))
                    .padding(vertical = 4.dp),
            ) {
                SongDetailRow("标题", current.name)
                SongDetailRow("艺术家", current.artistText)
                SongDetailRow("专辑", current.albumText)
                SongDetailRow("文件名", fileName)
                SongDetailRow("文件格式", extension)
                SongDetailRow("文件夹", current.folderPath.ifBlank { "未知" })
                SongDetailRow("本地 URI", current.localUri.ifBlank { "未知" }, maxLines = 3)
                SongDetailRow("文件大小", formatSongFileSize(current.fileSizeBytes))
                SongDetailRow("时长", formatSongDuration(current.durationMs))
                SongDetailRow(
                    "码率",
                    if (current.bitrateKbps > 0) "${current.bitrateKbps} kbps" else "未知",
                )
                SongDetailRow(
                    "采样率",
                    if (current.sampleRateHz > 0) "${current.sampleRateHz} Hz" else "未知",
                )
                SongDetailRow(
                    "位深",
                    if (current.bitDepth > 0) "${current.bitDepth} bit" else "未知",
                )
                SongDetailRow("音质", current.qualityLabel.ifBlank { "未知" })
                SongDetailRow("加入曲库", formatSongAddedAt(current.addedAtMs))
            }
        }
    }
}

@Composable
private fun SongDetailRow(
    label: String,
    value: String,
    maxLines: Int = 2,
) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            modifier = Modifier.width(76.dp),
            color = scheme.onSurfaceVariantSummary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Text(
            text = value.ifBlank { "未知" },
            modifier = Modifier.weight(1f),
            color = scheme.onSurface,
            fontSize = 14.sp,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

