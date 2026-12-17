package moe.megurine.music.ui.screens
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed as staggeredItemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import moe.megurine.music.R
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.matchesAlbum
import moe.megurine.music.music.FollowedArtist
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.Song
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import moe.megurine.music.ui.components.EmptyHint
import moe.megurine.music.ui.effects.contentCrossfade
import moe.megurine.music.ui.search.SearchTabRowGap
import moe.megurine.music.ui.components.RefreshIndicator
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.components.TrackRowTrailingAction
import moe.megurine.music.ui.components.trackRowPressFeedback
import moe.megurine.music.ui.basic.chipBounce
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.basic.rememberChipBounce
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.icon.symbol.Album1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.music.CoverSize
import androidx.compose.ui.text.font.FontWeight
import moe.megurine.music.music.MusicFreePluginStore
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.CoverLoader
import moe.megurine.music.music.StreamApi.SearchAlbum
import moe.megurine.music.music.StreamApi.SearchArtist
import moe.megurine.music.music.StreamApi.SearchPlaylist
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.squircle.squircleClip
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import moe.megurine.music.music.SearchHistoryStore
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.SongRecommender
import moe.megurine.music.ui.utils.contentFraction
import moe.megurine.music.ui.utils.responsiveColumnCount
import moe.megurine.music.ui.utils.songColumns
import top.yukonga.miuix.kmp.utils.overScrollHorizontal
import top.yukonga.miuix.kmp.utils.overScrollVertical
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.collectIsPressedAsState
import moe.megurine.music.ui.components.CardInfoAction
import moe.megurine.music.ui.components.CardInfoSection
import moe.megurine.music.ui.components.SectionHeading
import moe.megurine.music.ui.components.SectionSpacing
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape

internal val PlayBarTopReserve = 133.dp

private const val BoardCardCount = 60

