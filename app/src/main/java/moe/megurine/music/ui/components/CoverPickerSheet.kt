package moe.megurine.music.ui.components
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.music.CoverOverrideStore
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.PlaybackController
import moe.megurine.music.music.Song
import moe.megurine.music.music.StreamApi
import moe.megurine.music.ui.screens.LibraryEmptyState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.OverseasMusic
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val CoverPickerRowHeight = 60.dp
private val CoverPickerLoadingHeight = 220.dp
private val CoverPickerEmptyHeight = 120.dp

@Composable
fun CoverPickerSheet(
    song: Song?,
    visible: Boolean,
    onDismiss: () -> Unit,
) {
    var lastSong by remember { mutableStateOf<Song?>(null) }
    if (song != null) lastSong = song
    val target = lastSong ?: return
    val haptic = LocalHapticFeedback.current
    val scheme = MiuixTheme.colorScheme
    val listState = rememberLazyListState()
    var candidates by remember(target.id) { mutableStateOf<List<StreamApi.CoverCandidate>>(emptyList()) }
    var loading by remember(target.id) { mutableStateOf(true) }

    LaunchedEffect(target.id, visible) {
        if (!visible) return@LaunchedEffect
        loading = true
        val found = withContext(Dispatchers.IO) {
            runCatching { StreamApi.findCoverCandidates(target) }.getOrDefault(emptyList())
        }
        candidates = found
        loading = false
    }

    HyperSheet(
        visible = visible && song != null,
        onDismiss = onDismiss,
        title = "选择封面",
        progressiveBlur = true,
        startAction = {
            TopBarGlassAction(
                symbol = MiuixIcons.Symbol.Close1,
                description = "关闭",
                onClick = onDismiss,
                modifier = Modifier.padding(start = 12.dp),
            )
        },
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val listMax = if (maxHeight.value.isFinite()) {
                (maxHeight - 12.dp).coerceAtLeast(180.dp)
            } else {
                420.dp
            }
            val targetHeight = when {
                loading -> CoverPickerLoadingHeight
                candidates.isEmpty() -> CoverPickerEmptyHeight
                else -> (CoverPickerRowHeight * candidates.size + 16.dp).coerceAtMost(listMax)
            }
            val contentHeight by animateDpAsState(
                targetValue = targetHeight,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                label = "coverPickerHeight",
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(contentHeight),
                ) {
                    when {
                        loading -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            RefreshIndicator(text = "正在搜索封面")
                        }
                        candidates.isEmpty() -> LibraryEmptyState(
                            icon = MiuixIcons.Symbol.OverseasMusic.toImageVector(),
                            text = "没有可选封面",
                            modifier = Modifier.fillMaxSize(),
                        )
                        else -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(20.dp))
                                .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha)),
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = 8.dp),
                            ) {
                                itemsIndexed(candidates) { _, candidate ->
                                    val raw = candidate.song.cover
                                    val display = StreamApi.coverUrl(candidate.song, CoverSize.SMALL.request)
                                        .ifBlank { raw }
                                        .ifBlank { null }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                            ) {
                                                val chosen = StreamApi.coverUrl(candidate.song, CoverSize.LARGE.request)
                                                    .ifBlank { raw }
                                                if (chosen.isBlank()) return@clickable
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                CoverOverrideStore.put(target, chosen)
                                                PlaybackController.refreshArtwork(target)
                                                onDismiss()
                                            }
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (display != null) {
                                            NetCover(
                                                url = display,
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
                                                text = candidate.song.name,
                                                color = scheme.onSurface,
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${candidate.song.artistText} - ${candidate.song.albumText}",
                                                color = scheme.onSurfaceVariantSummary,
                                                fontSize = 13.sp,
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
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
