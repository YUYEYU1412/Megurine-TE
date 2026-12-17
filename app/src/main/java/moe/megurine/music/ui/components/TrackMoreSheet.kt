package moe.megurine.music.ui.components
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.music.CoverLoader
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.MeloxBridge
import moe.megurine.music.music.MetadataEditBridge
import moe.megurine.music.music.MiPlayAudioManager
import moe.megurine.music.music.MusicFreePlatforms
import moe.megurine.music.music.LocalIsWideScreen
import moe.megurine.music.music.MusicFreePluginStore
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.PlaybackController
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.Song
import moe.megurine.music.music.StreamApi
import moe.megurine.music.ui.effects.miuix.glassSurfaceMaterial
import moe.megurine.music.ui.screens.LibraryEmptyState
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import top.yukonga.miuix.kmp.blur.Backdrop
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.NewWindow
import top.yukonga.miuix.kmp.icon.symbol.OverseasMusic
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.ReplyAll
import top.yukonga.miuix.kmp.icon.symbol.StereoSpeaker
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.Stopwatch
import top.yukonga.miuix.kmp.icon.symbol.TimeLapse
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.SoundWave
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import moe.megurine.music.R
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ArtistPickerRowHeight = 52.dp

private val TrackHeaderCardLift = 6.dp

internal const val SheetCardAlpha = 0.45f

val LocalSheetContentBottomInset = staticCompositionLocalOf { 0.dp }

@Composable
fun HyperSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    insideMargin: DpSize = DpSize(12.dp, 0.dp),
    followIme: Boolean = false,

    immersive: Boolean = false,

    bodyScroll: Boolean = false,

    innerScroll: Boolean = false,

    backdrop: Backdrop? = null,

    progressiveBlur: Boolean = false,

    onDismissFinished: (() -> Unit)? = null,

    scrollOffset: (() -> Float)? = null,
    startAction: (@Composable () -> Unit)? = null,
    endAction: (@Composable () -> Unit)? = null,
    headerBottomContent: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val context = LocalContext.current
    val navBottom = WindowInsets.navigationBarsIgnoringVisibility
        .asPaddingValues()
        .calculateBottomPadding()

    val gestureNavigation = remember(context) {
        runCatching {
            Settings.Secure.getInt(context.contentResolver, "navigation_mode", 2) == 2
        }.getOrDefault(true)
    }

    val bottomGap = when {
        navBottom <= 0.dp -> 0.dp
        gestureNavigation -> navBottom + 12.dp
        else -> navBottom
    }

    val popupBackdrop = rememberPopupBackdrop()

    var heldBackdrop by remember { mutableStateOf<Backdrop?>(null) }
    SideEffect { if (visible) heldBackdrop = backdrop ?: popupBackdrop }
    val hyperBackdrop = if (visible) {
        backdrop ?: popupBackdrop
    } else {
        heldBackdrop ?: backdrop ?: popupBackdrop
    }

    val advancedMaterial = LocalAdvancedMaterialEnabled.current

    GlassBottomSheet(
        show = visible,
        onDismissRequest = onDismiss,
        backdrop = if (advancedMaterial) hyperBackdrop else null,

        modifier = modifier,
        progressiveBlur = progressiveBlur,
        scrollOffset = scrollOffset,
        onDismissFinished = onDismissFinished,
        title = title,
        startAction = startAction,
        endAction = endAction,
        headerBottomContent = headerBottomContent ?: {},
        cornerRadius = 32.dp,
        material = glassSurfaceMaterial(),
        insideMargin = insideMargin,
        outsideMargin = DpSize(0.dp, 0.dp),

        defaultWindowInsetsPadding = followIme,
        content = { innerPadding ->
            when {
                immersive -> Column(modifier = Modifier.fillMaxWidth()) { content(innerPadding) }

                innerScroll -> CompositionLocalProvider(
                    LocalSheetContentBottomInset provides bottomGap,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) { content(innerPadding) }
                }

                bodyScroll -> {
                    val scrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .overScrollVertical(isEnabled = { scrollState.maxValue > 0 })
                            .verticalScroll(scrollState, overscrollEffect = null)

                            .padding(innerPadding)
                            .padding(bottom = bottomGap),
                    ) {
                        content(innerPadding)
                    }
                }

                else -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = innerPadding.calculateTopPadding())
                        .padding(bottom = bottomGap),
                ) {
                    content(innerPadding)
                }
            }
        },
    )
}

