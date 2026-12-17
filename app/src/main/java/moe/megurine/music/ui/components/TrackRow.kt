package moe.megurine.music.ui.components
import androidx.compose.foundation.Image
import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.music.CoverOverrideStore
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.MusicFreePlatforms
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.PlaybackController
import moe.megurine.music.music.Song
import moe.megurine.music.music.StreamApi
import moe.megurine.music.ui.effects.miuix.CardGlassStyle
import moe.megurine.music.ui.effects.miuix.LocalCardGlassStyle
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.utils.rememberSetting
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val TrackCoverSize = 48.dp

internal val TrackTrailingSlot = 40.dp

internal val LocalTrackNumberBadgeColors = staticCompositionLocalOf<Colors?> { null }

internal val LocalTrackNumberBadgeStyle = staticCompositionLocalOf<State<CardGlassStyle>?> { null }

@Composable
internal fun TrackRowTrailingAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(TrackTrailingSlot)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = contentAlignment,
    ) {
        content()
    }
}

internal val SourceColorNetease = Color(0xFFE53935)
internal val SourceColorCloud = Color(0xFF2196F3)
internal val SourceColorLocal = Color(0xFF21BA6A)

@Composable
internal fun Modifier.trackRowPressFeedback(
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    indication: Indication? = LocalIndication.current,
): Modifier = this.combinedClickable(
    interactionSource = interactionSource,
    indication = indication,
    onClick = onClick,
    onLongClick = onLongClick,
)

fun formatTime(ms: Long): String {
    if (ms <= 0) return "--:--"
    val total = ms / 1000
    return "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
}