private object RecommendStore {
    val ids = MutableStateFlow<List<String>?>(null)
}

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
    var expandedPool by remember { mutableStateOf<List<Song>>(emptyList()) }
    val recommendPool = remember(localPool, expandedPool) {
        (localPool + expandedPool).distinctBy { it.id }
    }
    val poolById = remember(recommendPool) { recommendPool.associateBy { it.id } }

    val preferenceEnabled = settings.playlistPreferenceEnabled
    val preferences = settings.playlistPreferences
    LaunchedEffect(localPool, followedArtists, preferenceEnabled, preferences) {
        if (RecommendStore.ids.value != null) return@LaunchedEffect
        val expanded = SongRecommender.recommend(
            seeds = localPool,
            followed = followedArtists,
            preferences = preferences,
            preferenceEnabled = preferenceEnabled,
        )
        expandedPool = expanded
        if (expanded.isNotEmpty()) {
            RecommendStore.ids.value = (localPool + expanded).distinctBy { it.id }
                .shuffled().take(10).map { it.id }
        }
    }

    val recommendedIds by RecommendStore.ids.collectAsState()
    val recommendSongs: List<Song> = remember(recommendedIds, poolById) {
        recommendedIds?.mapNotNull { poolById[it] }.orEmpty()
    }

    val refreshScope = rememberCoroutineScope()
    val pullState = rememberPullToRefreshState()
    var refreshing by remember { mutableStateOf(false) }

    val recommendRowState = rememberLazyListState()

    var boardPool by remember { mutableStateOf<List<StreamApi.TrendItem>>(emptyList()) }
    var recommendBoards by remember { mutableStateOf<List<StreamApi.TrendItem>>(emptyList()) }

    val plugins by MusicFreePluginStore.plugins.collectAsState()
    val primarySourceId = remember(plugins) {
        plugins.filter { it.enabled }.minByOrNull { it.order }?.id.orEmpty()
    }
    val preferenceKey = if (settings.playlistPreferenceEnabled) settings.playlistPreferences.joinToString("\n") else ""
    LaunchedEffect(primarySourceId, preferenceKey) {
        boardPool = emptyList()
        recommendBoards = emptyList()
        if (primarySourceId.isBlank()) return@LaunchedEffect
        val cached = runCatching { StreamApi.recommendBoards() }.getOrDefault(emptyList())
        if (cached.isNotEmpty()) {
            boardPool = cached
            recommendBoards = cached.take(BoardCardCount)
        }
    }

    fun refreshRecommend() {
        if (refreshing) return

        val seeds = localPool
        val followed = followedArtists
        val preferenceOn = preferenceEnabled
        val prefs = preferences
        val boards = boardPool
        refreshing = true
        refreshScope.launch {
            if (boards.isEmpty()) {
                val fresh = runCatching { StreamApi.refreshBoards() }.getOrDefault(emptyList())
                if (fresh.isNotEmpty()) {
                    boardPool = fresh
                    recommendBoards = fresh.take(BoardCardCount)
                }
                refreshing = false
                return@launch
            }
            val expanded = SongRecommender.recommend(
                seeds = seeds,
                followed = followed,
                preferences = prefs,
                preferenceEnabled = preferenceOn,
            )
            if (expanded.isNotEmpty()) expandedPool = expanded
            delay(420)
            val pool = (seeds + expanded).distinctBy { it.id }
            if (pool.isNotEmpty()) {
                RecommendStore.ids.value = pool.shuffled().take(10).map { it.id }
            }

            if (boards.isNotEmpty()) {
                recommendBoards = boards.shuffled().take(BoardCardCount)
            }
            refreshing = false
        }
    }

    LaunchedEffect(recommendPool) {
        if (RecommendStore.ids.value != null) return@LaunchedEffect
        if (recommendPool.isEmpty() || recommendSongs.isNotEmpty()) return@LaunchedEffect
        RecommendStore.ids.value = recommendPool.shuffled().take(10).map { it.id }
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

private fun Modifier.cancelRefreshPush(fullHeightPx: Float): Modifier = layout { measurable, constraints ->
    val available = constraints.maxHeight
    if (available == Constraints.Infinity) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }
    val shift = (fullHeightPx - available).coerceAtLeast(0f)
    val placeable = measurable.measure(
        constraints.copy(minHeight = 0, maxHeight = fullHeightPx.roundToInt()),
    )
    layout(placeable.width, placeable.height) {
        placeable.placeRelative(0, -shift.roundToInt())
    }
}

