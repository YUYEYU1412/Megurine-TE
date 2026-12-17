package moe.megurine.music.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.ui.components.CardInfoSection
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.symbol.toImageVector

@Composable
internal fun AlbumLibrary(
    albums: List<FavoriteAlbum>,
    onOpenAlbum: (FavoriteAlbum) -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = true,
) {
    if (albums.isEmpty()) {
        val shape = rememberSquircleShape(20.dp)
        val colors = cardGlassColors()
        Card(
            cornerRadius = 20.dp,
            modifier = modifier
                .fillMaxWidth()
                .cardGlass(shape),
            insideMargin = PaddingValues(0.dp),
            colors = colors,
        ) {
            CardInfoSection(
                icon = MiuixIcons.Symbol.Album2.toImageVector(),
                title = "专辑库为空",
                subtitle = "为喜爱的专辑点亮红心吧",
            )
        }
        return
    }
    AlbumBanner(
        albums = albums,
        onOpen = onOpenAlbum,
        modifier = modifier,
        active = active,
    )
}
