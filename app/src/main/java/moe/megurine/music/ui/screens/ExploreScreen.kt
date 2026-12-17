package moe.megurine.music.ui.screens
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed as staggeredItemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.megurine.music.R
import moe.megurine.music.music.CoverLoader
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.FollowedArtist
import moe.megurine.music.music.HomeRecommendStore
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.SearchHistoryStore
import moe.megurine.music.music.Song
import moe.megurine.music.music.SongRecommender
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.StreamApi.SearchAlbum
import moe.megurine.music.music.StreamApi.SearchArtist
import moe.megurine.music.music.StreamApi.SearchPlaylist
import moe.megurine.music.music.matchesAlbum
import moe.megurine.music.ui.basic.chipBounce
import moe.megurine.music.ui.basic.rememberChipBounce
import moe.megurine.music.ui.components.CardInfoAction
import moe.megurine.music.ui.components.CardInfoSection
import moe.megurine.music.ui.components.EmptyHint
import moe.megurine.music.ui.components.RefreshIndicator
import moe.megurine.music.ui.components.SectionHeading
import moe.megurine.music.ui.components.SectionSpacing
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.components.TrackRowTrailingAction
import moe.megurine.music.ui.components.trackRowPressFeedback
import moe.megurine.music.ui.effects.contentCrossfade
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import moe.megurine.music.ui.search.SearchTabRowGap
import moe.megurine.music.ui.utils.contentFraction
import moe.megurine.music.ui.utils.responsiveColumnCount
import moe.megurine.music.ui.utils.songColumns
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Album1
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollHorizontal
import top.yukonga.miuix.kmp.utils.overScrollVertical

internal val PlayBarTopReserve = 133.dp

private const val BoardCardCount = 60