@Composable
private fun RadioModeCard(
    onOpen: () -> Unit,
    startPadding: Dp = 20.dp,
    endPadding: Dp = 20.dp,
) {
    val shape = rememberSquircleShape(20.dp)

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val bounce = rememberChipBounce(interactionSource)
    val highlightAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.12f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 600f),
        label = "radioCardHighlight",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = endPadding)
            .chipBounce(bounce)
            .clip(shape)
            .background(Color(0xFF1F222B))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onOpen,
            ),
    ) {
        Image(
            painter = painterResource(R.drawable.radio_mode_card_bg),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.White.copy(alpha = highlightAlpha)),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Spacer(Modifier.height(42.dp))
            Image(
                painter = painterResource(R.drawable.ic_listen_moe_wordmark),
                contentDescription = "LISTEN.moe",
                modifier = Modifier.height(26.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "不知道听什么？点击收听 LISTEN.moe 吧",
                color = Color(0xFFF6EADA).copy(alpha = 0.8f),
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
internal fun SearchResults(
    category: Int,
    songs: List<Song>,
    artists: List<SearchArtist>,
    albums: List<SearchAlbum>,
    playlists: List<SearchPlaylist>,
    loading: Boolean,
    listStates: List<androidx.compose.foundation.lazy.LazyListState>,
    topPadding: Dp,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onOpenAlbum: (String, String, String, String) -> Unit,
    onOpenPlaylist: (SearchPlaylist) -> Unit,
    onAddPlaylist: (SearchPlaylist) -> Unit,
    addingPlaylistIds: Set<String>,
    onLoadMoreSongs: () -> Unit,
    loadingMoreSongs: Boolean,
    onLoadMorePlaylists: () -> Unit,
    loadingMorePlaylists: Boolean,
    sourceMissing: Boolean = false,
    searchPluginId: String = "",
) {
    val contentPadding = PaddingValues(
        top = topPadding,
        bottom = secondaryBottomInset(),
    )
    val songState = listStates.getOrNull(0) ?: rememberLazyListState()
    val artistState = listStates.getOrNull(1) ?: rememberLazyListState()
    val albumState = listStates.getOrNull(2) ?: rememberLazyListState()
    val playlistState = listStates.getOrNull(3) ?: rememberLazyListState()
    val emptyModifier = Modifier
        .fillMaxSize()
        .padding(top = (topPadding - SearchTabRowGap).coerceAtLeast(0.dp))
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = loading,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { contentCrossfade() },
            label = "sourceSwitchContent",
        ) { loadingNow ->
            if (loadingNow) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    RefreshIndicator(text = "正在搜索", size = 22.dp, strokeWidth = 2.dp)
                }
            } else when (category) {
            0 -> SongResultList(
                songs = songs,
                loading = loading,
                listState = songState,
                contentPadding = contentPadding,
                onPlaySongs = onPlaySongs,
                onMore = onMore,
                onLoadMore = onLoadMoreSongs,
                loadingMore = loadingMoreSongs,
                emptyText = if (sourceMissing) "请先选择音源" else "没有找到相关歌曲",
                emptyModifier = emptyModifier,
            )

            1 -> if (artists.isEmpty() && !loading) {
                EmptyHint(
                    text = if (sourceMissing) "请先选择音源" else "没有找到相关歌手",
                    modifier = emptyModifier,
                    centered = true,
                    icon = MiuixIcons.Symbol.ContactsCircle.toImageVector(),
                )
            } else {
                LazyColumn(
                    state = artistState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                ) {
                    items(artists, key = { it.id }) { a ->
                        ArtistResultRow(
                            artist = a,
                            pluginId = searchPluginId,
                            onClick = { onOpenArtist(a.name, a.id) },
                        )
                    }
                }
            }

            2 -> if (albums.isEmpty() && !loading) {
                EmptyHint(
                    text = if (sourceMissing) "请先选择音源" else "没有找到相关专辑",
                    modifier = emptyModifier,
                    centered = true,
                    icon = MiuixIcons.Symbol.Album2.toImageVector(),
                )
            } else {
                LazyColumn(
                    state = albumState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                ) {
                    items(albums, key = { it.id }) { al ->
                        AlbumResultRow(
                            album = al,
                            pluginId = searchPluginId,
                            onClick = { onOpenAlbum(al.name, al.artist, al.id, al.mid) },
                        )
                    }
                }
            }

            3 -> if (playlists.isEmpty() && !loading) {
                EmptyHint(
                    text = if (sourceMissing) "请先选择音源" else "没有找到相关歌单",
                    modifier = emptyModifier,
                    centered = true,
                    icon = MiuixIcons.Symbol.Item.toImageVector(),
                )
            } else {
                LazyColumn(
                    state = playlistState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                ) {
                    items(playlists, key = { it.id }) { p ->
                        PlaylistResultRow(
                            playlist = p,
                            adding = p.id in addingPlaylistIds,
                            onClick = { onOpenPlaylist(p) },
                            onAdd = { onAddPlaylist(p) },
                        )
                    }
                    if (loadingMorePlaylists) {
                        item(key = "loadingMorePlaylists") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                RefreshIndicator(text = "正在加载", size = 20.dp, strokeWidth = 2.dp)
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
internal fun SongResultList(
    songs: List<Song>,
    loading: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    contentPadding: PaddingValues,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onLoadMore: () -> Unit,
    loadingMore: Boolean,
    emptyText: String = "没有找到相关歌曲",
    emptyModifier: Modifier = Modifier,
) {
    val columns = songColumns()
    if (songs.isEmpty() && !loading) {
        EmptyHint(
            text = emptyText,
            modifier = emptyModifier,
            centered = true,
            icon = MiuixIcons.Symbol.Music2.toImageVector(),
        )
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            itemsIndexed(songs.chunked(columns), key = { _, group -> group.first().id }) { groupIndex, group ->
                SongPairRow(
                    pair = group,
                    startIndex = groupIndex * columns,
                    columns = columns,

                    cellHorizontalPadding = 0.dp,
                ) { index, song ->
                    TrackRow(
                        song = song,
                        onClick = { onPlaySongs(songs, index) },
                        onMore = { onMore(song) },
                        forceSourceTag = true,
                        contentPadding = if (columns == 2) {
                            PaddingValues(vertical = 8.dp)
                        } else {
                            PaddingValues(start = 16.dp, top = 8.dp, end = 0.dp, bottom = 8.dp)
                        },
                    )
                }
            }
            if (loadingMore) {
                item(key = "loadingMore") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        RefreshIndicator(text = "正在加载", size = 20.dp, strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ArtistResultRow(
    artist: SearchArtist,
    pluginId: String,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val followedArtists by MusicLibrary.followedArtists.collectAsState()
    val isFollowed = followedArtists.any { it.name == artist.name && it.pluginId == pluginId }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .trackRowPressFeedback(
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick,
            )
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetCover(
            url = StreamApi.sizedCover(artist.avatar, CoverSize.SMALL.request).ifBlank { null },
            modifier = Modifier.size(48.dp),
            corner = 100.dp,
            maxSize = CoverSize.SMALL.decode,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                color = scheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (artist.songCount > 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${artist.songCount} 首歌曲",
                    color = scheme.onSurfaceVariantSummary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ArtistFollowAction(
            isFollowed = isFollowed,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                MusicLibrary.toggleFollowedArtist(
                    FollowedArtist(
                        name = artist.name,
                        id = artist.id,
                        pluginId = pluginId,
                        avatar = artist.avatar,
                    ),
                )
            },
        )
    }
}

@Composable
internal fun AlbumResultRow(
    album: SearchAlbum,
    pluginId: String,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val favoriteAlbums by MusicLibrary.favoriteAlbums.collectAsState()
    val isFavorite = favoriteAlbums.any {
        it.matchesAlbum(
            albumId = album.id,
            albumMid = album.mid,
            albumName = album.name,
            albumArtist = album.artist,
            albumPluginId = pluginId,
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .trackRowPressFeedback(
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick,
            )
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetCover(
            url = StreamApi.sizedCover(album.cover, CoverSize.SMALL.request).ifBlank { null },
            modifier = Modifier.size(48.dp),
            corner = 12.dp,
            maxSize = CoverSize.SMALL.decode,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.name,
                color = scheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(album.artist.ifBlank { "未知艺人" })
                    if (album.size > 0) append(" · ${album.size} 首歌曲")
                },
                color = scheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TrackRowTrailingAction(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                MusicLibrary.toggleFavoriteAlbum(
                    FavoriteAlbum(
                        id = album.id,
                        name = album.name,
                        artist = album.artist,
                        cover = album.cover,
                        mid = album.mid,
                        pluginId = pluginId,
                    ),
                )
            },
        ) {
            FavoriteHeartIcon(
                liked = isFavorite,
                contentDescription = if (isFavorite) "取消收藏专辑" else "收藏专辑",
                label = "albumResultFavoriteHeart",
            )
        }
    }
}

@Composable
internal fun PlaylistResultRow(
    playlist: SearchPlaylist,
    adding: Boolean,
    onClick: () -> Unit,
    onAdd: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    var fallbackCover by remember(playlist.id) { mutableStateOf("") }
    LaunchedEffect(playlist.id, playlist.cover) {
        fallbackCover = if (playlist.cover.isBlank()) {
            StreamApi.playlistFirstCover(playlist.id)
        } else {
            ""
        }
    }
    val cover = remember(playlist.cover, fallbackCover) {
        StreamApi.sizedCover(
            playlist.cover.ifBlank { fallbackCover },
            CoverSize.SMALL.request,
        ).ifBlank { null }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .trackRowPressFeedback(
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick,
            )

            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetCover(
            url = cover,
            modifier = Modifier.size(48.dp),
            corner = 12.dp,
            maxSize = CoverSize.SMALL.decode,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                color = scheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(playlist.creator.ifBlank { "网易云音乐" })
                    if (playlist.trackCount > 0) append(" · ${playlist.trackCount} 首")
                },
                color = scheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !adding,
                    onClick = onAdd,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                contentDescription = "添加到歌单",
                modifier = Modifier.size(24.dp).graphicsLayer { alpha = if (adding) 0.35f else 1f },
                colorFilter = ColorFilter.tint(scheme.onSurface),
            )
        }
    }
}

@Composable
private fun RecommendCard(
    song: Song,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val advancedMaterial = LocalAdvancedMaterialEnabled.current

    val bounce = rememberChipBounce(interactionSource)

    val coverUrl = remember(song.cover, song.picId) {
        StreamApi.coverUrl(song, CoverSize.MEDIUM.request).ifBlank { null }
    }
    val highlightAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.12f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 600f),
        label = "recommendCardHighlight",
    )
    Box(
        modifier = modifier
            .width(200.dp)
            .height(280.dp)
            .chipBounce(bounce)
            .squircleClip(20.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        NetCover(
            url = coverUrl,
            modifier = Modifier.fillMaxSize(),
            corner = 0.dp,
            maxSize = CoverSize.MEDIUM.decode,
            pinned = true,
            active = active,
        )
        if (advancedMaterial) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .blur(38.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.58f to Color.Transparent,
                                    0.74f to Color.Black,
                                    1.0f to Color.Black,
                                )
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                NetCover(
                    url = coverUrl,
                    modifier = Modifier.fillMaxSize(),
                    corner = 0.dp,
                    maxSize = CoverSize.MEDIUM.decode,
                    pinned = true,
                    active = active,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.45f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = if (advancedMaterial) 0.40f else 0.62f),
                        )
                    )
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = highlightAlpha)),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
        ) {
            Text(
                text = song.name,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = song.artistText,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlaylistCard(
    item: StreamApi.TrendItem,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    titleSize: TextUnit = 20.sp,
    titleWeight: FontWeight = FontWeight.Bold,
    titleLines: Int = 1,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val advancedMaterial = LocalAdvancedMaterialEnabled.current

    val bounce = rememberChipBounce(interactionSource)

    val coverUrl = remember(item.cover) {
        StreamApi.sizedCover(item.cover, CoverSize.MEDIUM.request).ifBlank { null }
    }
    val highlightAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.12f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 600f),
        label = "playlistCardHighlight",
    )
    Box(
        modifier = modifier
            .chipBounce(bounce)
            .squircleClip(20.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        NetCover(
            url = coverUrl,
            modifier = Modifier.fillMaxSize(),
            corner = 0.dp,
            maxSize = CoverSize.MEDIUM.decode,
            pinned = true,
            placeholder = false,
            active = active,
        )
        if (advancedMaterial) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .blur(38.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.58f to Color.Transparent,
                                    0.74f to Color.Black,
                                    1.0f to Color.Black,
                                )
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                NetCover(
                    url = coverUrl,
                    modifier = Modifier.fillMaxSize(),
                    corner = 0.dp,
                    maxSize = CoverSize.MEDIUM.decode,
                    pinned = true,
                    placeholder = false,
                    active = active,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.45f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = if (advancedMaterial) 0.40f else 0.62f),
                        )
                    )
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = highlightAlpha)),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        ) {
            Text(
                text = item.name,
                color = Color.White,
                fontSize = titleSize,
                fontWeight = titleWeight,
                maxLines = titleLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SearchHistorySection(
    history: List<String>,
    topPadding: Dp,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
    clearing: Boolean = false,
    onClearFinished: () -> Unit = {},
) {
    val headerAlpha = remember { Animatable(1f) }
    val clearAlpha = remember { Animatable(1f) }
    var present by remember { mutableStateOf(history.isNotEmpty() || clearing) }
    LaunchedEffect(history.isEmpty(), clearing) {
        when {
            history.isNotEmpty() -> {
                present = true
                headerAlpha.snapTo(1f)
                if (!clearing) clearAlpha.snapTo(1f)
            }

            clearing -> present = true

            clearAlpha.value <= 0f -> present = false

            else -> {
                headerAlpha.animateTo(0f, tween(200, easing = FastOutSlowInEasing))
                present = false
                headerAlpha.snapTo(1f)
            }
        }
    }
    if (!present) return

    val scheme = MiuixTheme.colorScheme

    val chipBg = scheme.surfaceContainerHigh

    val headerColor = scheme.onSurface
    val hPad = 16.dp
    val headerPad = 16.dp

    var removingKeywords by remember { mutableStateOf(setOf<String>()) }
    val clearScope = rememberCoroutineScope()
    LaunchedEffect(history) {
        if (removingKeywords.isNotEmpty()) {
            removingKeywords = removingKeywords.intersect(history.toSet())
        }
    }

    LaunchedEffect(clearing) {
        if (!clearing) {
            if (history.isNotEmpty()) clearAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        clearAlpha.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
        onClearFinished()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())

            .graphicsLayer { alpha = clearAlpha.value }
            .padding(top = topPadding + 8.dp, bottom = 140.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = headerAlpha.value }
                .padding(horizontal = headerPad),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "搜索历史",
                color = headerColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            val clearInteraction = remember { MutableInteractionSource() }
            Icon(
                imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                contentDescription = "清除搜索历史",
                tint = headerColor,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(
                        interactionSource = clearInteraction,
                        indication = null,
                        enabled = !clearing,
                        onClick = {
                            clearScope.launch {
                                delay(120)
                                onClear()
                            }
                        },
                    ),
            )
        }
        Spacer(Modifier.height(16.dp))
        Box {
            FlowRow(
                modifier = Modifier.padding(horizontal = hPad),
                horizontalArrangement = Arrangement.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                history.forEach { keyword ->
                    key(keyword) {
                        HistoryChip(
                            keyword = keyword,
                            removing = keyword in removingKeywords,
                            chipBg = chipBg,
                            onPick = { onPick(keyword) },
                            onLongClick = {
                                if (keyword !in removingKeywords) {
                                    removingKeywords = removingKeywords + keyword
                                }
                            },
                            onGone = { SearchHistoryStore.remove(keyword) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HistoryChip(
    keyword: String,
    removing: Boolean,
    chipBg: Color,
    onPick: () -> Unit,
    onLongClick: () -> Unit,
    onGone: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme

    val progress = remember { Animatable(0f) }
    LaunchedEffect(removing) {
        if (removing) {
            progress.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
            onGone()
        }
    }

    val p = progress.value
    val interactionSource = remember { MutableInteractionSource() }
    val bounce = rememberChipBounce(interactionSource)

    Box {
        Row(
            modifier = Modifier.graphicsLayer { alpha = 1f - p },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .graphicsLayer {
                        val s = bounce.scale.value * (1f - p)
                        scaleX = s
                        scaleY = s
                    }
                    .clip(RoundedCornerShape(20.dp))
                    .background(chipBg)
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { if (!removing) onPick() },
                        onLongClick = { if (!removing) onLongClick() },
                    )
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = keyword,
                    color = scheme.onSurface,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(10.dp))
        }
    }
}
