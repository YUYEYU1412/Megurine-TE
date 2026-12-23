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
fun SourceSettingsScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
) {
    val appActions = LocalAppActions.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    val plugins by MusicFreePluginStore.plugins.collectAsStateWithLifecycle()
    val popupBackdrop: Backdrop? = backdrop.takeIf { LocalAdvancedMaterialEnabled.current }
    val toast: (String) -> Unit = { text -> Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
    var jsImporting by remember { mutableStateOf(false) }
    val tagSettings by TagSettings.state.collectAsStateWithLifecycle()
    val jsImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val fileName = sourceFileName(context, uri)
        scope.launch {
            jsImporting = true
            val tally = ImportTally()
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("无法读取该文件")
                }
                val handled = withContext(Dispatchers.IO) {
                    parseAndInstallRepository(
                        text,
                        "",
                        tally,
                        fallbackName = pluginNameFromUrl(fileName),
                    )
                }
                if (handled && tally.installed > 0) {
                    toast(
                        if (tally.failed > 0) {
                            "已导入 ${tally.installed} 个音源，${tally.failed} 个导入失败"
                        } else {
                            "已导入 ${tally.installed} 个音源"
                        }
                    )
                    MusicFreeRuntime.reloadAll()
                } else {
                    toast("未找到可用音源")
                }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                toast(if (e is IllegalStateException) e.message ?: "未找到可用音源" else "未找到可用音源")
            } finally {
                jsImporting = false
            }
        }
    }

    var addMenuExpanded by remember { mutableStateOf(false) }
    val addMenuAnchor = rememberGlassPopupAnchor()
    var pendingDelete by remember { mutableStateOf<MusicFreePlugin?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var deleteAnchor by remember { mutableIntStateOf(-1) }
    var renamePlugin by remember { mutableStateOf<MusicFreePlugin?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDeleteDialog by remember { mutableStateOf(false) }

    fun exitSelect() {
        selecting = false
        selectedIds = emptySet()
    }
    BackHandler(enabled = selecting) { exitSelect() }
    val errorColor = MiuixTheme.colorScheme.error
    LaunchedEffect(selecting, selectedIds, plugins) {
        if (!selecting) {
            onSelectionChange(null)
            return@LaunchedEffect
        }
        val picked = plugins.filter { it.id in selectedIds }
        onSelectionChange(
            SelectionBarState(
                count = picked.size,
                actions = listOf(
                    SelectionAction(
                        label = "删除",
                        icon = MiuixIcons.Symbol.Delete.toImageVector(),
                        tint = errorColor,
                        enabled = picked.isNotEmpty(),
                    ) { showBatchDeleteDialog = true },
                ),
                onExit = { exitSelect() },
            )
        )
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionChange(null) }
    }

    val listState = rememberLazyListState()

    val dragState = rememberDragReorderState { from, to ->
        MusicFreePluginStore.reorder(from, to)
        appActions.stream.invalidateAutoOrder()
    }
    fun pluginGeoms(): List<ReorderGeom> = listState.layoutInfo.visibleItemsInfo.mapNotNull { info ->

        val dataIndex = info.index - 2
        if (dataIndex !in plugins.indices) null else ReorderGeom(
            dataIndex,
            0f,
            info.offset.toFloat(),
            0f,
            info.size.toFloat(),
        )
    }
    val density = LocalDensity.current
    LaunchedEffect(dragState.isDragging) {
        if (!dragState.isDragging) return@LaunchedEffect
        val edge = with(density) { 96.dp.toPx() }
        val maxStep = with(density) { 16.dp.toPx() }
        while (isActive) {
            withFrameNanos { }
            val info = listState.layoutInfo
            val top = info.viewportStartOffset.toFloat()
            val bottom = info.viewportEndOffset.toFloat()
            val p = dragState.pointer.y
            val step = when {
                p < top + edge -> -maxStep * ((top + edge - p) / edge).coerceIn(0.15f, 1.6f)
                p > bottom - edge -> maxStep * ((p - (bottom - edge)) / edge).coerceIn(0.15f, 1.6f)
                else -> 0f
            }
            if (step != 0f) {
                listState.scrollBy(step)
                dragState.onViewportScrolled()
            }
        }
    }

    val dismissDelete: () -> Unit = {
        showDeleteDialog = false
    }

    val dismissRename: () -> Unit = {
        showRenameDialog = false
    }

    LaunchedEffect(Unit) {
        MusicFreePluginStore.load()

        MusicFreePluginStore.plugins.value
            .filter { it.author.isBlank() || it.version.isBlank() || it.version == "0.0.0" }
            .forEach { plugin ->
                val meta = MusicFreeRuntime.probeMeta(plugin.code) ?: return@forEach
                MusicFreePluginStore.refreshMeta(plugin.id, meta)
            }
    }

    DetailPage(
        title = "在线音源",
        subtitle = "支持导入 MusicFree 音源",
        onBack = onBack,
        backdrop = backdrop,
        header = {},
        listState = listState,
        multiSelect = selecting,
        selectionCount = selectedIds.size,
        selectionCrossFade = true,
        onExitMultiSelect = { exitSelect() },
        listModifier = Modifier.dragReorderSurface(dragState, selecting) { pluginGeoms() },
        endActionSelecting = {
            TopBarSlotGlassButton(
                onClick = {
                    if (selectedIds.isEmpty()) return@TopBarSlotGlassButton
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    showBatchDeleteDialog = true
                },
            ) {
                TopBarIcon(
                    symbol = MiuixIcons.Symbol.Delete,
                    contentDescription = "删除所选音源",
                    tint = errorColor,
                )
            }
        },
        endAction = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TopBarSlotGlassButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        addMenuExpanded = !addMenuExpanded
                    },
                    modifier = Modifier.glassPopupAnchor(
                        anchor = addMenuAnchor,
                        cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                        floating = true,
                    ),
                ) {
                    TopBarIcon(
                        symbol = MiuixIcons.Symbol.Add,
                        contentDescription = "获取音源",
                        modifier = Modifier.glassPopupAnchorContent(addMenuAnchor),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
                AppTooltipIconButton(
                    lines = listOf("音源列表支持拖拽排序，搜索音源与默认音源可分别选择；未指定默认音源时使用列表首个音源"),
                )
            }
        },
    ) {
        item {
            Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
                SettingsSection(title = "在线模式") {
                    SwitchPreference(
                        title = "在线模式",
                        summary = "控制是否使用在线音源",
                        checked = tagSettings.onlinePlaybackEnabled,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            TagSettings.setOnlinePlaybackEnabled(enabled)
                            // 音源标签跟随在线模式：关则同关、开则同开
                            appActions.library.setShowSourceTags(enabled)
                        },
                    )
                    if (tagSettings.onlinePlaybackEnabled) {
                        OverlayDropdownMenu(
                            title = "底部第二页",
                            entry = remember(tagSettings.bottomSecondTab) {
                                DropdownEntry(
                                    items = listOf(
                                        DropdownItem(
                                            text = "榜单",
                                            selected = tagSettings.bottomSecondTab == BottomSecondTab.RANKING,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                TagSettings.setBottomSecondTab(BottomSecondTab.RANKING)
                                            },
                                        ),
                                        DropdownItem(
                                            text = "专辑",
                                            selected = tagSettings.bottomSecondTab == BottomSecondTab.ALBUM,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                TagSettings.setBottomSecondTab(BottomSecondTab.ALBUM)
                                            },
                                        ),
                                    ),
                                )
                            },
                        )
                    }
                    val enabledPlugins = remember(plugins) {
                        plugins.filter { it.enabled }.sortedBy { it.order }
                    }
                    val effectiveDefaultPluginId = remember(enabledPlugins, settings.defaultPluginId) {
                        enabledPlugins.firstOrNull { it.id == settings.defaultPluginId }?.id
                            ?: enabledPlugins.firstOrNull()?.id.orEmpty()
                    }
                    OverlayDropdownMenu(
                        title = "默认音源",
                        summary = if (enabledPlugins.isEmpty()) "请先导入音源" else null,
                        enabled = enabledPlugins.isNotEmpty(),
                        entry = remember(enabledPlugins, effectiveDefaultPluginId) {
                            DropdownEntry(
                                items = enabledPlugins.map { plugin ->
                                    DropdownItem(
                                        text = plugin.displayName,
                                        selected = plugin.id == effectiveDefaultPluginId,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            appActions.library.setDefaultPluginId(plugin.id)
                                        },
                                    )
                                },
                            )
                        },
                    )
                }
            }
        }
        item {
            SmallTitle(
                text = "已导入的音源",
                modifier = Modifier.padding(top = 0.dp),
            )
        }
        if (plugins.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .cardGlass(RoundedCornerShape(20.dp)),
                            insideMargin = PaddingValues(16.dp),
                            colors = cardGlassColors(),
                        ) {
                            Text(
                                text = "尚未导入音源，点击右上角添加",
                                fontSize = 13.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
            }
        } else {
            itemsIndexed(plugins, key = { _, p -> p.id }) { index, plugin ->
                PluginCard(
                    plugin = plugin,
                    dragModifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .animateItem(
                            fadeInSpec = tween(200),
                            placementSpec = if (dragState.isDragging || dragState.settling || dragState.suppressPlacement) {
                                null
                            } else if (deleteAnchor >= 0) {
                                tween<IntOffset>(
                                    durationMillis = 260,
                                    delayMillis = (abs(index - deleteAnchor) * 20).coerceAtMost(100),
                                    easing = FastOutSlowInEasing,
                                )
                            } else {
                                spring<IntOffset>(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                )
                            },
                            fadeOutSpec = tween(260),
                        )
                        .dragReorderItem(
                            id = plugin.id,
                            index = index,
                            state = dragState,
                            enabled = selecting,
                            snapshot = { pluginGeoms() },
                        ),
                                selectionMode = selecting,
                                selected = plugin.id in selectedIds,
                                onLongPress = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selecting = true
                                    selectedIds = setOf(plugin.id)
                                },
                                onToggleSelect = {
                                    selectedIds = if (plugin.id in selectedIds) {
                                        selectedIds - plugin.id
                                    } else {
                                        selectedIds + plugin.id
                                    }
                                },
                                onToggle = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    MusicFreePluginStore.setEnabled(plugin.id, !plugin.enabled)
                                    appActions.stream.invalidateAutoOrder()
                                    scope.launch { MusicFreeRuntime.reloadAll() }
                                },
                                onRename = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    renamePlugin = plugin
                                    showRenameDialog = true
                                },
                                onShare = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    val url = plugin.srcUrl
                                    if (url.isBlank()) {
                                        toast("该音源没有更新地址")
                                    } else {
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, url)
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(send, plugin.displayName))
                                        }.let {}
                                    }
                                },
                                onRefresh = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    val url = plugin.srcUrl
                                    if (url.isBlank()) {
                                        toast("该音源没有更新地址")
                                    } else {
                                        scope.launch {
                                            val code = MusicFreeRuntime.fetchScript(url)
                                            if (code == null) {
                                                toast("更新失败")
                                            } else {
                                                val meta = MusicFreeRuntime.probeMeta(code)
                                                MusicFreePluginStore.install(
                                                    plugin.id,
                                                    code,
                                                    url,
                                                    displayName = plugin.name,
                                                    meta = meta,
                                                )
                                                MusicFreeRuntime.reloadAll()
                                                toast("更新成功")
                                            }
                                        }
                                    }
                                },
                    onDelete = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        pendingDelete = plugin
                        showDeleteDialog = true
                    },
                    )
                }
        }
        item {
            Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
                SettingsSection(title = "歌单偏好") {
                    SwitchPreference(
                        title = "启用偏好",
                        summary = "对部分音源可能无效",
                        checked = settings.playlistPreferenceEnabled,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setPlaylistPreferenceEnabled(it)
                        },
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (settings.playlistPreferenceEnabled) 1f else PreferenceDisabledAlpha),
                    ) {
                        PillTabFlow(
                            titles = MusicSettings.PLAYLIST_PREFERENCES,
                            isSelected = { index ->
                                MusicSettings.PLAYLIST_PREFERENCES[index] in settings.playlistPreferences
                            },
                            enabled = settings.playlistPreferenceEnabled,
                            onSelect = { index ->
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                val name = MusicSettings.PLAYLIST_PREFERENCES[index]
                                val next = if (name in settings.playlistPreferences) {
                                    settings.playlistPreferences - name
                                } else {
                                    settings.playlistPreferences + name
                                }
                                appActions.library.setPlaylistPreferences(next)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
                        )
                    }
                }
            }
        }
        item {
            Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
                SettingsSection(title = "更多选项") {
                    val waitOptions = MusicSettings.BUFFER_WAIT_OPTIONS
                    SliderPreference(
                        title = "缓冲等待时间",
                        value = waitOptions.indexOf(settings.bufferWaitSeconds)
                            .coerceAtLeast(0)
                            .toFloat(),
                        onValueChange = { index ->
                            val target = waitOptions[index.toInt().coerceIn(waitOptions.indices)]
                            if (target != settings.bufferWaitSeconds) {
                                appActions.library.setBufferWaitSeconds(target)
                            }
                        },
                        valueText = "${settings.bufferWaitSeconds} 秒",
                        valueRange = 0f..(waitOptions.lastIndex).toFloat(),
                        steps = (waitOptions.size - 2).coerceAtLeast(0),
                        keyPoints = waitOptions.indices.map { it.toFloat() },
                        showKeyPoints = true,
                    )
                    SwitchPreference(
                        title = "显示音源标签",
                        checked = settings.showSourceTags,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setShowSourceTags(it)
                        },
                    )
                    SwitchPreference(
                        title = "播放失败时尝试更换音源",
                        checked = settings.fallbackSourceOnFailure,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setFallbackSourceOnFailure(it)
                        },
                    )
                    SwitchPreference(
                        title = "自动跳过30秒音频",
                        checked = settings.skipShortPreview,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setSkipShortPreview(it)
                        },
                    )
                }
            }
        }
    }

    pendingDelete?.let { plugin ->
        ConfirmDialog(
            show = showDeleteDialog,
            title = "删除音源",
            summary = "确定删除「${plugin.displayName}」吗？",
            onConfirm = {
                dismissDelete()
                deleteAnchor = plugins.indexOfFirst { it.id == plugin.id }.coerceAtLeast(0)
                MusicFreePluginStore.remove(plugin.id)
                toast("已删除")
                scope.launch {
                    delay(600)
                    deleteAnchor = -1
                }
            },
            onDismiss = dismissDelete,
            onDismissFinished = { pendingDelete = null },
            backdrop = popupBackdrop,
        )
    }

    ConfirmDialog(
        show = showBatchDeleteDialog,
        title = "删除音源",
        summary = "确定删除${selectedIds.size}个音源吗？",
        onConfirm = {
            showBatchDeleteDialog = false
            val ids = selectedIds.toSet()
            exitSelect()
            deleteAnchor = plugins.indexOfFirst { it.id in ids }.coerceAtLeast(0)
            ids.forEach { MusicFreePluginStore.remove(it) }
            appActions.stream.invalidateAutoOrder()
            scope.launch { MusicFreeRuntime.reloadAll() }
            toast("已删除")
            scope.launch {
                delay(600)
                deleteAnchor = -1
            }
        },
        onDismiss = { showBatchDeleteDialog = false },
        backdrop = popupBackdrop,
    )

    renamePlugin?.let { plugin ->
        RenameSourceDialog(
            show = showRenameDialog,
            initialName = plugin.displayName,
            backdrop = popupBackdrop,
            onDismiss = dismissRename,
            onDismissFinished = { renamePlugin = null },
            onConfirm = { name ->
                MusicFreePluginStore.rename(plugin.id, name)
                dismissRename()
            },
        )
    }

    SourceImportDialog(
        show = showImport,
        busy = importing,
        backdrop = popupBackdrop,
        onDismiss = { showImport = false },
        onLoad = { raw ->
            val urls = raw.split(SourceUrlSeparator).filter { it.isNotBlank() }
            if (urls.isEmpty()) {
                toast("请输入仓库地址")
            } else {
                scope.launch {
                    importing = true
                    val tally = ImportTally()
                    try {
                        val deadline = System.currentTimeMillis() + SourceImportBudgetMs
                        for (url in urls) {
                            if (System.currentTimeMillis() >= deadline) {
                                tally.fail()
                                continue
                            }
                            try {
                                val handled = withTimeoutOrNull(SourceImportItemTimeoutMs) {
                                    importSource(url, tally)
                                }
                                if (handled != true) tally.fail()
                            } catch (e: Throwable) {
                                if (e is CancellationException) throw e
                                tally.fail()
                            }
                        }
                        if (tally.installed > 0) {
                            showImport = false
                            toast(
                                if (tally.failed > 0) {
                                    "已导入 ${tally.installed} 个音源，${tally.failed} 个导入失败"
                                } else {
                                    "已导入 ${tally.installed} 个音源"
                                }
                            )
                            importing = false
                            MusicFreeRuntime.reloadAll()
                        } else {
                            toast("未找到可用音源")
                        }
                    } catch (e: Throwable) {
                        if (e is CancellationException) throw e
                        toast("未找到可用音源")
                    } finally {
                        importing = false
                    }
                }
            }
        },
    )

    GlassMenuPopup(
        expanded = addMenuExpanded,
        anchor = addMenuAnchor,
        anchorContent = {
            TopBarIcon(
                symbol = MiuixIcons.Symbol.Add,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurface,
            )
        },
        backdrop = popupBackdrop,
        onDismiss = { addMenuExpanded = false },
        items = listOf(
            GlassMenuEntry(
                label = "链接导入",
                icon = MiuixIcons.Symbol.Link.toImageVector(),
                onClick = {
                    importing = false
                    showImport = true
                },
            ),
            GlassMenuEntry(
                label = "JS文件导入",
                icon = MiuixIcons.Symbol.Install.toImageVector(),
                onClick = {
                    jsImportLauncher.launch(
                        arrayOf(
                            "application/javascript",
                            "text/javascript",
                            "text/plain",
                            "application/octet-stream",
                            "*/*",
                        ),
                    )
                },
            ),
        ),
    )
    LoadingDialog(show = jsImporting, text = "正在导入音源......")
}
