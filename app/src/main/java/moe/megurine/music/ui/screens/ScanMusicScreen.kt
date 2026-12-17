package moe.megurine.music.ui.screens
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import moe.megurine.music.music.LocalLibrary
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.ui.components.AppTooltipIconButton
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ScanMusicScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    onOpenHiddenSongs: () -> Unit = {},
    onOpenHiddenFolders: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val settings by MusicLibrary.settings.collectAsState()
    val scanning by LocalLibrary.scanning.collectAsState()
    val scannedCount by LocalLibrary.scannedCount.collectAsState()
    val songs by LocalLibrary.songs.collectAsState()
    val lastScanAt by LocalLibrary.lastScanAt.collectAsState()

    var scanRequest by remember { mutableIntStateOf(0) }
    var pendingRemoval by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            scanRequest++
        } else {
            Toast.makeText(context, "没有音频读取权限，无法扫描本地音乐", Toast.LENGTH_SHORT).show()
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }.let {}
        val raw = uri.toString()
        if (raw !in settings.scanFolders) {
            MusicLibrary.setScanFolders(settings.scanFolders + raw)
        }
    }

    LaunchedEffect(scanRequest) {
        if (scanRequest <= 0) return@LaunchedEffect

        val customFolders = (settings.scanFolders + settings.downloadTreeUri)
            .filter { it.isNotBlank() }
            .distinct()
        val total = LocalLibrary.scan(
            context = context,
            skipShortAudio = settings.skipShortAudio,
            customFolders = customFolders,
            shortAudioMinSeconds = settings.shortAudioMinSeconds,
        )
        Toast.makeText(context, "扫描完成，共${total}首本地歌曲", Toast.LENGTH_SHORT).show()
    }

    fun startScan() {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) scanRequest++ else permissionLauncher.launch(Manifest.permission.READ_MEDIA_AUDIO)
    }

    DetailPage(
        title = "本地曲库",
        onBack = onBack,
        backdrop = backdrop,
        header = {},
        endAction = {
            AppTooltipIconButton(
                lines = listOf("本应用不支持播放 RAW / Opus 等超高码率格式的音频，因此扫描歌曲的数量可能会比实际数量要少"),
            )
        },
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsSection {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
                    ) {
                        Text(
                            text = when {
                                scanning -> "已找到${scannedCount}首"
                            songs.isNotEmpty() -> "共${songs.size}首本地歌曲"
                            else -> "还没有扫描过本地音乐"
                        },
                        color = MiuixTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                    )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = scanSummary(songs.size, lastScanAt),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            fontSize = 13.sp,
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { startScan() },
                            enabled = !scanning,
                            minHeight = 44.dp,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(
                                text = if (scanning) "正在扫描…" else "开始扫描",
                                fontSize = 16.sp,
                            )
                        }
                    }
                }

                SettingsSection(title = "自定义文件夹") {
                    ArrowPreference(
                        title = "添加自定义文件夹",
                        onClick = { folderLauncher.launch(null) },
                    )
                    settings.scanFolders.forEach { raw ->
                        ScanFolderRow(
                            path = customFolderDisplayPath(raw),
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                pendingRemoval = raw
                            },
                        )
                    }
                }

                SettingsSection(title = "扫描选项") {
                    SwitchPreference(
                        title = "跳过短音频",
                        checked = settings.skipShortAudio,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            MusicLibrary.setSkipShortAudio(enabled)
                        },
                    )

                    AnimatedVisibility(
                        visible = settings.skipShortAudio,
                        modifier = Modifier.fillMaxWidth(),
                        enter = fadeIn(tween(200)) + expandVertically(tween(240), expandFrom = Alignment.Top),
                        exit = fadeOut(tween(140)) + shrinkVertically(tween(200), shrinkTowards = Alignment.Top),
                    ) {
                        val options = MusicLibrary.SHORT_AUDIO_OPTIONS
                        val selectedIndex = options.indexOf(settings.shortAudioMinSeconds)
                            .coerceAtLeast(0).toFloat()
                        SliderPreference(
                            value = selectedIndex,
                            onValueChange = { value ->
                                val index = value.toInt().coerceIn(options.indices)
                                MusicLibrary.setShortAudioMinSeconds(options[index])
                            },
                            title = "音频最短时长",
                            valueText = "${settings.shortAudioMinSeconds} 秒",
                            valueRange = 0f..(options.lastIndex.toFloat()),
                            steps = options.size - 2,
                            showKeyPoints = true,
                            keyPoints = options.indices.map { it.toFloat() },
                        )
                    }
                }

                SettingsSection(title = "隐藏") {
                    ArrowPreference(
                        title = "被隐藏的歌曲",
                        onClick = onOpenHiddenSongs,
                    )
                    ArrowPreference(
                        title = "被隐藏的文件夹",
                        onClick = onOpenHiddenFolders,
                    )
                }
            }
        }
    }

    ConfirmDialog(
        show = pendingRemoval != null,
        title = "移除文件夹",
        summary = "确认移除该文件夹吗？已扫描的歌曲需要刷新后才会消失",
        confirmText = "移除",
        onConfirm = {
            val raw = pendingRemoval
            pendingRemoval = null
            if (raw != null) {
                runCatching {
                    context.contentResolver.releasePersistableUriPermission(
                        Uri.parse(raw),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }.let {}
                MusicLibrary.setScanFolders(settings.scanFolders - raw)
            }
        },
        onDismiss = { pendingRemoval = null },
        backdrop = rememberPopupBackdrop(),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScanFolderRow(
    path: String,
    onLongClick: () -> Unit,
) {
    val name = path.trimEnd('/').substringAfterLast('/').ifEmpty { path }
    BasicComponent(
        modifier = Modifier.combinedClickable(
            onClick = {},
            onLongClick = onLongClick,
        ),
        startAction = {
            Box(modifier = Modifier.padding(end = 8.dp)) {
                Image(
                    imageVector = MiuixIcons.Symbol.Folder.toImageVector(),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
                )
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = name,
                modifier = Modifier.weight(1f),
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = path,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun scanSummary(count: Int, lastScanAt: Long): String {
    if (lastScanAt <= 0L) return "首次使用前，请点击扫描歌曲刷新曲库状态"
    val minutes = (System.currentTimeMillis() - lastScanAt) / 60_000L
    val whenText = when {
        minutes < 1 -> "刚刚"
        minutes < 60 -> "${minutes}分钟前"
        minutes < 60 * 24 -> "${minutes / 60}小时前"
        else -> "${minutes / (60 * 24)}天前"
    }
    return if (count > 0) "上次扫描时间：$whenText" else "上次扫描时间：$whenText，没有找到歌曲"
}

internal fun customFolderDisplayPath(uriString: String): String {
    val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return uriString
    val documentId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        ?: return uriString
    val separator = documentId.indexOf(':')
    if (separator <= 0) return uriString
    val volume = documentId.substring(0, separator)
    val path = Uri.decode(documentId.substring(separator + 1)).trim('/')
    return when {
        volume.equals("primary", ignoreCase = true) && path.isEmpty() ->
            "/storage/emulated/0/"
        volume.equals("primary", ignoreCase = true) ->
            "/storage/emulated/0/$path"
        else -> "/storage/$volume/${path}".trimEnd('/')
    }
}