@Composable
fun SheetHeader(
    text: String,
    modifier: Modifier = Modifier,
    standardTitle: Boolean = false,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (standardTitle) {
                    Modifier.padding(top = 6.dp, bottom = 12.dp)
                } else {
                    Modifier.padding(top = 2.dp, bottom = 6.dp).offset(y = (-10).dp)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            modifier = Modifier.fillMaxWidth(),
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = if (standardTitle) MiuixTheme.textStyles.title4.fontSize else 20.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
fun SheetCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    clipContent: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (clipContent) Modifier.clip(RoundedCornerShape(20.dp)) else Modifier)
            .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = SheetCardAlpha), RoundedCornerShape(20.dp))
            .padding(contentPadding),
        content = content,
    )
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
    onChangeQuality: (Song) -> Unit,
    onOpenWith: (Song) -> Unit,
    onEditMetadata: (Song) -> Unit,
    onDownload: (Song) -> Unit,
    onShare: (Song) -> Unit,
    onHide: ((Song) -> Unit)? = null,
    onDelete: ((Song) -> Unit)? = null,
    deleteLabel: String = "删除歌曲",
    deleteIcon: ImageVector = MiuixIcons.Symbol.Delete.toImageVector(),
    showFavoriteOption: Boolean = true,
    showSleepTimerEntry: Boolean = false,
    onOpenSleepTimer: () -> Unit = {},
    onUploadToCloud: (Song) -> Unit = {},
    onOpenComments: (Song) -> Unit = {},
    onOpenSourceSwitch: (Song) -> Unit = {},
    backdrop: Backdrop? = null,
) {
    var lastSong by remember { mutableStateOf<Song?>(null) }
    if (song != null) lastSong = song
    val playbackSong = PlaybackController.state.collectAsState().value.song
    val shownSong = playbackSong?.takeIf { it.id == (song ?: lastSong)?.id } ?: song ?: lastSong
    val scheme = MiuixTheme.colorScheme
    val context = LocalContext.current
    val settings by MusicLibrary.settings.collectAsState()
    val favorites by MusicLibrary.favorites.collectAsState()

    fun copyToClipboard(label: String, text: String) {
        if (text.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "已复制$label", Toast.LENGTH_SHORT).show()
    }

    val layoutDirection = LocalLayoutDirection.current

    HyperSheet(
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
        val target = shownSong ?: return@HyperSheet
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

                    val _ = MiPlayAudioManager.create(context).openRoutePicker()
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
                            transitionSpec = { favoriteIconTransition() },
                            label = "sheetFavoriteHeart",
                        ) { liked ->
                            androidx.compose.foundation.Image(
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
                    icon = MiuixIcons.Symbol.Playlist.toImageVector(SymbolWeights.Demibold),
                    height = tileHeight,
                    modifier = Modifier.weight(1f),
                ) { onDismiss(); onAddToQueue(target) }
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

                if (target.isLocal) {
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
                    MenuEntry(MiuixIcons.Symbol.GridView.toImageVector(), "在其他应用打开") {
                        onDismiss()
                        onOpenWith(target)
                    }
                    MenuEntry(MiuixIcons.Symbol.Edit.toImageVector(), "元数据编辑") {
                        onDismiss()
                        onEditMetadata(target)
                    }
                }

                if (target.isCloud) {
                } else if (!target.isLocal) {
                    MenuEntry(MiuixIcons.Symbol.Music1.toImageVector(), "切换音源") {
                        onDismiss()
                        onOpenSourceSwitch(target)
                    }
                    MenuEntry(MiuixIcons.Symbol.ReplyAll.toImageVector(), "查看评论") {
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
}

@Composable
private fun TrackSummaryHeader(
    target: Song,
    showSourceTags: Boolean,
) {
    val scheme = MiuixTheme.colorScheme
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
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
                url = StreamApi.coverUrl(target, CoverSize.SMALL.request).ifBlank { null },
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
                    if (showSourceTags && (target.isMusicFree || target.isAutoSource)) {
                        val platformKey = StreamApi.playingPlatformKey(target)
                        StreamApi.playingPlatformLabel(target).takeIf { it.isNotBlank() }?.let { label ->
                            SourceBadge(
                                text = label,
                                container = Color(MusicFreePlatforms.brandColorArgb(platformKey)),
                            )
                        }
                    } else if (target.isCloud) {
                        SourceBadge(text = "云端", container = SourceColorCloud)
                    } else if (target.isLocal) {
                        SourceBadge(text = "本地", container = SourceColorLocal)
                    } else if (showSourceTags) {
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

enum class AppPickerKind { OpenWith, Metadata }@Composable
fun AppPickerSheet(
    visible: Boolean,
    kind: AppPickerKind,
    song: Song?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    HyperSheet(visible = visible && song != null, onDismiss = onDismiss, bodyScroll = true) {
        val target = song
        SheetHeader("选择应用", standardTitle = true)
        SheetCard {
            when (kind) {
                AppPickerKind.OpenWith -> {
                    AppEntry(
                        icon = MiuixIcons.Symbol.OverseasMusic.toImageVector(),
                        text = "Melox",
                        iconSize = AppIconSize * 1.18f,
                    ) {
                        onDismiss()
                        if (target != null) launchInApp(context, target, MeloxBridge.PACKAGE, "Melox")
                    }
                    AppEntry(painterResource(R.drawable.ic_app_halcyon), "Halcyon") {
                        onDismiss()
                        if (target != null) launchInApp(context, target, MeloxBridge.HALCYON_PACKAGE, "Halcyon")
                    }
                    AppEntry(painterResource(R.drawable.ic_app_megurine_music), "椒盐音乐", iconSize = 20.dp) {
                        onDismiss()
                        if (target != null) launchInApp(context, target, MeloxBridge.SALT_PACKAGE, "椒盐音乐")
                    }
                }

                AppPickerKind.Metadata -> {
                    AppEntry(painterResource(R.drawable.ic_app_lyrico), "Lyrico") {
                        onDismiss()
                        target?.let { launchEditor(context, it, MetadataEditBridge.Target.LYRICO, "Lyrico") }
                    }
                    AppEntry(painterResource(R.drawable.ic_app_music_tags), "音乐标签") {
                        onDismiss()
                        target?.let { launchEditor(context, it, MetadataEditBridge.Target.MUSIC_TAGS, "音乐标签") }
                    }
                    AppEntry(painterResource(R.drawable.ic_app_salt_analysis), "椒盐音频分析") {
                        onDismiss()
                        target?.let { launchEditor(context, it, MetadataEditBridge.Target.SALT_ANALYSIS, "椒盐音频分析") }
                    }
                    AppEntry(painterResource(R.drawable.ic_app_musictagger), "音签 MusicTagger") {
                        onDismiss()
                        target?.let { launchEditor(context, it, MetadataEditBridge.Target.MUSIC_TAGGER, "音签 MusicTagger") }
                    }
                }
            }
        }
    }
}

private fun launchInApp(context: Context, song: Song, packageName: String, label: String) {
    when (MeloxBridge.play(context, song, packageName)) {
        MeloxBridge.Result.NotInstalled ->
            Toast.makeText(context, "还没有安装$label", Toast.LENGTH_SHORT).show()
        MeloxBridge.Result.Failed ->
            Toast.makeText(context, "无法在${label}中打开", Toast.LENGTH_SHORT).show()
        MeloxBridge.Result.Launched -> Unit
    }
}

private fun launchEditor(context: Context, song: Song, target: MetadataEditBridge.Target, label: String) {
    when (MetadataEditBridge.edit(context, song, target)) {
        MetadataEditBridge.Result.NotInstalled ->
            Toast.makeText(context, "还没有安装$label", Toast.LENGTH_SHORT).show()
        MetadataEditBridge.Result.Failed ->
            Toast.makeText(context, "无法在${label}中编辑该歌曲", Toast.LENGTH_SHORT).show()
        MetadataEditBridge.Result.Launched -> Unit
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
    icon: androidx.compose.ui.graphics.painter.Painter,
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
        androidx.compose.foundation.Image(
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
            androidx.compose.foundation.Image(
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
    fontSize: androidx.compose.ui.unit.TextUnit = 16.sp,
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
        androidx.compose.foundation.Image(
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

internal val FavoriteHeartRed = Color(0xFFE74B3C)

@Composable
private fun TrackActionTile(
    icon: ImageVector,
    height: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    TrackActionTileShell(modifier = modifier, height = height, onClick = onClick) {
        androidx.compose.foundation.Image(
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

private fun <S> AnimatedContentTransitionScope<S>.favoriteIconTransition() =
    (
        fadeIn(tween(180, delayMillis = 130, easing = LinearOutSlowInEasing)) +
            scaleIn(
                tween(180, delayMillis = 130, easing = LinearOutSlowInEasing),
                initialScale = 0.6f,
            )
        ).togetherWith(
        fadeOut(tween(120, delayMillis = 20, easing = LinearEasing)) +
            scaleOut(tween(140, easing = LinearOutSlowInEasing), targetScale = 0.5f),
    )

@Composable
fun SourceSwitchSheet(
    visible: Boolean,
    song: Song?,
    onDismiss: () -> Unit,
) {
    var lastSong by remember { mutableStateOf<Song?>(null) }
    if (song != null) lastSong = song
    val target = lastSong
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val plugins = MusicFreePluginStore.enabledPlugins()
    val currentPluginId = target?.let { StreamApi.streamPluginId(it) }
    val scheme = MiuixTheme.colorScheme

    HyperSheet(
        visible = visible && target != null,
        onDismiss = onDismiss,
    ) {
        val listState = rememberLazyListState()
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val listMax = if (maxHeight.value.isFinite()) {
                (maxHeight - 58.dp).coerceAtLeast(150.dp)
            } else {
                420.dp
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                SheetHeader("选择音源", standardTitle = true)
                if (plugins.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LibraryEmptyState(
                            icon = MiuixIcons.Symbol.SoundWave.toImageVector(),
                            text = "没有可用音源",
                        )
                    }
                } else {
                    val cardHeight = (ArtistPickerRowHeight * plugins.size + 12.dp)
                        .coerceAtMost(listMax)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cardHeight)
                            .clip(RoundedCornerShape(20.dp))
                            .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha)),
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            itemsIndexed(plugins) { _, plugin ->
                                val selected = plugin.id == currentPluginId
                                AppEntry(
                                    icon = MiuixIcons.Symbol.SoundWave.toImageVector(),
                                    text = plugin.displayName,
                                    iconSize = AppIconSize,
                                    selected = selected,
                                    trailing = if (selected) {
                                        {
                                            androidx.compose.foundation.Image(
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
                                            runCatching { StreamApi.matchInPlugin(plugin.id, current) }.getOrNull()
                                        }
                                        if (matched != null) {
                                            StreamApi.setPreferredSource(current, plugin.id, matched)

                                            PlaybackController.applySourceSwitch(
                                                current.id,
                                                StreamApi.adoptSourceMetadata(current, matched),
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
                }
            }
        }
    }
}

@Composable
fun PlaylistPickerSheet(
    songs: List<Song>,
    onDismiss: () -> Unit,
    onPick: (List<Song>, Playlist) -> Unit,
    onCreateNew: (List<Song>) -> Unit,
) {
    var lastSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    if (songs.isNotEmpty()) lastSongs = songs
    val list by MusicLibrary.playlists.collectAsState()
    val scheme = MiuixTheme.colorScheme

    HyperSheet(
        visible = songs.isNotEmpty(),
        onDismiss = onDismiss,
        title = "加入歌单",
        progressiveBlur = true,
        bodyScroll = true,
        startAction = {
            TopBarGlassAction(
                symbol = MiuixIcons.Symbol.Close1,
                description = "关闭",
                onClick = onDismiss,
                modifier = Modifier.padding(start = 12.dp),
            )
        },
        endAction = {
            TopBarGlassAction(
                symbol = MiuixIcons.Symbol.Add,
                description = "新建歌单",
                onClick = {
                    onCreateNew(lastSongs)
                    onDismiss()
                },
                modifier = Modifier.padding(end = 12.dp),
            )
        },
    ) {
        val target = lastSongs
        Column(modifier = Modifier.fillMaxWidth()) {
            if (list.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LibraryEmptyState(
                        icon = MiuixIcons.Symbol.Item.toImageVector(),
                        text = "没有歌单",
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha))

                        .padding(vertical = 8.dp),
                ) {
                    list.forEach { playlist ->
                        val cover = remember(playlist.cover, playlist.songs) {
                            playlist.cover.ifBlank {
                                playlist.songs.firstOrNull()?.let {
                                    StreamApi.coverUrl(it, CoverSize.SMALL.request)
                                }.orEmpty()
                            }.ifBlank { null }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { onPick(target, playlist); onDismiss() }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (cover != null) {
                                NetCover(
                                    url = cover,
                                    modifier = Modifier.size(44.dp),
                                    corner = 6.dp,
                                    maxSize = CoverSize.SMALL.decode,
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(scheme.surfaceContainerHighest),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = playlist.name,
                                    color = scheme.onSurface,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${playlist.songs.size} 首歌曲",
                                    color = scheme.onSurfaceVariantSummary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArtistPickerSheet(
    song: Song?,
    onDismiss: () -> Unit,
    onPick: (String, String) -> Unit,
    backdrop: Backdrop? = null,
) {
    var lastSong by remember { mutableStateOf<Song?>(null) }
    if (song != null) lastSong = song
    val scheme = MiuixTheme.colorScheme

    HyperSheet(
        visible = song != null,
        onDismiss = onDismiss,
        backdrop = backdrop,
    ) {
        val target = lastSong ?: return@HyperSheet
        val entry = StreamApi.entrySong(target)
        val pluginId = StreamApi.entryPluginId(target)
        val visible = song != null
        val listState = rememberLazyListState()

        fun artistIdAt(index: Int): String =
            entry.artistIds.getOrNull(index).orEmpty()
        var avatars by remember(target.id) { mutableStateOf<Map<Int, String>>(emptyMap()) }
        LaunchedEffect(target.id, visible) {
            if (!visible) return@LaunchedEffect
            avatars = emptyMap()
            entry.artists.forEachIndexed { index, artist ->
                launch {
                    val url = runCatching {
                        StreamApi.artistAvatar(
                            artist,
                            artistIdAt(index),
                            pluginId,
                        )
                    }.getOrDefault("")
                    if (url.isNotBlank()) avatars = avatars + (index to url)
                }
            }
        }
        LaunchedEffect(target.id) {
            if (entry.artists.isNotEmpty()) listState.scrollToItem(0)
        }
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val listMax = if (maxHeight.value.isFinite()) {
                (maxHeight - 58.dp).coerceAtLeast(150.dp)
            } else {
                420.dp
            }
            val cardHeight = (ArtistPickerRowHeight * entry.artists.size + 12.dp)
                .coerceAtMost(listMax)
            Column(modifier = Modifier.fillMaxWidth()) {
                SheetHeader("选择歌手", standardTitle = true)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cardHeight)
                        .clip(RoundedCornerShape(20.dp))
                        .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha)),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 6.dp),
                    ) {
                        itemsIndexed(entry.artists) { index, artist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        onPick(artist, artistIdAt(index))
                                        onDismiss()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ArtistPickerAvatar(url = avatars[index].orEmpty())
                                Spacer(Modifier.width(16.dp))
                                Text(
                                    text = artist,
                                    color = scheme.onSurface,
                                    fontSize = 17.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistPickerAvatar(url: String) {
    val scheme = MiuixTheme.colorScheme
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    val alpha = remember(url) { Animatable(0f) }
    LaunchedEffect(url) {
        if (url.isBlank()) return@LaunchedEffect
        val loaded = CoverLoader.load(url, 180)
        if (loaded != null) {
            bitmap = loaded
            alpha.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
        }
    }
    Box(
        modifier = Modifier
            .size(23.dp)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            imageVector = MiuixIcons.Symbol.ContactsCircle.toImageVector(),
            contentDescription = null,
            modifier = Modifier.size(23.dp),
            colorFilter = ColorFilter.tint(scheme.onSurface.copy(alpha = 0.92f)),
        )
        val image = bitmap
        if (image != null) {
            androidx.compose.foundation.Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { this.alpha = alpha.value },
            )
        }
    }
}
