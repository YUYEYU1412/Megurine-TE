package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.FollowedArtist
import moe.megurine.music.music.store.FollowedArtistAvatarCache
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.ProfileSection
import moe.megurine.music.ui.basic.chipBounce
import moe.megurine.music.ui.basic.rememberChipBounce
import moe.megurine.music.ui.components.CardInfoAction
import moe.megurine.music.ui.components.CardInfoSection
import moe.megurine.music.ui.components.EmptyState
import moe.megurine.music.ui.components.SectionHeading
import moe.megurine.music.ui.components.SectionHeadingBottomPadding
import moe.megurine.music.ui.components.SectionHeadingTopPadding
import moe.megurine.music.ui.components.SectionSpacing
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import moe.megurine.music.ui.utils.artistAlbumColumns
import moe.megurine.music.ui.utils.playlistColumns
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.MyServices
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollHorizontal
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val ProfilePlayBarReserve = 133.dp

@Composable
fun ProfileScreen(
    onOpenFavorites: () -> Unit,
    onOpenAlbum: (FavoriteAlbum) -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onOpenArtist: (FollowedArtist) -> Unit,
    onOpenFollowedArtists: () -> Unit,
    onImportPlaylist: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onOpenCustomLayout: () -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    scrollBehavior: ScrollBehavior? = null,
    contentStartInset: Dp = 0.dp,
    contentEndInset: Dp = 0.dp,
    active: Boolean = true,
) {
    val appActions = LocalAppActions.current
    val favorites by appActions.library.favorites.collectAsStateWithLifecycle()
    val favoriteAlbums by appActions.library.favoriteAlbums.collectAsStateWithLifecycle()
    val playlists by appActions.library.playlists.collectAsStateWithLifecycle()
    val followedArtists by appActions.library.followedArtists.collectAsStateWithLifecycle()
    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    val visibleSections = remember(settings.profileLayout) {
        settings.profileLayout.filter { it.visible }
    }

    val recentPlaylists = remember(playlists) {
        playlists.sortedByDescending { it.createdAt }.take(12)
    }
    val profileFollowedArtists = remember(followedArtists) {
        followedArtists.asReversed().take(15)
    }
    val playlistCols = playlistColumns()

    val favoriteCovers = remember(favorites) {
        favorites.take(3).mapNotNull {
            appActions.stream.coverUrl(it, CoverSize.SMALL.request).ifBlank { null }
        }
    }

    val titlePad = 26.dp
    val cardPad = 16.dp
    val titleStart = titlePad + contentStartInset
    val titleEnd = titlePad + contentEndInset
    val cardStart = cardPad + contentStartInset
    val cardEnd = cardPad + contentEndInset
    val configuration = LocalConfiguration.current
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp
    val customButtonWidth = configuration.screenWidthDp.dp / 3

    val cardShape = rememberSquircleShape(20.dp)
    val buttonShape = rememberSquircleShape(ButtonDefaults.CornerRadius)
    val cardColors = cardGlassColors()

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        if (visibleSections.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = cardStart,
                        end = cardEnd,
                        top = topInset + 4.dp,
                        bottom = ProfilePlayBarReserve + 24.dp,
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "所有内容已隐藏",
                            color = MiuixTheme.colorScheme.onSurfaceSecondary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "您已隐藏所有内容，可在下方“自定义”中开启显示",
                            color = MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.7f),
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                ProfileCustomLayoutButton(
                    onClick = onOpenCustomLayout,
                    landscape = landscape,
                            width = customButtonWidth,
                            shape = buttonShape,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()

                    .overScrollVertical(onOffsetChanged = { offset ->
                        scrollBehavior?.state?.overscrollOffset = offset
                    })
                    .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove)
                    .then(
                        scrollBehavior?.let {
                            Modifier.nestedScroll(it.nestedScrollConnection)
                        } ?: Modifier,
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(
                        top = topInset + 4.dp,
                        bottom = ProfilePlayBarReserve + 24.dp,
                    ),
            ) {
            visibleSections.forEachIndexed { index, entry ->
                if (index > 0) Spacer(Modifier.height(SectionSpacing))
                key(entry.section) {
                when (entry.section) {
                    ProfileSection.Albums -> {
                        SectionHeading(
                            text = "专辑库",
                            startPadding = titleStart,
                            endPadding = titleEnd,
                        )
                        AlbumLibrary(
                            albums = favoriteAlbums,
                            onOpenAlbum = onOpenAlbum,
                            active = active,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = cardStart, end = cardEnd),
                        )
                    }

                    ProfileSection.Favorites -> {
                        SectionHeading(
                            text = "收藏",
                            startPadding = titleStart,
                            endPadding = titleEnd,
                        )
                        Card(
                            cornerRadius = 20.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = cardStart, end = cardEnd)
                                .cardGlass(cardShape),

                            insideMargin = PaddingValues(0.dp),
                            colors = cardColors,
                        ) {
                            ProfileFavoritesCard(
                                hasSongs = favorites.isNotEmpty(),
                                count = favorites.size,
                                covers = favoriteCovers,
                                onOpen = onOpenFavorites,
                            )
                        }
                    }

                    ProfileSection.Playlists -> {
                        ProfilePlaylistsHeading(
                            startPadding = titleStart,
                            endPadding = titleEnd,
                            onClick = onOpenPlaylists,
                        )
                        if (recentPlaylists.isEmpty()) {
                            Card(
                                cornerRadius = 20.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = cardStart, end = cardEnd)
                                    .cardGlass(cardShape),

                                insideMargin = PaddingValues(0.dp),
                                colors = cardColors,
                            ) {
                                CardInfoSection(
                                    icon = MiuixIcons.Symbol.Item.toImageVector(),
                                    title = "还没有歌单",
                                    subtitle = "可导入从QQ音乐/网易云音乐/酷狗音乐等平台分享的歌单，也可以手动创建",
                                    actions = listOf(
                                        CardInfoAction(label = "导入歌单", onClick = onImportPlaylist),
                                        CardInfoAction(label = "手动创建", onClick = onCreatePlaylist),
                                    ),
                                )
                            }
                        } else {
                            recentPlaylists.chunked(playlistCols).forEachIndexed { rowIndex, rowItems ->
                                if (rowIndex > 0) Spacer(Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = cardStart, end = cardEnd),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    rowItems.forEach { playlist ->
                                        PlaylistCard(
                                            playlist = playlist,
                                            selected = false,
                                            selectionMode = false,
                                            onClick = { onOpenPlaylist(playlist) },
                                            onLongPress = null,
                                            dragModifier = Modifier.weight(1f),
                                        )
                                    }

                                    repeat(playlistCols - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    ProfileSection.FollowedArtists -> {
                        ProfileFollowedArtistsHeading(
                            startPadding = titleStart,
                            endPadding = titleEnd,
                            onClick = onOpenFollowedArtists,
                        )
                        if (followedArtists.isEmpty()) {
                            Card(
                                cornerRadius = 20.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = cardStart, end = cardEnd)
                                    .cardGlass(cardShape),

                                insideMargin = PaddingValues(0.dp),
                                colors = cardColors,
                            ) {
                                CardInfoSection(
                                    icon = MiuixIcons.Symbol.ContactsCircle.toImageVector(),
                                    title = "还没有关注歌手",
                                    subtitle = "你喜欢的歌手将显示在这里",
                                )
                            }
                        } else {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .overScrollHorizontal(),
                                contentPadding = PaddingValues(start = cardStart, end = cardEnd),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(
                                    profileFollowedArtists,
                                    key = { index, artist ->
                                        "${artist.pluginId}\u0000${artist.name}\u0000${artist.id}\u0000$index"
                                    },
                                ) { _, artist ->
                                    ProfileFollowedArtistItem(
                                        artist = artist,
                                        onClick = { onOpenArtist(artist) },
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }

            Spacer(Modifier.height(SectionSpacing))

            ProfileCustomLayoutButton(
                onClick = onOpenCustomLayout,
                landscape = landscape,
                width = customButtonWidth,
                shape = buttonShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (landscape) contentStartInset else cardStart,
                        end = if (landscape) contentEndInset else cardEnd,
                    ),
            )
            }
        }
    }
}

@Composable
private fun ProfileCustomLayoutButton(
    onClick: () -> Unit,
    landscape: Boolean,
    width: Dp,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val buttonColors = ButtonDefaults.buttonColors(
        color = Color.Transparent,
        contentColor = MiuixTheme.colorScheme.onSecondaryVariant,
    )
    if (landscape) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            Button(
                onClick = onClick,
                modifier = Modifier
                    .width(width)
                    .cardGlass(shape, baseColor = MiuixTheme.colorScheme.secondaryVariant),
                colors = buttonColors,
            ) {
                Text(text = "自定义")
            }
        }
    } else {
        Button(
            onClick = onClick,
            modifier = modifier.cardGlass(shape, baseColor = MiuixTheme.colorScheme.secondaryVariant),
            colors = buttonColors,
        ) {
            Text(text = "自定义")
        }
    }
}

@Composable
private fun ProfileFollowedArtistItem(
    artist: FollowedArtist,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val bounce = rememberChipBounce(interaction)
    val context = LocalContext.current
    var avatarPath by remember(artist) { mutableStateOf(FollowedArtistAvatarCache.path(context, artist)) }
    LaunchedEffect(artist) {
        FollowedArtistAvatarCache.ensure(context, artist)
        avatarPath = FollowedArtistAvatarCache.path(context, artist)
    }
    Column(
        modifier = Modifier
            .width(76.dp)
            .chipBounce(bounce)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NetCover(
            url = avatarPath ?: artist.avatar.ifBlank { null },
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape),
            corner = 100.dp,
            maxSize = CoverSize.SMALL.decode,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = artist.name,
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ProfileFollowedArtistsHeading(
    startPadding: Dp,
    endPadding: Dp,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(
                start = startPadding,
                end = endPadding,
                top = SectionHeadingTopPadding,
                bottom = SectionHeadingBottomPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "关注歌手",
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
            contentDescription = "查看关注的歌手",
            modifier = Modifier.size(18.dp),
            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
        )
    }
}

@Composable
fun FollowedArtistsScreen(
    onOpenArtist: (FollowedArtist) -> Unit,
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    val appActions2 = LocalAppActions.current
    val followedArtists by appActions2.library.followedArtists.collectAsStateWithLifecycle()
    val artists = remember(followedArtists) { followedArtists.asReversed() }
    val columns = artistAlbumColumns()

    DetailPage(
        title = "关注歌手",
        onBack = onBack,
        backdrop = backdrop,
        header = {},
        body = { topInset, scrollBehavior ->
            if (artists.isEmpty()) {
                EmptyState(
                    icon = MiuixIcons.Symbol.ContactsCircle.toImageVector(),
                    text = "暂无关注歌手",
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier
                        .fillMaxSize()
                        .overScrollVertical(onOffsetChanged = { offset ->
                            scrollBehavior.state.overscrollOffset = offset
                        })
                        .nestedScroll(scrollBehavior.nestedScrollConnection)
                        .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = topInset,
                        bottom = secondaryBottomInset(),
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(artists, key = { "${it.pluginId}\u0000${it.name}\u0000${it.id}" }) { artist ->
                        FollowedArtistGridItem(
                            artist = artist,
                            onClick = { onOpenArtist(artist) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun FollowedArtistGridItem(
    artist: FollowedArtist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bounce = rememberChipBounce(interactionSource)
    val context = LocalContext.current
    var avatarPath by remember(artist) { mutableStateOf(FollowedArtistAvatarCache.path(context, artist)) }
    LaunchedEffect(artist) {
        FollowedArtistAvatarCache.ensure(context, artist)
        avatarPath = FollowedArtistAvatarCache.path(context, artist)
    }
    Column(
        modifier = modifier
            .chipBounce(bounce)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NetCover(
            url = avatarPath ?: artist.avatar.ifBlank { null },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(CircleShape),
            corner = 100.dp,
            maxSize = CoverSize.MEDIUM.decode,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = artist.name,
            modifier = Modifier.fillMaxWidth(),
            color = MiuixTheme.colorScheme.onSurface,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ProfilePlaylistsHeading(
    startPadding: Dp,
    endPadding: Dp,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(
                start = startPadding,
                end = endPadding,
                top = SectionHeadingTopPadding,
                bottom = SectionHeadingBottomPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "歌单",
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
            contentDescription = "查看歌单",
            modifier = Modifier.size(18.dp),
            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
        )
    }
}

@Composable
private fun ProfileFavoritesCard(
    hasSongs: Boolean,
    count: Int,
    covers: List<String>,
    onOpen: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val bounce = rememberChipBounce(interaction)

    CardInfoSection(
        icon = MiuixIcons.Symbol.MyServices.toImageVector(),
        title = if (hasSongs) "共${count}首收藏歌曲" else "还没有收藏歌曲",
        subtitle = if (hasSongs) "点击管理收藏的歌曲" else "快收藏几首喜欢的歌曲吧",
        modifier = Modifier.chipBounce(bounce),
        trailing = {
            if (covers.isNotEmpty()) ProfileFavoritesCoverStack(covers)
        },
        actions = listOf(
            CardInfoAction(label = "查看收藏", enabled = hasSongs, onClick = onOpen),
        ),
    )
}

@Composable
private fun ProfileFavoritesCoverStack(covers: List<String>) {
    if (covers.isEmpty()) return

    val specs = listOf(
        Triple(42.dp, 52.dp, 0.dp),
        Triple(35.dp, 43.dp, 14.dp),
        Triple(27.dp, 35.dp, 11.dp),
    ).take(covers.size)

    val offsets = specs.indices.map { i ->
        var x = 0.dp
        for (k in 1..i) x += specs[k - 1].first - specs[k].first + specs[k].third
        x
    }
    val totalWidth = offsets.last() + specs.last().first
    val totalHeight = specs.maxOf { it.second }

    Box(modifier = Modifier.width(totalWidth).height(totalHeight)) {
        for (i in specs.indices.reversed()) {
            val (w, h, _) = specs[i]
            ProfileStackCover(
                url = covers.getOrNull(i),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = offsets[i])
                    .size(w, h),
            )
        }
    }
}

@Composable
private fun ProfileStackCover(url: String?, modifier: Modifier) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(MiuixTheme.colorScheme.surfaceContainer),
    ) {
        if (!url.isNullOrBlank()) {
            NetCover(
                url = url,
                modifier = Modifier.fillMaxSize(),
                corner = 8.dp,
                maxSize = CoverSize.SMALL.decode,
            )
        }
    }
}
