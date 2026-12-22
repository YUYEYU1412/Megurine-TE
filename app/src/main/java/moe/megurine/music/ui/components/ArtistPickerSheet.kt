package moe.megurine.music.ui.components
import moe.megurine.music.ui.actions.LocalAppActions
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.R
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.Song
import moe.megurine.music.music.LocalMediaMatch
import moe.megurine.music.music.api.MetadataApi
import moe.megurine.music.music.api.MetadataEditBridge
import moe.megurine.music.music.api.StreamApi
import moe.megurine.music.music.playback.MiPlayAudioManager
import moe.megurine.music.music.plugin.MusicFreePlatforms
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.store.CoverLoader
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.DetailMetaCache
import moe.megurine.music.music.store.LocalIsWideScreen
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.glassSurfaceMaterial
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import moe.megurine.music.ui.screens.LibraryEmptyState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.NewWindow
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.OverseasMusic
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.ReplyAll
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.SoundWave
import top.yukonga.miuix.kmp.icon.symbol.StereoSpeaker
import top.yukonga.miuix.kmp.icon.symbol.Stopwatch
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical


@Composable
fun ArtistPickerSheet(
    song: Song?,
    onDismiss: () -> Unit,
    onPick: (String, String) -> Unit,
    backdrop: Backdrop? = null,
) {
    val appActions = LocalAppActions.current
    var lastSong by remember { mutableStateOf<Song?>(null) }
    if (song != null) lastSong = song
    val scheme = MiuixTheme.colorScheme

    PickerSheet(
        visible = song != null,
        title = "选择歌手",
        onDismiss = onDismiss,
        backdrop = backdrop,
    ) {
        val target = lastSong ?: return@PickerSheet
        val entry = appActions.stream.entrySong(target)
        val pluginId = appActions.stream.entryPluginId(target)
        val visible = song != null

        fun artistIdAt(index: Int): String =
            entry.artistIds.getOrNull(index).orEmpty()
        // 头像优先级与艺人主页/首页一致：网易头像 > 持久化缓存 > 插件头像 > 本地封面兜底。
        // 之前这里只调用插件 artistAvatar，插件没返回就一直是默认剪影；点进艺人主页走的是
        // 完整链路所以能刷出来。现在把同一套逻辑搬过来：缓存秒开，后台联网核对，相同不动、不同才更新。
        var avatars by remember(target.id) { mutableStateOf<Map<Int, String>>(emptyMap()) }
        var localCovers by remember(target.id) { mutableStateOf<Map<Int, String>>(emptyMap()) }
        LaunchedEffect(target.id, visible) {
            if (!visible) return@LaunchedEffect
            avatars = emptyMap()
            val localSongs = appActions.local.songs.value
            // 本地封面兜底只取「该歌手自己的歌曲封面」，不用整首歌的封面冒充所有歌手。
            localCovers = entry.artists.mapIndexedNotNull { index, artist ->
                val coverSong = LocalMediaMatch.songsForArtist(localSongs, artist)
                    .firstOrNull { it.cover.isNotBlank() }
                val cover = coverSong?.let { StreamApi.coverUrl(it, CoverSize.MEDIUM.request) }
                    ?.ifBlank { null }
                cover?.let { index to it }
            }.toMap()
            entry.artists.forEachIndexed { index, artist ->
                launch {
                    val artistSongs = LocalMediaMatch.songsForArtist(localSongs, artist)
                    // 1) 持久化缓存命中且本地曲库仍能对上 → 秒开。
                    val cached = DetailMetaCache.loadArtist(artist)
                    val cacheUsable = cached != null &&
                        LocalMediaMatch.cacheStillValid(localSongs, cached.verifiedSongKeys)
                    val cachedAvatar = cached?.avatar?.takeIf { it.isNotBlank() }.orEmpty()
                    if (cacheUsable && cachedAvatar.isNotBlank()) {
                        avatars = avatars + (index to cachedAvatar)
                    }
                    // 2) 插件头像作为联网前的兜底。
                    val pluginAvatar = runCatching {
                        appActions.stream.artistAvatar(artist, artistIdAt(index), pluginId)
                    }.getOrDefault("").takeIf { it.isNotBlank() }.orEmpty()
                    if (avatars[index].isNullOrBlank() && pluginAvatar.isNotBlank()) {
                        avatars = avatars + (index to pluginAvatar)
                    }
                    // 3) 严格验证：该歌手在本地至少一首歌，才采信联网头像并写缓存。
                    val verified = LocalMediaMatch.verifyByLocalSongs(artistSongs, artistSongs)
                    if (verified.isEmpty()) return@launch
                    // 网易头像为首选，refresh=true 绕过内存搜索缓存，每次进来都核对。
                    val netAvatar = runCatching { MetadataApi.neteaseAvatar(artist, refresh = true) }
                        .getOrNull()?.takeIf { it.isNotBlank() }
                    val candidate = netAvatar ?: pluginAvatar.takeIf { it.isNotBlank() }
                    if (candidate.isNullOrBlank()) return@launch
                    // 头像一样就不管他；不一样才更新 UI 并写回缓存。
                    if (cacheUsable && cachedAvatar == candidate) return@launch
                    avatars = avatars + (index to candidate)
                    DetailMetaCache.saveArtist(artist, candidate, cached?.brief.orEmpty(), verified)
                }
            }
        }
        entry.artists.forEachIndexed { index, artist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        onPick(artist, artistIdAt(index))
                        onDismiss()
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtistPickerAvatar(
                    url = avatars[index].orEmpty(),
                    fallbackUrl = localCovers[index].orEmpty(),
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = artist,
                    color = scheme.onSurface,
                    fontSize = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ArtistPickerAvatar(url: String, fallbackUrl: String = "") {
    val scheme = MiuixTheme.colorScheme
    var bitmap by remember(url, fallbackUrl) { mutableStateOf<ImageBitmap?>(null) }
    val alpha = remember(url, fallbackUrl) { Animatable(0f) }
    LaunchedEffect(url, fallbackUrl) {
        // 主图（网易/缓存/插件头像）失败时回退到本地封面，两者都没有才留默认剪影。
        val loaded = url.takeIf { it.isNotBlank() }?.let { CoverLoader.load(it, 180) }
            ?: fallbackUrl.takeIf { it.isNotBlank() }?.let { CoverLoader.load(it, 180) }
        if (loaded != null) {
            bitmap = loaded
            alpha.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
        }
    }
    Box(
        modifier = Modifier
            .size(23.dp)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            imageVector = MiuixIcons.Symbol.ContactsCircle.toImageVector(),
            contentDescription = null,
            modifier = Modifier.size(23.dp),
            colorFilter = ColorFilter.tint(scheme.onSurface.copy(alpha = 0.92f)),
        )
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { this.alpha = alpha.value },
            )
        }
    }
}
