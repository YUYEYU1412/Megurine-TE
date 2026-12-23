package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
import android.content.Context
import androidx.activity.compose.BackHandler
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import moe.megurine.music.music.plugin.MusicFreePlugin
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.plugin.MusicFreeRuntime
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.tag.BottomSecondTab
import moe.megurine.music.music.tag.TagSettings
import moe.megurine.music.ui.basic.AutoFocusImeEffect
import moe.megurine.music.ui.basic.DialogTextField
import moe.megurine.music.ui.basic.OverlayDropdownMenu
import moe.megurine.music.ui.basic.rememberNativeTextFieldHandle
import moe.megurine.music.ui.components.AppTooltipIconButton
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.components.PillTabFlow
import moe.megurine.music.ui.components.GlassDialog
import moe.megurine.music.ui.components.GlassMenuEntry
import moe.megurine.music.ui.components.GlassMenuPopup
import moe.megurine.music.ui.components.LoadingDialog
import moe.megurine.music.ui.components.ReorderGeom
import moe.megurine.music.ui.components.SelectionAction
import moe.megurine.music.ui.components.SelectionBarState
import moe.megurine.music.ui.components.TopBarIcon
import moe.megurine.music.ui.components.TopBarSlotGlassButton
import moe.megurine.music.ui.components.dragReorderItem
import moe.megurine.music.ui.components.dragReorderSurface
import moe.megurine.music.ui.components.rememberDragReorderState
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.glassSurfaceMaterial
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Install
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme


@Composable
internal fun PluginCard(
    plugin: MusicFreePlugin,
    dragModifier: Modifier = Modifier,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onLongPress: () -> Unit = {},
    onToggleSelect: () -> Unit = {},
    onToggle: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: () -> Unit,
) {
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnToggleSelect by rememberUpdatedState(onToggleSelect)
    val gestureModifier = Modifier.pointerInput(selectionMode) {
        if (!selectionMode) {
            detectTapGestures(onLongPress = { currentOnLongPress() })
            return@pointerInput
        }
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var cancelled = false
            var tapped = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                if (event.changes.any { it.isConsumed }) {
                    cancelled = true
                    break
                }
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.changedToUpIgnoreConsumed()) {
                    tapped = true
                    break
                }
            }
            if (tapped && !cancelled) currentOnToggleSelect()
        }
    }
    Card(
        modifier = dragModifier
            .then(gestureModifier)
            .fillMaxWidth()
            .cardGlass(RoundedCornerShape(20.dp)),
        insideMargin = PaddingValues(16.dp),
        colors = cardGlassColors(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = plugin.displayName,
                modifier = Modifier.weight(1f),
                fontSize = 17.sp,
                fontWeight = FontWeight(550),
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(8.dp))
            if (selectionMode) {
                Checkbox(
                    state = if (selected) ToggleableState.On else ToggleableState.Off,
                    onClick = null,
                    modifier = Modifier
                        .size(26.dp)
                        .scale(20f / 26f),
                )
                Spacer(Modifier.width(8.dp))
            }
            Switch(
                checked = plugin.enabled,
                enabled = !selectionMode,
                onCheckedChange = { onToggle() },
            )
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = pluginMetaText(plugin),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = "更新于 ${formatPluginTime(plugin.updatedAt)}",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            PluginIconButton(
                imageVector = MiuixIcons.Symbol.Edit.toImageVector(),
                description = "自定义名称",
                enabled = !selectionMode,
                onClick = onRename,
            )
            Spacer(Modifier.width(8.dp))
            PluginIconButton(
                imageVector = MiuixIcons.Symbol.Share.toImageVector(),
                description = "分享",
                enabled = !selectionMode,
                onClick = onShare,
            )
            Spacer(Modifier.width(8.dp))
            PluginIconButton(
                imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                description = "更新",
                enabled = !selectionMode,
                onClick = onRefresh,
            )
            Spacer(Modifier.width(8.dp))
            PluginIconButton(
                imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                description = "删除",
                enabled = !selectionMode,
                onClick = onDelete,
            )
        }
    }
}

