package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.ui.basic.chipBounce
import moe.megurine.music.ui.basic.rememberChipBounce
import moe.megurine.music.ui.components.EmptyStateOverlay
import moe.megurine.music.ui.components.RefreshIndicator
import moe.megurine.music.ui.utils.PlayBarTopReserve
import moe.megurine.music.ui.utils.artistAlbumColumns
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.InsuranceFinance
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import moe.megurine.music.music.api.StreamApi.RankingItem

@Composable
fun RankingScreen(
    onOpenBoard: (RankingItem) -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    bottomInset: Dp = 0.dp,
    active: Boolean = true,
    scrollBehavior: ScrollBehavior? = null,
    contentStartInset: Dp = 0.dp,
    contentEndInset: Dp = 0.dp,
) {
    val appActions = LocalAppActions.current
    val plugins by MusicFreePluginStore.plugins.collectAsStateWithLifecycle()
    val primaryId = remember(plugins) {
        plugins.filter { it.enabled }.minByOrNull { it.order }?.id.orEmpty()
    }

    var items by remember { mutableStateOf<List<RankingItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(primaryId, active) {
        if (!active) return@LaunchedEffect
        loading = items.isEmpty()
        val boards = runCatching { appActions.stream.rankingBoards() }.getOrDefault(emptyList())
        items = boards
        loading = false
    }

    Box(modifier = modifier.fillMaxSize()) {
        val columns = artistAlbumColumns()

        val contentPadding = PaddingValues(
            start = 20.dp + contentStartInset,
            end = 20.dp + contentEndInset,
            top = topInset + 12.dp,
            bottom = PlayBarTopReserve + 24.dp,
        )

        when {
            loading && items.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = contentStartInset,
                        end = contentEndInset,
                        top = topInset,
                        bottom = bottomInset + 12.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                RefreshIndicator(text = "正在获取榜单")
            }

            items.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = contentStartInset,
                        end = contentEndInset,
                        top = topInset,
                        bottom = bottomInset + 12.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStateOverlay(
                    icon = MiuixIcons.Symbol.InsuranceFinance.toImageVector(),
                    text = "暂无榜单",
                )
            }

            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical(onOffsetChanged = { offset ->
                        scrollBehavior?.state?.overscrollOffset = offset
                    })
                    .then(scrollBehavior?.let { Modifier.nestedScroll(it.nestedScrollConnection) } ?: Modifier)
                    .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    RankingCard(
                        item = item,
                        active = active,
                        modifier = Modifier.animateItem(),
                        onClick = { onOpenBoard(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RankingCard(
    item: RankingItem,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appActions2 = LocalAppActions.current
    val scheme = MiuixTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val bounce = rememberChipBounce(interactionSource)
    val cover = remember(item.cover) {
        appActions2.stream.sizedCover(item.cover, CoverSize.MEDIUM.request).ifBlank { null }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .chipBounce(bounce)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        NetCover(
            url = cover,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            corner = 18.dp,
            maxSize = CoverSize.MEDIUM.decode,
            contentDescription = item.name,
            active = active,
            placeholder = false,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.name,
            modifier = Modifier.padding(horizontal = 6.dp),
            color = scheme.onSurface,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
