package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import moe.megurine.music.R
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.music.Song
import moe.megurine.music.ui.basic.chipBounce
import moe.megurine.music.ui.basic.rememberChipBounce
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleClip
import moe.megurine.music.ui.theme.AppColors
import moe.megurine.music.music.api.StreamApi.RankingItem

internal fun Modifier.cancelRefreshPush(fullHeightPx: Float): Modifier = layout { measurable, constraints ->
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
internal fun RadioModeCard(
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
            .background(AppColors.RadioCardBase)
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
                .background(AppColors.White.copy(alpha = highlightAlpha)),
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
                color = AppColors.RadioCardText.copy(alpha = 0.8f),
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
internal fun RecommendCard(
    song: Song,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    onClick: () -> Unit,
) {
    val appActions = LocalAppActions.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val advancedMaterial = LocalAdvancedMaterialEnabled.current

    val bounce = rememberChipBounce(interactionSource)

    val coverUrl = remember(song.cover, song.picId) {
        appActions.stream.coverUrl(song, CoverSize.MEDIUM.request).ifBlank { null }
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
                                    0.58f to AppColors.Transparent,
                                    0.74f to AppColors.Black,
                                    1.0f to AppColors.Black,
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
                    placeholder = false,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.45f to AppColors.Transparent,
                            1.0f to AppColors.Black.copy(alpha = if (advancedMaterial) 0.40f else 0.62f),
                        )
                    )
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppColors.White.copy(alpha = highlightAlpha)),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
        ) {
            Text(
                text = song.name,
                color = AppColors.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = song.artistText,
                color = AppColors.White.copy(alpha = 0.78f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun PlaylistCard(
    item: RankingItem,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    titleSize: TextUnit = 20.sp,
    titleWeight: FontWeight = FontWeight.Bold,
    titleLines: Int = 1,
    onClick: () -> Unit,
) {
    val appActions2 = LocalAppActions.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val advancedMaterial = LocalAdvancedMaterialEnabled.current

    val bounce = rememberChipBounce(interactionSource)

    val coverUrl = remember(item.cover) {
        appActions2.stream.sizedCover(item.cover, CoverSize.MEDIUM.request).ifBlank { null }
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
                                    0.58f to AppColors.Transparent,
                                    0.74f to AppColors.Black,
                                    1.0f to AppColors.Black,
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
                            0.45f to AppColors.Transparent,
                            1.0f to AppColors.Black.copy(alpha = if (advancedMaterial) 0.40f else 0.62f),
                        )
                    )
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppColors.White.copy(alpha = highlightAlpha)),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        ) {
            Text(
                text = item.name,
                color = AppColors.White,
                fontSize = titleSize,
                fontWeight = titleWeight,
                maxLines = titleLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