@Composable
internal fun PluginIconButton(
    imageVector: ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        minHeight = 35.dp,
        minWidth = 35.dp,
        backgroundColor = MiuixTheme.colorScheme.secondaryContainer,
    ) {
        Icon(
            modifier = Modifier.size(20.dp),
            imageVector = imageVector,
            contentDescription = description,
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
internal fun SourceImportDialog(
    show: Boolean,
    busy: Boolean,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onLoad: (String) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var link by remember { mutableStateOf("") }
    var imeEnabled by remember { mutableStateOf(true) }
    val fieldHandle = rememberNativeTextFieldHandle()
    LaunchedEffect(show) {
        if (show) {
            link = ""
            imeEnabled = true
        }
    }

    AutoFocusImeEffect(fieldHandle, show && !busy && imeEnabled)

    val hideIme: () -> Unit = {
        imeEnabled = false
        fieldHandle.hideIme()
        keyboard?.hide()
        focusManager.clearFocus()
    }
    val dismiss: () -> Unit = {
        hideIme()
        onDismiss()
    }

    GlassDialog(
        title = "获取音源",
        show = show,
        onDismissRequest = { if (!busy) dismiss() },
        backdrop = backdrop?.takeIf { LocalAdvancedMaterialEnabled.current },
        material = glassSurfaceMaterial(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DialogTextField(
                value = link,
                onValueChange = { link = it },
                hint = "在这里输入 MusicFree 音源链接...",
                textStyle = TextStyle(
                    fontSize = 16.sp,
                    color = scheme.onSurface,
                ),
                handle = fieldHandle,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        dismiss()
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Normal,
                ) {
                    Text("取消", style = MiuixTheme.textStyles.button)
                }
                TextButton(
                    text = "获取",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        hideIme()
                        onLoad(link.trim())
                    },
                    modifier = Modifier.weight(1f),
                    enabled = link.isNotBlank() && !busy,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }

        LoadingDialog(show = busy, text = "正在导入音源......")
    }
}

@Composable
internal fun RenameSourceDialog(
    show: Boolean,
    initialName: String,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onDismissFinished: (() -> Unit)?,
    onConfirm: (String) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var name by remember { mutableStateOf("") }
    var imeEnabled by remember { mutableStateOf(true) }
    val fieldHandle = rememberNativeTextFieldHandle()
    LaunchedEffect(show, initialName) {
        if (show) {
            name = initialName
            imeEnabled = true
        }
    }

    AutoFocusImeEffect(fieldHandle, show && imeEnabled)

    val hideIme: () -> Unit = {
        imeEnabled = false
        fieldHandle.hideIme()
        keyboard?.hide()
        focusManager.clearFocus()
    }

    GlassDialog(
        title = "自定义名称",
        show = show,
        onDismissRequest = {
            hideIme()
            onDismiss()
        },
        onDismissFinished = onDismissFinished,
        backdrop = backdrop?.takeIf { LocalAdvancedMaterialEnabled.current },
        material = glassSurfaceMaterial(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DialogTextField(
                value = name,
                onValueChange = { name = it },
                hint = "请输入音源名称",
                textStyle = TextStyle(
                    fontSize = 16.sp,
                    color = scheme.onSurface,
                ),
                handle = fieldHandle,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        hideIme()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Normal,
                ) {
                    Text("取消", style = MiuixTheme.textStyles.button)
                }
                TextButton(
                    text = "确定",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        hideIme()
                        onConfirm(name.trim())
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

internal fun pluginMetaText(plugin: MusicFreePlugin): String {
    val author = plugin.author.trim()
    val version = plugin.version.trim().ifBlank { "0.0.0" }
    return if (author.isBlank()) version else "$author · $version"
}

internal fun formatPluginTime(time: Long): String {
    if (time <= 0L) return "未知"
    val date = Date(time)
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(date)
}

internal class ImportTally {
    var installed = 0
        private set
    var failed = 0
        private set

    fun pass() {
        installed++
    }

    fun fail() {
        failed++
    }
}

internal val PreferenceDisabledAlpha = 0.35f

internal const val SourceImportItemTimeoutMs = 90_000L
internal const val SourceImportBudgetMs = 150_000L
internal const val SourceImportConcurrency = 8

internal suspend fun importSource(url: String, tally: ImportTally): Boolean {
    val body = MusicFreeRuntime.fetchScript(url) ?: return false
    return withContext(Dispatchers.IO) { parseAndInstallRepository(body, url, tally) }
}

internal suspend fun parseAndInstallRepository(
    body: String,
    srcUrl: String,
    tally: ImportTally,
    fallbackName: String = "",
): Boolean {
    val text = body.trim()
    if (text.isEmpty()) return false
    if (text.startsWith("<")) return false
    if (text.startsWith("[")) {
        val arr = runCatching { org.json.JSONArray(text) }.getOrNull() ?: return false
        installFromArray(arr, tally)
        return true
    }
    if (text.startsWith("{")) {
        val root = runCatching { org.json.JSONObject(text) }.getOrNull()
        if (root != null) {
            val before = tally.installed + tally.failed
            val keys = listOf("plugins", "sites", "sources", "data")
            for (key in keys) {
                val arr = root.optJSONArray(key) ?: continue
                installFromArray(arr, tally)
            }
            root.optJSONObject("musicfree")?.optJSONArray("plugins")?.let { installFromArray(it, tally) }
            if (tally.installed + tally.failed > before || root.has("plugins")) return true
        }
    }
    val static = MusicFreeRuntime.parseMeta(text)
    val meta = if (static.name.isBlank()) MusicFreeRuntime.probeMeta(text) else static
    val name = meta?.name?.trim().orEmpty()
        .ifBlank { fallbackName }
        .ifBlank { pluginNameFromUrl(srcUrl) }
        .ifBlank { "自定义音源" }
    val sourceUrl = srcUrl.ifBlank { meta?.srcUrl.orEmpty() }
    if (MusicFreePluginStore.install(
            "repo_plugin",
            text,
            sourceUrl,
            displayName = name,
            meta = meta,
            seed = sourceUrl.ifBlank { fallbackName },
        ) != null
    ) {
        tally.pass()
    } else {
        tally.fail()
    }
    return true
}

internal val SourceUrlSeparator = Regex("\\s+")

internal fun sourceFileName(context: Context, uri: Uri): String {
    val queried = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
    return queried?.trim().orEmpty().ifBlank {
        uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':').orEmpty()
    }
}

internal fun pluginNameFromUrl(url: String): String {
    val path = url.substringBefore('#').substringBefore('?').trimEnd('/')
    val last = path.substringAfterLast('/')
    if (last.isBlank()) return ""
    val decoded = runCatching { URLDecoder.decode(last, "UTF-8") }.getOrDefault(last)
    return decoded.removeSuffix(".js").substringBefore('_').trim()
}

internal suspend fun installFromArray(arr: org.json.JSONArray, tally: ImportTally) {
    val items = ArrayList<org.json.JSONObject>()
    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i)
        if (item == null) {
            tally.fail()
            continue
        }
        if (itemUrl(item).isBlank()) {
            tally.fail()
            continue
        }
        items += item
    }
    if (items.isEmpty()) return
    val gate = Semaphore(SourceImportConcurrency)
    val codes = coroutineScope {
        items.map { item ->
            async(Dispatchers.IO) { gate.withPermit { fetchScriptWithRetry(itemUrl(item)) } }
        }.awaitAll()
    }
    for ((index, item) in items.withIndex()) {
        val code = codes[index]
        if (code == null) {
            tally.fail()
            continue
        }
        val url = itemUrl(item)
        val id = item.optString("name").ifBlank { item.optString("platform") }
        val displayName = id
        val indexVersion = item.optString("version").trim()
        val probed = if (displayName.isBlank() || indexVersion.isBlank()) {
            MusicFreeRuntime.probeMeta(code)
        } else {
            null
        }
        val meta = MusicFreePluginStore.Meta(
            name = displayName.ifBlank { probed?.name.orEmpty() },
            version = indexVersion.ifBlank { probed?.version.orEmpty() },
            author = probed?.author.orEmpty(),
            srcUrl = url,
            searchTypes = probed?.searchTypes.orEmpty(),
        )
        if (MusicFreePluginStore.install(id, code, url, displayName, meta) != null) {
            tally.pass()
        } else {
            tally.fail()
        }
    }
}

internal fun itemUrl(item: org.json.JSONObject): String =
    item.optString("url").ifBlank { item.optString("srcUrl") }.trim()

internal suspend fun fetchScriptWithRetry(url: String): String? =
    MusicFreeRuntime.fetchScript(url) ?: MusicFreeRuntime.fetchScript(url)
