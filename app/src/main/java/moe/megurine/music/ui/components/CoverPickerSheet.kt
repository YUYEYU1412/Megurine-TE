package moe.megurine.music.ui.components
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.music.store.CoverLoader
import moe.megurine.music.music.store.CoverOverrideStore
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.music.Song
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.music.api.StreamApi.CoverCandidate

@Composable
fun CoverPickerSheet(
    song: Song?,
    visible: Boolean,
    onDismiss: () -> Unit,
) {
    val appActions = LocalAppActions.current
    var lastSong by remember { mutableStateOf<Song?>(null) }
    if (song != null) lastSong = song
    val target = lastSong ?: return
    val haptic = LocalHapticFeedback.current
    val scheme = MiuixTheme.colorScheme
    val state = remember { PickerSheetState(PickerSheetPhase.Loading("正在搜索封面")) }
    var candidates by remember(target.id) { mutableStateOf<List<CoverCandidate>>(emptyList()) }
    val resolutions = remember(target.id) { mutableStateMapOf<String, String>() }

    LaunchedEffect(target.id, visible) {
        if (!visible) return@LaunchedEffect
        state.loading("正在搜索封面")
        val found = withContext(Dispatchers.IO) {
            runCatching { appActions.stream.findCoverCandidates(target) }.getOrDefault(emptyList())
        }
        candidates = found
        state.submit(found, MiuixIcons.Symbol.Music2.toImageVector(), "没有可选封面")
        found.forEach { candidate ->
            val raw = candidate.song.cover
            val chosen = appActions.stream.coverUrl(candidate.song, CoverSize.LARGE.request).ifBlank { raw }
            if (chosen.isNotBlank()) {
                launch {
                    val bounds = runCatching { CoverLoader.resolution(chosen) }.getOrNull() ?: return@launch
                    resolutions[chosen] = "${bounds.first}×${bounds.second}"
                }
            }
        }
    }

    PickerSheet(
        visible = visible && song != null,
        title = "选择封面",
        onDismiss = onDismiss,
        state = state,
    ) {
        candidates.forEach { candidate ->
            val raw = candidate.song.cover
            val display = appActions.stream.coverUrl(candidate.song, CoverSize.SMALL.request)
                .ifBlank { raw }
                .ifBlank { null }
            val chosen = appActions.stream.coverUrl(candidate.song, CoverSize.LARGE.request)
                .ifBlank { raw }
            val resolution = resolutions[chosen]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        if (chosen.isBlank()) return@clickable
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        CoverOverrideStore.put(target, chosen)
                        appActions.playback.refreshArtwork(target)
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
                if (!resolution.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = resolution,
                        color = scheme.onSurfaceVariantSummary,
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
