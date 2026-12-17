package moe.megurine.music.ui.components
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.music.Song
import moe.megurine.music.music.SongComment
import moe.megurine.music.music.StreamApi
import moe.megurine.music.ui.components.verticalEdgeFade
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val MAX_COMMENTS = 2000

@Composable
fun CommentsSheet(
    song: Song?,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
) {
    var lastSong by remember { mutableStateOf<Song?>(null) }
    if (song != null) lastSong = song
    val target = lastSong
    HyperSheet(
        visible = song != null && target != null,
        onDismiss = onDismiss,
        backdrop = backdrop,
    ) {
        if (target != null) {
            CommentsContent(song = target)
        }
    }
}

@Composable
fun CommentsContent(song: Song) {
    val scheme = MiuixTheme.colorScheme
    var comments by remember { mutableStateOf<List<SongComment>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var endReached by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    suspend fun loadMore() {
        if (loading || loadingMore || endReached || comments.isEmpty()) return
        loadingMore = true
        try {
            val result = StreamApi.comments(song, page)
            comments = (comments + result.comments).distinctBy { commentKey(it) }
            page += 1
            endReached = result.endReached || comments.size >= MAX_COMMENTS
        } finally {
            loadingMore = false
        }
    }

    val key = StreamApi.commentKey(song)
    LaunchedEffect(key) {
        loading = true
        comments = emptyList()
        endReached = false
        page = 1
        val result = StreamApi.comments(song, 1)
        comments = result.comments
        page = 2
        endReached = result.endReached
        loading = false
        listState.scrollToItem(0)
    }

    val nearBottom by remember { derivedStateOf { listState.isNearBottom() } }
    LaunchedEffect(nearBottom, comments.size) {
        if (!nearBottom) return@LaunchedEffect
        loadMore()
    }

    val state = when {
        loading -> 0
        comments.isEmpty() -> 1
        else -> 2
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val bottomInset = LocalSheetContentBottomInset.current
    val listMax = if (maxHeight.value.isFinite()) {
        (maxHeight - 58.dp - bottomInset).coerceAtLeast(150.dp)
    } else {
        460.dp
    }
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = bottomInset)) {
        Box(modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp)) {
            Text(
                text = "评论",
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
                .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha), RoundedCornerShape(20.dp)),
        ) {
        AnimatedContent(
            targetState = state,
            transitionSpec = {
                ContentTransform(
                    targetContentEnter = fadeIn(animationSpec = tween(220)),
                    initialContentExit = fadeOut(animationSpec = tween(140)),
                    sizeTransform = SizeTransform(
                        clip = true,
                        sizeAnimationSpec = { _, _ -> tween(280, easing = FastOutSlowInEasing) },
                    ),
                )
            },
            label = "commentsState",
        ) { uiState ->
            when (uiState) {
                0 -> Box(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    RefreshIndicator(text = "正在加载评论")
                }
                1 -> Box(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = MiuixIcons.Symbol.Messages.toImageVector(),
                        text = "没有评论",
                    )
                }

                else -> LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = listMax)
                            .verticalEdgeFade(22.dp),
                        contentPadding = PaddingValues(vertical = 10.dp),
                    ) {
                        items(comments, key = { commentKey(it) }) { comment ->
                            CommentRow(comment)
                            Spacer(Modifier.height(18.dp))
                        }
                        if (!endReached) {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(36.dp).padding(top = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (endReached) {
                                        Text(
                                            text = "没有更多评论",
                                            color = scheme.onSurfaceVariantSummary,
                                            style = MiuixTheme.textStyles.footnote1,
                                        )
                                    } else {
                                        InfiniteProgressIndicator(
                                            color = scheme.onSurfaceSecondary,
                                            size = 20.dp,
                                        )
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

private fun LazyListState.isNearBottom(threshold: Int = 4): Boolean {
    if (!isScrollInProgress && firstVisibleItemIndex == 0 && layoutInfo.totalItemsCount <= threshold) {
        return true
    }
    val layout = layoutInfo
    val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
    return lastVisible >= layout.totalItemsCount - threshold
}

private fun commentKey(c: SongComment): String =
    if (c.commentId != 0L) "id:${c.commentId}" else "${c.userName}|${c.content}|${c.timeMs}"

@Composable
private fun CommentRow(comment: SongComment) {
    val scheme = MiuixTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = comment.userName,
                color = scheme.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.footnote1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (comment.location.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = comment.location,
                    color = scheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1,
                    maxLines = 1,
                )
            }
            if (comment.dateText.isNotBlank()) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = comment.dateText,
                    color = scheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = comment.content,
            color = scheme.onSurface,
            fontSize = 16.sp,
            lineHeight = 25.sp,
        )
    }
}
