package moe.megurine.music.ui.screens
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import kotlinx.coroutines.launch
import moe.megurine.music.music.CoverResolver
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.HiddenLibrary
import moe.megurine.music.music.LocalFixedWallpaperBackdrop
import moe.megurine.music.music.LocalIsWideScreen
import moe.megurine.music.music.LocalLibrary
import moe.megurine.music.music.LocalRailContentInset
import moe.megurine.music.music.LocalRailObstructionStart
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.PlaylistCoverStore
import moe.megurine.music.music.Song
import moe.megurine.music.music.SongText
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.WallpaperBackground
import moe.megurine.music.music.WallpaperManager
import moe.megurine.music.music.WebDavApi
import moe.megurine.music.music.matchesAlbum
import moe.megurine.music.ui.components.AlphabetSideBar
import moe.megurine.music.ui.components.AlphabetSideBarWidth
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.components.EmptyHint
import moe.megurine.music.ui.components.GlassMenuOption
import moe.megurine.music.ui.components.GlassMenuSection
import moe.megurine.music.ui.components.GlassMenuSectionsPopup
import moe.megurine.music.ui.components.GlassTopBarBandDefaults
import moe.megurine.music.ui.components.GlassTopBarBandHost
import moe.megurine.music.ui.components.HyperSheet
import moe.megurine.music.ui.components.LocalSheetContentBottomInset
import moe.megurine.music.ui.components.LocalTrackNumberBadgeColors
import moe.megurine.music.ui.components.LocalTrackNumberBadgeStyle
import moe.megurine.music.ui.components.RefreshIndicator
import moe.megurine.music.ui.components.SelectionAction
import moe.megurine.music.ui.components.SelectionBarState
import moe.megurine.music.ui.components.SheetCardAlpha
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.StableTopAppBarInset
import moe.megurine.music.ui.components.TopBarIcon
import moe.megurine.music.ui.components.TopBarSlotGlassButton
import moe.megurine.music.ui.components.TopBarSlotSwap
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.components.rememberGlassTopBarBandStrength
import moe.megurine.music.ui.components.rememberPlaylistCoverPick
import moe.megurine.music.ui.components.stableTopAppBarHorizontalInsets
import moe.megurine.music.ui.components.toTopBarVector
import moe.megurine.music.ui.effects.ContentFadeState
import moe.megurine.music.ui.effects.contentFade
import moe.megurine.music.ui.effects.miuix.LocalActiveBackdrop
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.LocalCardGlassStyle
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import moe.megurine.music.ui.effects.rememberContentFade
import moe.megurine.music.ui.effects.rememberLoadingAlpha
import moe.megurine.music.ui.player.ShuffleIcon
import moe.megurine.music.ui.player.bottomBarAreaHeight
import moe.megurine.music.ui.player.smoothstep
import moe.megurine.music.ui.theme.miuixLocalColors
import moe.megurine.music.ui.utils.AlphabetSections
import moe.megurine.music.ui.utils.LibrarySortKey
import moe.megurine.music.ui.utils.LibrarySortTarget
import moe.megurine.music.ui.utils.hasAlphabetSections
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.utils.songColumns
import moe.megurine.music.ui.utils.sortedForLibraryIndexed
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Cutout
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.FileDownloads
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun AlbumScreen(
    albumName: String,
    artistName: String,
    albumId: String = "",
    pluginId: String = "",
    albumMid: String = "",
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    onPlay: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit = {},
    onMore: (Song) -> Unit,
) {
    val columns = songColumns()
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var cover by remember { mutableStateOf<String?>(null) }
    var albumTitle by remember { mutableStateOf(albumName) }
    var albumArtist by remember { mutableStateOf(artistName) }
    var publishDate by remember { mutableStateOf("") }
    var albumWiki by remember { mutableStateOf("") }
    var showWiki by remember { mutableStateOf(false) }
    var albumPlatform by remember { mutableStateOf("") }
    var resolvedAlbumId by remember(albumId, albumMid) { mutableStateOf(albumId) }
    var rawCover by remember(albumId, albumMid) { mutableStateOf("") }
    val favoriteAlbums by MusicLibrary.favoriteAlbums.collectAsState()
    val haptic = LocalHapticFeedback.current

    val contentFade = remember { ContentFadeState(emptyList<Unit>(), initialAlpha = 0f) }
    LaunchedEffect(loading) { if (!loading) contentFade.blink() }

    val darkTheme = isAppDarkTheme()
    val albumArtwork = rememberAlbumArtwork(cover)
    val albumScheme = remember(albumArtwork?.palette, darkTheme) {
        albumControlColors(albumArtwork?.palette, darkTheme)
    }
    val albumCardStyle = rememberUpdatedState(
        remember(darkTheme) { albumControlCardStyle(darkTheme) },
    )
    val albumListScheme = remember(albumArtwork?.palette) {
        albumControlColors(albumArtwork?.palette, dark = true)
    }
    val albumListCardStyle = rememberUpdatedState(
        remember { albumControlCardStyle(dark = true) },
    )
    val albumBackdrop = rememberLayerBackdrop()

    LaunchedEffect(albumId, albumMid, pluginId, albumName, artistName) {
        loading = true
        albumPlatform = StreamApi.platformOfPlugin(pluginId)
        resolvedAlbumId = albumId
        rawCover = ""
        val info = if (albumId.isNotBlank() || albumMid.isNotBlank() || albumName.isNotBlank()) {
            runCatching {
                StreamApi.albumInfo(albumId, pluginId, albumMid, albumName, artistName)
            }.getOrNull()
        } else {
            null
        }
        if (info != null) {
            songs = info.songs
            albumTitle = info.name.ifBlank { albumName }
            rawCover = info.cover
            cover = CoverResolver.forUrl(info.cover, CoverResolver.DETAIL).ifBlank { null }
            albumArtist = info.artist.ifBlank { artistName }
            publishDate = info.publishDate
            albumWiki = info.description
            resolvedAlbumId = info.id.ifBlank { albumId }
        }
        loading = false
    }

    val isAlbumFavorite = remember(
        favoriteAlbums,
        resolvedAlbumId,
        albumMid,
        albumTitle,
        albumArtist,
        pluginId,
    ) {
        favoriteAlbums.any {
            it.matchesAlbum(
                albumId = resolvedAlbumId,
                albumMid = albumMid,
                albumName = albumTitle,
                albumArtist = albumArtist,
                albumPluginId = pluginId,
            )
        }
    }
    val toggleAlbumFavorite = {
        if (!loading) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            MusicLibrary.toggleFavoriteAlbum(
                FavoriteAlbum(
                    id = resolvedAlbumId.ifBlank { albumId }.ifBlank { albumMid },
                    name = albumTitle,
                    artist = albumArtist,
                    cover = rawCover.ifBlank { cover.orEmpty() },
                    mid = albumMid,
                    pluginId = pluginId,
                ),
            )
        }
        Unit
    }

    val albumArtistLabel = remember(albumArtist, songs, albumPlatform) {
        val split = SongText.splitArtists(albumArtist, albumPlatform)
        when {
            split.isNotEmpty() -> split.joinToString(" / ")
            albumArtist.isNotBlank() -> albumArtist
            else -> {
                val mainArtists = songs.mapNotNull {
                    it.artists.firstOrNull()?.trim()?.takeIf { n -> n.isNotEmpty() }
                }.distinct()
                when {
                    mainArtists.size > 1 -> "Various Artists"
                    mainArtists.size == 1 -> mainArtists.first()
                    else -> "未知专辑艺术家"
                }
            }
        }
    }

    CompositionLocalProvider(
        miuixLocalColors provides albumScheme,
        LocalCardGlassStyle provides albumCardStyle,
        LocalTrackNumberBadgeColors provides albumScheme,
        LocalTrackNumberBadgeStyle provides albumCardStyle,
        LocalActiveBackdrop provides albumBackdrop,
        LocalAdvancedMaterialEnabled provides true,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(albumScheme.surface),
        ) {
            DetailPage(
            title = albumTitle,
            onBack = onBack,
            backdrop = backdrop,
            compactTitle = true,
            bleedHeader = true,
            autoHideTitle = true,
            autoHideTitleInWideScreen = true,
            hideWallpaper = true,
            activeBackdrop = albumBackdrop,
            background = {
                val heroHeight = albumHeroHeight()
                val pullOffset = LocalAlbumPullOffset.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(albumBackdrop),
                ) {
                    AlbumBlurBackdrop(
                        artwork = albumArtwork,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(heroHeight)
                            .graphicsLayer {
                                val pull = pullOffset().coerceAtLeast(0f)
                                val scale = 1f + pull / heroHeight.toPx()
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                alpha = if (pull > 0.5f) 1f else 0f
                            },
                    ) {
                        AlbumHeroCover(
                            cover = cover,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            },
            listModifier = Modifier.contentFade(contentFade),
            header = {
                AlbumHeroHeader(
                    cover = cover,
                    title = albumTitle,
                    artist = albumArtistLabel,
                    summary = "${songs.size} 首歌曲" + if (publishDate.isNotBlank()) " · $publishDate" else "",
                    hasWiki = albumWiki.isNotBlank(),
                    isFavorite = isAlbumFavorite,
                    onWiki = {
                        showWiki = true
                    },
                    onPlayAll = {
                        if (songs.isEmpty()) return@AlbumHeroHeader
                        onPlay(songs, 0)
                    },
                    onShuffle = {
                        if (songs.isEmpty()) return@AlbumHeroHeader
                        onShuffle(songs)
                    },
                    onToggleFavorite = toggleAlbumFavorite,
                )
            },
            overlay = {
                val loadingAlpha = rememberLoadingAlpha(loading, label = "albumLoadingAlpha")
                if (loadingAlpha > 0.001f) {
                    CompositionLocalProvider(
                        miuixLocalColors provides albumListScheme,
                        LocalCardGlassStyle provides albumListCardStyle,
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .graphicsLayer { alpha = loadingAlpha },
                        ) {
                            RefreshIndicator(text = "正在加载", size = 22.dp, strokeWidth = 2.dp)
                        }
                    }
                }
            },
        ) {
            if (!loading) when {
                songs.isEmpty() -> item {
                    CompositionLocalProvider(
                        miuixLocalColors provides albumListScheme,
                        LocalCardGlassStyle provides albumListCardStyle,
                    ) {
                        EmptyHint("暂无歌曲")
                    }
                }
                else -> itemsIndexed(songs.chunked(columns), key = { _, group -> group.first().id }) { groupIndex, group ->
                    CompositionLocalProvider(
                        miuixLocalColors provides albumListScheme,
                        LocalCardGlassStyle provides albumListCardStyle,
                    ) {
                        SongPairRow(
                            pair = group,
                            startIndex = groupIndex * columns,
                            columns = columns,
                        ) { index, song ->
                            TrackRow(
                                song = song,
                                onClick = { onPlay(songs, index) },
                                onMore = { onMore(song) },
                                highlightCurrentSong = true,
                                showCover = false,
                                showAlbum = false,
                                forceSourceTag = true,
                                trackNumber = index + 1,
                                contentPadding = if (columns == 2) {
                                    PaddingValues(vertical = 8.dp)
                                } else {
                                    PaddingValues(start = 16.dp, top = 8.dp, end = 0.dp, bottom = 8.dp)
                                },
                            )
                        }
                    }
                }
            }
        }
        AlbumWikiSheet(
            visible = showWiki,
            onDismiss = { showWiki = false },
            text = albumWiki,
        )
        }
    }
}

