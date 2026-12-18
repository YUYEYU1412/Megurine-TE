package moe.megurine.music.ui.components
import android.util.LruCache
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.music.CoverLoader
import moe.megurine.music.music.CoverSize
import moe.megurine.music.ui.player.AlbumPaletteExtractor
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class SharedViewKey(val type: String, val identity: List<String> = emptyList())

internal sealed interface SharedViewDestination {
    val bindingKey: SharedViewKey

    data class Album(
        val name: String,
        val artist: String,
        val albumId: String = "",
        val pluginId: String = "",
        val albumMid: String = "",
        val cover: String = "",
    ) : SharedViewDestination {
        override val bindingKey get() = SharedViewKey("album", listOf(name, artist, albumId, pluginId, albumMid))
    }

    data class Playlist(val id: String) : SharedViewDestination {
        override val bindingKey get() = SharedViewKey("playlist", listOf(id))
    }

    data class OnlinePlaylist(val id: String, val name: String, val cover: String = "") : SharedViewDestination {
        override val bindingKey get() = SharedViewKey("online-playlist", listOf(id, name))
    }

    data object Favorites : SharedViewDestination {
        override val bindingKey get() = SharedViewKey("favorites")
    }
}

internal typealias SharedViewRouteFactory = (NavKey, SharedViewDestination, String?) -> NavKey
internal val LocalSharedViewRoutes = staticCompositionLocalOf<SharedViewRouteFactory?> { null }
internal val LocalSharedViewPreviewCover = staticCompositionLocalOf<String?> { null }

internal val SharedViewExpansion = NavTransitions.expansion(
    motion = NavMotion(programmatic = NavSettleSpec.Tween(550, FastOutSlowInEasing)),
)

private val sharedViewColors = LruCache<String, Color>(128)

internal fun sharedViewSurface(dominant: Color): Color {
    val dark = dominant.luminance() < 0.38f
    return lerp(dominant, if (dark) Color.Black else Color.White, if (dark) 0.38f else 0.36f)
}

@Composable
private fun rememberSharedViewSurface(cover: String?, fallback: Color): Color {
    val url = cover?.takeIf { it.isNotBlank() }
    var surface by remember(url) { mutableStateOf(url?.let(sharedViewColors::get)) }
    LaunchedEffect(url) {
        if (url == null || surface != null) return@LaunchedEffect
        try {
            val color = withContext(Dispatchers.Default) {
                val bitmap = CoverLoader.cachedBest(url)
                    ?: CoverLoader.load(url, maxSize = CoverSize.MEDIUM.decode, foreground = false)
                    ?: return@withContext null
                val image = bitmap.asAndroidBitmap()
                val dominant = AlbumPaletteExtractor.paletteOf(image)?.dominant
                    ?: Color(image.getPixel(image.width / 2, image.height / 2)).copy(alpha = 1f)
                sharedViewSurface(dominant)
            }
            if (color != null) {
                sharedViewColors.put(url, color)
                surface = color
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return@LaunchedEffect
        }
    }
    return surface ?: if (url != null) Color(0xFF2B2930) else fallback
}

@Composable
internal fun Modifier.sharedViewSource(
    destination: SharedViewDestination,
    sourceKey: String,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = MiuixTheme.colorScheme.surface,
    shape: Shape? = null,
    enabled: Boolean = true,
    previewCover: String? = null,
): Modifier {
    if (!enabled) return this
    val factory = LocalSharedViewRoutes.current ?: return this
    val origin = LocalNavTransitionScope.current.entryKey ?: return this
    val route = remember(factory, origin, destination, previewCover) { factory(origin, destination, previewCover) }
    val surface = rememberSharedViewSurface(previewCover, containerColor)
    return navTransitionSource(route, cornerRadius = cornerRadius, containerColor = surface,
        shape = shape, sourceKey = sourceKey)
}