@Composable
fun ExploreScreen(
    onPlaySongs: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onOpenPlaylist: (StreamApi.TrendItem) -> Unit = {},
    onOpenRadio: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenLocalLibrary: () -> Unit = {},
    onOpenCloudServers: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenSourceSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    active: Boolean = true,
    scrollBehavior: ScrollBehavior? = null,

    contentStartInset: Dp = 0.dp,
    contentEndInset: Dp = 0.dp,
) {
    val scheme = MiuixTheme.colorScheme
    val history by MusicLibrary.history.collectAsState()
    val playlists by MusicLibrary.playlists.collectAsState()
    val favorites by MusicLibrary.favorites.collectAsState()
    val followedArtists by MusicLibrary.followedArtists.collectAsState()
    val settings by MusicLibrary.settings.collectAsState()

    val localPool = remember(history, playlists, favorites) {
        (history + favorites + playlists.flatMap { it.songs })
            .distinctBy { it.id }

            .filterNot { it.isRadio }
    }
    val preferenceEnabled = settings.playlistPreferenceEnabled
    val preferences = settings.playlistPreferences
    val recommendSongs by HomeRecommendStore.songs.collectAsState()

    val refreshScope = rememberCoroutineScope()
    val pullState = rememberPullToRefreshState()
    var refreshing by remember { mutableStateOf(false) }

    val recommendRowState = rememberLazyListState()

    var recommendBoards by remember { mutableStateOf<List<StreamApi.TrendItem>>(emptyList()) }

    LaunchedEffect(Unit) {
        val cached = runCatching { StreamApi.cachedBoards() }.getOrDefault(emptyList())
        if (cached.isNotEmpty()) recommendBoards = cached.take(BoardCardCount)
    }

    fun refreshRecommend() {
        if (refreshing) return
        val seeds = localPool
        val followed = followedArtists
        val preferenceOn = preferenceEnabled
        val prefs = preferences
        refreshing = true
        refreshScope.launch {
            val expanded = runCatching {
                SongRecommender.recommend(
                    seeds = seeds,
                    followed = followed,
                    preferences = prefs,
                    preferenceEnabled = preferenceOn,
                )
            }.getOrDefault(emptyList())
            val freshBoards = runCatching { StreamApi.refreshBoards() }.getOrDefault(emptyList())
            delay(420)
            val pool = (seeds + expanded).distinctBy { it.id }
            if (pool.isNotEmpty()) {
                HomeRecommendStore.update(pool.shuffled().take(10))
            }
            if (freshBoards.isNotEmpty()) {
                recommendBoards = freshBoards.take(BoardCardCount)
            }
            refreshing = false
        }
    }

    LaunchedEffect(recommendSongs, active) {
        if (!active) return@LaunchedEffect
        recommendSongs.forEach { s ->

            val c = StreamApi.coverUrl(s, CoverSize.MEDIUM.request)
            if (c.isNotBlank()) CoverLoader.pin(c, CoverSize.MEDIUM.decode)
        }
    }

    val columns = songColumns()
    val fraction = contentFraction(columns)

    val titlePad = 26.dp
    val cardPad = 16.dp
    val cardShape = rememberSquircleShape(20.dp)
    val cardColors = cardGlassColors()
    val pageScrollState = rememberLazyStaggeredGridState()
    val gridScrollState = rememberLazyGridState()

        Box(
        modifier = modifier
            .fillMaxSize()

            .then(scrollBehavior?.let { Modifier.nestedScroll(it.nestedScrollConnection) } ?: Modifier),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val fullHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

        val pinContent = LocalConfiguration.current.let {
            it.screenWidthDp > it.screenHeightDp
        } && !refreshing && (
            pageScrollState.firstVisibleItemIndex > 0 || pageScrollState.firstVisibleItemScrollOffset > 0 ||
                gridScrollState.firstVisibleItemIndex > 0 || gridScrollState.firstVisibleItemScrollOffset > 0
            )

        PullToRefresh(
            isRefreshing = refreshing,
            onRefresh = { refreshRecommend() },
            pullToRefreshState = pullState,

            contentPadding = PaddingValues(top = topInset),
            refreshTexts = listOf("下拉刷新推荐", "松开刷新推荐", "正在为你重新推荐", "推荐已更新"),
            refreshTextStyle = TextStyle(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
        ) {
            val landscape = maxWidth > maxHeight
            if (landscape) {
                val boardColumns = responsiveColumnCount(
                    availableWidth = maxWidth,
                    horizontalPadding = cardPad * 2 + contentStartInset + contentEndInset,
                    minimumCellWidth = 150.dp,
                    spacing = 12.dp,
                    minimumColumns = 3,
                    maximumColumns = 6,
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(boardColumns),
                    state = gridScrollState,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (pinContent) Modifier.cancelRefreshPush(fullHeightPx) else Modifier)
                        .overScrollVertical(onOffsetChanged = { offset -> scrollBehavior?.state?.overscrollOffset = offset }),
                    contentPadding = PaddingValues(
                        start = contentStartInset,
                        end = contentEndInset,
                        top = topInset + 4.dp,
                        bottom = PlayBarTopReserve + 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(-cardPad, Alignment.Start),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    item(span = { GridItemSpan(boardColumns) }) {
                        Column(Modifier.fillMaxWidth()) {
                            SectionHeading(
                                text = "猜你想听",
                                startPadding = titlePad,
                                endPadding = titlePad,
                            )

                            if (recommendSongs.isEmpty()) {
                                Card(
                                    cornerRadius = 20.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = cardPad, end = cardPad)
                                        .cardGlass(cardShape),

                                    insideMargin = PaddingValues(0.dp),
                                    colors = cardColors,
                                ) {
                                    CardInfoSection(
                                        icon = MiuixIcons.Symbol.Album1.toImageVector(),
                                        title = "还没有推荐歌曲",
                                        subtitle = "多听几首歌，我们会为你生成专属推荐",

                                        actions = listOf(
                                            CardInfoAction("添加 MusicFree 音源", onClick = onOpenSourceSettings),
                                            CardInfoAction("搜索歌曲", onClick = onOpenSearch),
                                            CardInfoAction("扫描本地歌曲", onClick = onOpenLocalLibrary),
                                            CardInfoAction("配置 WebDAV 服务器", onClick = onOpenCloudServers),
                                            CardInfoAction("个性化应用设置", onClick = onOpenSettings),
                                        ),
                                    )
                                }
                            } else {
                                LazyRow(
                                    state = recommendRowState,
                                    modifier = Modifier
                                        .layout { measurable, constraints ->
                                            val start = contentStartInset.roundToPx()
                                            val end = contentEndInset.roundToPx()
                                            val slot = constraints.maxWidth
                                            val placeable = measurable.measure(
                                                Constraints(
                                                    minWidth = slot + start + end,
                                                    maxWidth = slot + start + end,
                                                    minHeight = constraints.minHeight,
                                                    maxHeight = constraints.maxHeight,
                                                ),
                                            )
                                            layout(slot, placeable.height) {
                                                placeable.placeRelative(-start, 0)
                                            }
                                        }
                                        .overScrollHorizontal(),
                                    contentPadding = PaddingValues(
                                        start = cardPad + contentStartInset,
                                        end = cardPad + contentEndInset,
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    itemsIndexed(recommendSongs, key = { _, s -> s.id }) { index, song ->
                                        RecommendCard(
                                            song = song,
                                            active = active,
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = tween(320, easing = FastOutSlowInEasing),
                                                fadeOutSpec = tween(200, easing = FastOutSlowInEasing),
                                                placementSpec = null,
                                            ),
                                        ) { onPlaySongs(recommendSongs, index) }
                                    }
                                }
                            }
                        }
                    }

                    item(span = { GridItemSpan(boardColumns) }) {
                        Column(Modifier.fillMaxWidth()) {
                            Spacer(Modifier.height(SectionSpacing))

                            SectionHeading(
                                text = "电台模式",
                                startPadding = titlePad,
                                endPadding = titlePad,
                            )

                            RadioModeCard(
                                onOpen = onOpenRadio,
                                startPadding = cardPad,
                                endPadding = cardPad,
                            )
                        }
                    }

                    if (recommendBoards.isNotEmpty()) {
                        item(span = { GridItemSpan(boardColumns) }) {
                            Column(Modifier.fillMaxWidth()) {
                                Spacer(Modifier.height(SectionSpacing))

                                SectionHeading(
                                    text = "推荐歌单",
                                    startPadding = titlePad,
                                    endPadding = titlePad,
                                )
                            }
                        }
                        gridItems(recommendBoards, key = { it.id }) { board ->
                            Box(
                                Modifier
                                    .animateItem()
                                    .padding(start = cardPad, end = cardPad, bottom = 12.dp),
                            ) {
                                PlaylistCard(
                                    item = board,
                                    active = active,
                                    titleSize = 14.sp,
                                    titleWeight = FontWeight.SemiBold,
                                    titleLines = 2,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                ) { onOpenPlaylist(board) }
                            }
                        }
                    }
                }
            } else {
            val boardColumns = responsiveColumnCount(
                availableWidth = maxWidth,
                horizontalPadding = cardPad * 2 + contentStartInset + contentEndInset,
                minimumCellWidth = 150.dp,
                spacing = 12.dp,
                minimumColumns = 2,
                maximumColumns = 4,
            )
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(boardColumns),
                state = pageScrollState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (pinContent) Modifier.cancelRefreshPush(fullHeightPx) else Modifier)
                    .overScrollVertical(onOffsetChanged = { offset -> scrollBehavior?.state?.overscrollOffset = offset }),
                contentPadding = PaddingValues(
                    start = contentStartInset,
                    end = contentEndInset,
                    top = topInset + 4.dp,
                    bottom = PlayBarTopReserve + 24.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(-cardPad),
                verticalItemSpacing = 0.dp,
            ) {
                item(key = "recommend", span = StaggeredGridItemSpan.FullLine) {
                Column(Modifier.fillMaxWidth()) {
                SectionHeading(
                    text = "猜你想听",
                    startPadding = titlePad,
                    endPadding = titlePad,
                )

                AnimatedContent(
                    targetState = recommendSongs.isEmpty(),
                    transitionSpec = {
                        (
                            fadeIn(animationSpec = tween(260)) + slideInVertically(
                                animationSpec = tween(260, easing = FastOutSlowInEasing),
                            ) { h -> h / 10 }
                            ).togetherWith(
                            fadeOut(animationSpec = tween(170)),
                        ).using(
                            SizeTransform(clip = false) { _, _ ->
                                tween(300, easing = FastOutSlowInEasing)
                            },
                        )
                    },
                    label = "recommendSection",
                ) { empty ->
                    if (empty) {
                        Card(
                            cornerRadius = 20.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = cardPad, end = cardPad)
                                .cardGlass(cardShape),

                            insideMargin = PaddingValues(0.dp),
                            colors = cardColors,
                        ) {
                            CardInfoSection(
                                icon = MiuixIcons.Symbol.Album1.toImageVector(),
                                title = "还没有推荐歌曲",
                                subtitle = "多听几首歌，我们会为你生成专属推荐",

                                actions = listOf(
                                    CardInfoAction("添加 MusicFree 音源", onClick = onOpenSourceSettings),
                                    CardInfoAction("搜索歌曲", onClick = onOpenSearch),
                                    CardInfoAction("扫描本地歌曲", onClick = onOpenLocalLibrary),
                                    CardInfoAction("配置 WebDAV 服务器", onClick = onOpenCloudServers),
                                    CardInfoAction("个性化应用设置", onClick = onOpenSettings),
                                ),
                            )
                        }
                    } else {
                        LazyRow(
                            state = recommendRowState,
                            modifier = Modifier
                                .layout { measurable, constraints ->
                                    val start = contentStartInset.roundToPx()
                                    val end = contentEndInset.roundToPx()
                                    val slot = constraints.maxWidth
                                    val placeable = measurable.measure(
                                        Constraints(
                                            minWidth = slot + start + end,
                                            maxWidth = slot + start + end,
                                            minHeight = constraints.minHeight,
                                            maxHeight = constraints.maxHeight,
                                        ),
                                    )
                                    layout(slot, placeable.height) {
                                        placeable.placeRelative(-start, 0)
                                    }
                                }
                                .overScrollHorizontal(),
                            contentPadding = PaddingValues(
                                start = cardPad + contentStartInset,
                                end = cardPad + contentEndInset,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(recommendSongs, key = { _, s -> s.id }) { index, song ->
                                RecommendCard(
                                    song = song,
                                    active = active,
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(320, easing = FastOutSlowInEasing),
                                        fadeOutSpec = tween(200, easing = FastOutSlowInEasing),
                                        placementSpec = null,
                                    ),
                                ) { onPlaySongs(recommendSongs, index) }
                            }
                        }
                    }
                }
                }
                }

                item(key = "radio", span = StaggeredGridItemSpan.FullLine) {
                Column(Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(SectionSpacing))

                SectionHeading(
                    text = "电台模式",
                    startPadding = titlePad,
                    endPadding = titlePad,
                )

                RadioModeCard(
                    onOpen = onOpenRadio,
                    startPadding = cardPad,
                    endPadding = cardPad,
                )
                }
                }

                if (recommendBoards.isNotEmpty()) {
                    item(key = "boards-heading", span = StaggeredGridItemSpan.FullLine) {
                    Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(SectionSpacing))

                    SectionHeading(
                        text = "推荐歌单",
                        startPadding = titlePad,
                        endPadding = titlePad,
                    )
                    }
                    }
                    staggeredItemsIndexed(recommendBoards, key = { _, item -> item.id }) { index, item ->
                        Box(Modifier.animateItem().padding(start = cardPad, end = cardPad, bottom = if (landscape) 12.dp else cardPad)) {
                            PlaylistCard(
                                item = item,
                                active = active,
                                titleSize = 14.sp,
                                titleWeight = FontWeight.SemiBold,
                                titleLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(if (landscape) 1f else if (index == 0) 1f else 0.75f),
                            ) { onOpenPlaylist(item) }
                        }
                    }
                }

            }
            }
        }
        }
    }
}
