package moe.megurine.music.ui.components
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.music.Song
import moe.megurine.music.music.SongComment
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
    val appActions = LocalAppActions.current
    var lastSong by remember { mutableStateOf<Song?>(null) }
    if (song != null) lastSong = song
    val target = lastSong
    val visible = song != null && target != null
    val scheme = MiuixTheme.colorScheme
    val scrollState = rememberScrollState()
    val state = remember { PickerSheetState(PickerSheetPhase.Loading("正在加载评论")) }
    var comments by remember { mutableStateOf<List<SongComment>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var endReached by remember { mutableStateOf(false) }
    val key = target?.let { appActions.stream.commentKey(it) }

    LaunchedEffect(key, visible) {
        if (!visible) return@LaunchedEffect
        loading = true
        state.loading("正在加载评论")
        comments = emptyList()
        endReached = false
        page = 1
        val result = appActions.stream.comments(target, 1)
        comments = result.comments
        page = 2
        endReached = result.endReached || comments.size >= MAX_COMMENTS
        loading = false
        state.submit(comments, MiuixIcons.Symbol.Messages.toImageVector(), "没有评论")
        scrollState.scrollTo(0)
    }

    val nearBottomThreshold = with(LocalDensity.current) { 240.dp.roundToPx() }
    val nearBottom by remember(scrollState, nearBottomThreshold) {
        derivedStateOf { scrollState.isNearBottom(nearBottomThreshold) }
    }
    LaunchedEffect(nearBottom, comments.size, visible) {
        val current = target ?: return@LaunchedEffect
        if (!visible || !nearBottom || loading || loadingMore || endReached || comments.isEmpty()) {
            return@LaunchedEffect
        }
        loadingMore = true
        try {
            val result = appActions.stream.comments(current, page)
            comments = (comments + result.comments).distinctBy { commentKey(it) }
            page += 1
            endReached = result.endReached || comments.size >= MAX_COMMENTS
            state.content()
        } finally {
            loadingMore = false
        }
    }

    PickerSheet(
        visible = visible,
        title = "评论",
        onDismiss = onDismiss,
        backdrop = backdrop,
        state = state,
        scrollState = scrollState,
        contentPadding = PaddingValues(vertical = 8.dp),
        footer = if (!endReached) {
            {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .padding(top = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    InfiniteProgressIndicator(
                        color = scheme.onSurfaceSecondary,
                        size = 20.dp,
                    )
                }
            }
        } else {
            null
        },
    ) {
        comments.forEach { comment ->
            CommentRow(comment)
            Spacer(Modifier.height(18.dp))
        }
    }
}

private fun ScrollState.isNearBottom(threshold: Int): Boolean {
    if (maxValue <= 0) return true
    return value >= maxValue - threshold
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