@Composable
internal fun AlbumWikiSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    text: String,
) {
    val scheme = MiuixTheme.colorScheme
    val advancedMaterial = rememberAdvancedMaterialEnabled()
    CompositionLocalProvider(LocalAdvancedMaterialEnabled provides advancedMaterial) {
        HyperSheet(visible = visible, onDismiss = onDismiss, innerScroll = true) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val bottomInset = LocalSheetContentBottomInset.current
                val sheetMaxHeight = (maxHeight - 58.dp - bottomInset).coerceAtLeast(180.dp)
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = bottomInset)) {
                    Box(modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp)) {
                        Text(
                            text = "专辑百科",
                            modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
                            color = scheme.onSurface,
                            fontSize = MiuixTheme.textStyles.title4.fontSize,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha), RoundedCornerShape(20.dp))
                            .heightIn(max = sheetMaxHeight)
                            .overScrollVertical()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                    ) {
                        Text(
                            text = text,
                            color = scheme.onSurfaceSecondary,
                            fontSize = 15.sp,
                            lineHeight = 24.sp,
                        )
                    }
                }
            }
        }
    }
}

internal const val HeroFeatherStops = 13
internal const val HeroFeatherStart = 0.55f

@Composable
internal fun albumHeroHeight(): Dp {
    val screenHeight = LocalConfiguration.current.screenHeightDp
    return (screenHeight * 0.56f).coerceIn(340f, 620f).dp
}