@Composable
fun TrackRow(
    song: Song,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    showCover: Boolean = true,
    highlight: Boolean = false,
    highlightCurrentSong: Boolean = false,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, top = 8.dp, end = 0.dp, bottom = 8.dp),
    moreAlignEnd: Boolean = false,
    showLocalBadge: Boolean = true,
    showCloudBadge: Boolean = true,
    showSourceTag: Boolean = true,

    forceSourceTag: Boolean = false,
    showAlbum: Boolean = true,
    trackNumber: Int? = null,

    showMoreButton: Boolean = true,

    showTrackDuration: Boolean = true,
) {
    val scheme = MiuixTheme.colorScheme

    val hideSongDuration = rememberSetting { it.hideSongDuration }
    val showSourceTags = rememberSetting { it.showSourceTags } || forceSourceTag

    val playbackState = PlaybackController.state.collectAsState()
    val playingSongId by remember { derivedStateOf { playbackState.value.song?.id } }
    val isCurrentSong = highlightCurrentSong && playingSongId != null && playingSongId == song.id

    val coverStamp = CoverOverrideStore.revision.intValue
    val coverUrl = remember(song, coverStamp) {
        StreamApi.coverUrl(song, CoverSize.SMALL.request).ifBlank { null }
    }

    val selectionBleedStart = LocalSongCellSelectionBleedStart.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val showDuration = showTrackDuration && !hideSongDuration && !song.isCloud

    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawWithContent {
                if (selected || pressed) {
                    val bleed = selectionBleedStart.toPx()
                    drawRect(
                        color = scheme.onSurface.copy(alpha = 0.10f),
                        topLeft = Offset(-bleed, 0f),
                        size = Size(size.width + bleed, size.height),
                    )
                }
                drawContent()
            }
            .trackRowPressFeedback(
                interactionSource = interactionSource,
                onClick = onClick,
                onLongClick = onLongPress,
                indication = null,
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showCover) {
                NetCover(
                    url = coverUrl,
                    modifier = Modifier.size(TrackCoverSize),
                    corner = TrackCoverSize / 2,
                    contentDescription = song.name,
                    maxSize = CoverSize.SMALL.decode,
                )
            } else if (trackNumber != null) {
                TrackNumberBadge(number = trackNumber)
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = song.name,
                    color = if (highlight || isCurrentSong) scheme.primary else scheme.onSurface,
                    style = MiuixTheme.textStyles.headline2,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (showSourceTags && showSourceTag && (song.isMusicFree || song.isAutoSource)) {
                        song.platformLabel.takeIf { it.isNotBlank() }?.let { label ->
                            SourceBadge(
                                text = label,
                                container = Color(MusicFreePlatforms.brandColorArgb(song.platformKey)),
                            )
                        }
                    } else if (song.isCloud && showCloudBadge) {
                        SourceBadge(text = "云端", container = SourceColorCloud)
                    } else if (showLocalBadge && song.isLocal) {
                        SourceBadge(text = "本地", container = SourceColorLocal)
                    }
                    if (song.isLocal) QualityBadge(song.qualityLabel)
                    Text(
                        text = if (showAlbum) song.subtitle else song.artistText,
                        modifier = Modifier.weight(1f),
                        color = scheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.footnote1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (showDuration || selectionMode || showMoreButton) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showDuration) {
                    Text(
                        text = formatTime(song.durationMs),
                        modifier = Modifier.width(TrackTrailingSlot),
                        color = scheme.onSurfaceVariantActions,
                        style = MiuixTheme.textStyles.footnote2,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (selectionMode) {
                    Box(
                        modifier = Modifier.size(TrackTrailingSlot),
                        contentAlignment = Alignment.Center,
                    ) {
                        Checkbox(
                            state = if (selected) ToggleableState.On else ToggleableState.Off,
                            onClick = null,
                            modifier = Modifier
                                .size(26.dp)
                                .scale(20f / 26f),
                        )
                    }
                } else if (showMoreButton) {
                    TrackRowTrailingAction(
                        onClick = onMore,
                        contentAlignment = if (moreAlignEnd) Alignment.CenterEnd else Alignment.Center,
                    ) {
                        Image(
                            imageVector = MiuixIcons.Symbol.More.toImageVector(),
                            contentDescription = "更多",
                            modifier = Modifier.size(24.dp),
                            colorFilter = ColorFilter.tint(scheme.onSurfaceVariantActions),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackNumberBadge(number: Int) {
    val overrideScheme = LocalTrackNumberBadgeColors.current
    val overrideStyle = LocalTrackNumberBadgeStyle.current
    val scheme = overrideScheme ?: MiuixTheme.colorScheme
    val content: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(TrackCoverSize)
                .cardGlass(CircleShape, scheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                color = scheme.onSurfaceContainer,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
    if (overrideStyle != null) {
        CompositionLocalProvider(LocalCardGlassStyle provides overrideStyle, content = content)
    } else {
        content()
    }
}

private val QualityColorHiResStart = Color(0xFFFFE793)
private val QualityColorHiResEnd = Color(0xFFF6CE5B)
private val QualityColorHQ = Color(0xFF0D47A1)
private val QualityColorSQ = Color(0xFF8A5ED3)

@Composable
internal fun QualityBadge(label: String, modifier: Modifier = Modifier) {
    if (label.isEmpty()) return
    val hiRes = label == "Hi-Res"
    val container = when (label) {
        "HQ" -> QualityColorHQ
        "SQ" -> QualityColorSQ
        else -> QualityColorHiResStart
    }
    Box(
        modifier = modifier
            .wrapContentSize()
            .defaultMinSize(minHeight = 13.dp)
            .then(
                if (hiRes) {
                    Modifier.background(
                        brush = Brush.linearGradient(
                            listOf(QualityColorHiResStart, QualityColorHiResEnd),
                        ),
                        shape = RoundedCornerShape(3.dp),
                    )
                } else {
                    Modifier.background(
                        color = container.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(3.dp),
                    )
                },
            )
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (hiRes) Color(0xFF1A1A1A) else container,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
internal fun SourceBadge(text: String, container: Color) {
    Box(
        modifier = Modifier
            .wrapContentSize()
            .defaultMinSize(minHeight = 13.dp)
            .background(color = container.copy(alpha = 0.16f), shape = RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = container,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun EmptyHint(
    text: String,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    icon: ImageVector? = null,
) {
    EmptyState(
        icon = icon,
        text = text,
        modifier = modifier,
        layout = if (centered) EmptyStateLayout.Centered else EmptyStateLayout.Inline,
    )
}
