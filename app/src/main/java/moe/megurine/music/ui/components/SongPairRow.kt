package moe.megurine.music.ui.components
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val SongListStartInset = 16.dp
private val SongListEndInset = 0.dp

internal val LocalSongCellSelectionBleedStart = compositionLocalOf { 0.dp }

@Composable
fun <T> SongPairRow(
    pair: List<T>,
    startIndex: Int,
    columns: Int,
    modifier: Modifier = Modifier,
    gap: Dp = 12.dp,
    cellHorizontalPadding: Dp = 0.dp,
    edgeInsetEnabled: Boolean = true,
    content: @Composable (index: Int, item: T) -> Unit,
) {
    val edgeInset = if (edgeInsetEnabled && columns >= 2) {
        Modifier
            .padding(
                start = (SongListStartInset - cellHorizontalPadding).coerceAtLeast(0.dp),
                end = (SongListEndInset - cellHorizontalPadding).coerceAtLeast(0.dp),
            )
    } else {
        Modifier
    }
    Row(
        modifier = modifier.then(edgeInset).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        repeat(columns) { col ->
            val bleedStart = when {
                !edgeInsetEnabled || columns < 2 -> 0.dp
                col == 0 -> SongListStartInset
                else -> gap
            }
            CompositionLocalProvider(
                LocalSongCellSelectionBleedStart provides bleedStart,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    pair.getOrNull(col)?.let { item -> content(startIndex + col, item) }
                }
            }
        }
    }
}