@Composable
internal fun AlbumHeroCover(
    cover: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(color = Color.Black.copy(alpha = 0.15f))
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = Array(HeroFeatherStops) { index ->
                            val t = index / (HeroFeatherStops - 1f)
                            val fall = smoothstep(
                                ((t - HeroFeatherStart) / (1f - HeroFeatherStart)).coerceIn(0f, 1f),
                            )
                            t to Color.White.copy(alpha = 1f - fall)
                        },
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        if (cover != null) {
            NetCover(
                url = cover,
                modifier = Modifier.fillMaxSize(),
                corner = 0.dp,
                maxSize = CoverSize.LARGE.decode,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.secondaryContainer),
            )
        }
    }
}

@Composable
internal fun AlbumHeroHeader(
    cover: String?,
    title: String,
    artist: String,
    summary: String,
    hasWiki: Boolean,
    isFavorite: Boolean,
    onWiki: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val heroHeight = albumHeroHeight()
    val pullOffset = LocalAlbumPullOffset.current
    Box(modifier = Modifier.fillMaxWidth().height(heroHeight)) {
        AlbumHeroCover(
            cover = cover,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val pull = pullOffset().coerceAtLeast(0f)
                    alpha = if (pull > 0.5f) 0f else 1f
                },
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                modifier = Modifier.offset(x = (-2).dp),
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (artist.isNotBlank()) {
                Text(
                    text = artist,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = summary,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (hasWiki) {
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = onWiki,
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "百科",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Icon(
                        imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AlbumPlayAllPill(onClick = onPlayAll)
                AlbumShuffleButton(onClick = onShuffle)
                AlbumFavoriteButton(
                    isFavorite = isFavorite,
                    onClick = onToggleFavorite,
                )
            }
        }
    }
}

@Composable
internal fun AlbumPlayAllPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = remember { RoundedCornerShape(999.dp) }
    Row(
        modifier = modifier
            .cardGlass(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.Play.toImageVector(),
            contentDescription = null,
            tint = scheme.onSurfaceContainer,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "播放全部",
            color = scheme.onSurfaceContainer,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
internal fun AlbumShuffleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = remember { RoundedCornerShape(999.dp) }
    Box(
        modifier = modifier
            .size(38.dp)
            .cardGlass(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = ShuffleIcon,
            contentDescription = "随机播放",
            tint = scheme.onSurfaceContainer,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun AlbumFavoriteButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = remember { RoundedCornerShape(999.dp) }
    Box(
        modifier = modifier
            .size(38.dp)
            .cardGlass(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        FavoriteHeartIcon(
            liked = isFavorite,
            contentDescription = if (isFavorite) "取消收藏专辑" else "收藏专辑",
            iconSize = 18.dp,
            unselectedTint = scheme.onSurfaceContainer,
            label = "albumFavoriteHeart",
        )
    }
}
