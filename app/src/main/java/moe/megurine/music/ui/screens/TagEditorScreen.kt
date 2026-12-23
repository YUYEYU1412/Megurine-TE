package moe.megurine.music.ui.screens

import android.app.Activity
import android.graphics.BitmapFactory
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.SongText
import moe.megurine.music.music.playback.ArtworkProvider
import moe.megurine.music.music.store.LocalLibrary
import moe.megurine.music.music.store.MusicLibrary
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.music.tags.AudioTagDocument
import moe.megurine.music.music.tags.AudioTagField
import moe.megurine.music.music.tags.LocalAudioTags
import moe.megurine.music.music.tags.PreparedTagEdit
import moe.megurine.music.music.tags.TagCover
import moe.megurine.music.music.tags.TagEditSession
import moe.megurine.music.ui.actions.LocalAppActions
import moe.megurine.music.ui.basic.DialogTextField
import moe.megurine.music.ui.components.AppSheet
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.components.GlassDialog
import moe.megurine.music.ui.components.TagOnlineSearchSheet
import moe.megurine.music.ui.components.TopBarGlassAction
import moe.megurine.music.ui.components.tagFieldLabel
import moe.megurine.music.ui.components.toTopBarVector
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 本地音频标签编辑页（MIUIX 风格）。
 * 功能参考 AuraPlayer 的 TagEditorPage / AudioTagDocument 与 Lyrico 的标签编辑流程：
 * 读写内嵌标签与封面、在线匹配歌曲信息（网易云 / 酷狗 / QQ / Apple Music / MusicBrainz），
 * 歌词在页内直接编辑。
 */
@Composable
fun TagEditorScreen(
    song: Song,
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
) {
    val context = LocalContext.current
    val appActions = LocalAppActions.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scheme = MiuixTheme.colorScheme

    var session by remember(song.localUri) { mutableStateOf<TagEditSession?>(null) }
    var original by remember(song.localUri) { mutableStateOf<AudioTagDocument?>(null) }
    var draft by remember(song.localUri) { mutableStateOf<AudioTagDocument?>(null) }
    var loading by remember(song.localUri) { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var editField by remember { mutableStateOf<AudioTagField?>(null) }
    var editText by remember { mutableStateOf("") }
    var showCoverSheet by remember { mutableStateOf(false) }
    var coverDraft by remember { mutableStateOf<TagCover?>(null) }
    var showOnlineSearch by remember { mutableStateOf(false) }
    var showSaveConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<PreparedTagEdit?>(null) }
    var retryPublish by remember { mutableStateOf<(() -> Unit)?>(null) }
    val lyricState = remember(song.localUri) { TextFieldState() }

    val dirty = draft != null && draft != original

    // 歌词输入框状态 <-> 草稿双向同步：输入实时写入草稿，外部改动（还原 / 在线应用 / 载入）回填输入框。
    LaunchedEffect(lyricState) {
        snapshotFlow { lyricState.text.toString() }.collect { next ->
            val current = draft
            if (current != null && !busy && current[AudioTagField.LYRICS] != next) {
                draft = current.edited(AudioTagField.LYRICS, next)
            }
        }
    }
    val lyricValue = draft?.get(AudioTagField.LYRICS).orEmpty()
    LaunchedEffect(lyricValue) {
        if (draft != null && lyricState.text.toString() != lyricValue) {
            lyricState.setTextAndPlaceCursorAtEnd(lyricValue)
        }
    }

    fun releasePending() {
        pending?.close()
        pending = null
        retryPublish = null
    }

    LaunchedEffect(song.localUri) {
        loading = true
        try {
            val loaded = LocalAudioTags.load(context, song)
            session = loaded
            original = loaded.original
            draft = loaded.original
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            message = "无法读取此文件的标签，或暂不支持此音频格式"
        } finally {
            loading = false
        }
    }
    val latestBusy by rememberUpdatedState(busy)
    val latestSession by rememberUpdatedState(session)
    DisposableEffect(Unit) {
        onDispose {
            if (!latestBusy) {
                releasePending()
                latestSession?.close()
            }
        }
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    coverDraft = LocalAudioTags.importCover(context, uri)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    message = "无法读取图片，请选择不超过 32 MB 的有效图片"
                } finally {
                    busy = false
                }
            }
        }
    }

    val writePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            retryPublish?.invoke()
        } else {
            releasePending()
            busy = false
            message = "未获得修改权限，标签尚未保存"
        }
    }

    fun applySavedTags(saved: AudioTagDocument, coverChanged: Boolean) {
        val artists = SongText.splitArtists(saved[AudioTagField.ARTIST]).ifEmpty { song.artists }
        val patched = LocalLibrary.patchSongTags(
            context = context,
            songId = song.id,
            name = saved[AudioTagField.TITLE],
            artists = artists,
            album = saved[AudioTagField.ALBUM],
            coverChanged = coverChanged,
        ) ?: song.copy(
            name = saved[AudioTagField.TITLE].ifBlank { song.name },
            artists = artists,
            album = saved[AudioTagField.ALBUM].ifBlank { song.album },
        )
        MusicLibrary.patchSongMetadata(patched)
        if (coverChanged) ArtworkProvider.clearFailures()
        appActions.playback.refreshArtwork(patched)
        appActions.playback.refreshLiveLyric()
    }

    fun publish(edit: PreparedTagEdit, mayRequestPermission: Boolean, coverChanged: Boolean) {
        scope.launch {
            busy = true
            try {
                LocalAudioTags.publish(context, edit)
                original = edit.document
                applySavedTags(edit.document, coverChanged)
                releasePending()
                busy = false
                Toast.makeText(context, "标签已保存", Toast.LENGTH_SHORT).show()
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                if (mayRequestPermission) {
                    retryPublish = { publish(edit, false, coverChanged) }
                    try {
                        writePermission.launch(
                            IntentSenderRequest.Builder(
                                MediaStore.createWriteRequest(
                                    context.contentResolver,
                                    listOf(edit.session.uri),
                                ).intentSender,
                            ).build(),
                        )
                    } catch (_: Exception) {
                        releasePending()
                        busy = false
                        message = "未获得修改权限，标签尚未保存"
                    }
                } else {
                    releasePending()
                    busy = false
                    message = "未获得修改权限，标签尚未保存"
                }
            } catch (_: Exception) {
                releasePending()
                busy = false
                message = "保存失败，请检查文件是否已被修改、存储空间及音频格式支持情况"
            }
        }
    }

    fun save() {
        val current = session ?: return
        val target = draft ?: return
        if (busy) return
        val coverChanged = target.cover != original?.cover
        busy = true
        scope.launch {
            try {
                val edit = LocalAudioTags.prepare(current, target)
                pending = edit
                publish(edit, true, coverChanged)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                busy = false
                message = "保存失败，请检查文件是否已被修改、存储空间及音频格式支持情况"
            }
        }
    }

    fun handleBack() {
        when {
            busy -> return
            dirty -> showDiscardConfirm = true
            else -> onBack()
        }
    }

    BackHandler(enabled = dirty || busy) { handleBack() }

    SettingsPage(
        title = "标签编辑",
        subtitle = song.name,
        onBack = { handleBack() },
        backdrop = backdrop,
        modifier = Modifier.imePadding(),
        topPadding = 0.dp,
        endAction = {
            if (dirty) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TopBarGlassAction(
                        imageVector = MiuixIcons.Symbol.Reset.toTopBarVector(),
                        description = "撤回修改",
                        enabled = !busy,
                        onClick = {
                            if (!busy) {
                                haptic.performHapticFeedback(
                                    androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm,
                                )
                                draft = original
                                message = "已还原修改"
                            }
                        },
                    )
                    TopBarGlassAction(
                        imageVector = MiuixIcons.Symbol.Ok.toTopBarVector(),
                        description = "保存",
                        enabled = !busy,
                        onClick = { if (!busy) showSaveConfirm = true },
                    )
                }
            }
        },
    ) {
        // 封面预览：直接展示，不套外层卡片框
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
                val coverBitmap = remember(draft?.cover) {
                    draft?.cover?.let { cover ->
                        runCatching {
                            BitmapFactory.decodeByteArray(cover.bytes, 0, cover.bytes.size)?.asImageBitmap()
                        }.getOrNull()
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(enabled = draft != null && !busy) {
                            coverDraft = draft?.cover
                            showCoverSheet = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        coverBitmap != null -> Image(
                            bitmap = coverBitmap,
                            contentDescription = "歌曲封面",
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Crop,
                        )
                        song.cover.isNotBlank() -> NetCover(
                            url = song.cover,
                            modifier = Modifier.matchParentSize(),
                            corner = 24.dp,
                            maxSize = 1024,
                        )
                        else -> Text(
                            text = "暂无封面，点击选择图片",
                            color = scheme.onSurfaceSecondary,
                            fontSize = 14.sp,
                        )
                    }
                }
        }

        SettingsSection {
            ArrowPreference(
                title = "从互联网获取歌曲信息",
                summary = "从网易云音乐、酷狗音乐、QQ音乐、Apple Music、MusicBrainz 匹配歌曲信息与封面",
                enabled = draft != null && !busy && !loading,
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                    showOnlineSearch = true
                },
            )
        }

        if (loading || busy) {
            SettingsSection {
                Text(
                    text = if (loading) "正在读取标签…" else "正在处理…",
                    color = scheme.onSurfaceSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }
        }

        val fieldGroups = listOf(
            "基础信息" to listOf(
                AudioTagField.TITLE,
                AudioTagField.ARTIST,
                AudioTagField.ALBUM,
                AudioTagField.COMPOSER,
                AudioTagField.LYRICIST,
                AudioTagField.YEAR,
            ),
            "专辑信息" to listOf(
                AudioTagField.TRACK,
                AudioTagField.ALBUM_ARTIST,
                AudioTagField.RELEASE_DATE,
            ),
            "其他" to listOf(
                AudioTagField.COMMENT,
            ),
        )
        for ((groupTitle, fields) in fieldGroups) {
            SettingsSection(title = groupTitle) {
                fields.forEachIndexed { index, field ->
                    if (index > 0) HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    val value = draft?.get(field).orEmpty()
                    ArrowPreference(
                        title = tagFieldLabel(field),
                        summary = fieldSummary(field, value),
                        enabled = draft != null && !busy,
                        onClick = {
                            editField = field
                            editText = value
                        },
                    )
                }
            }
        }
        // 歌词直接编辑（Lyrico 风格）：完整展开全部歌词，页内直接编辑
        SettingsSection(title = "歌词") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = if (lyricValue.isBlank()) {
                        "暂无歌词，可直接编辑或从互联网获取歌曲信息"
                    } else {
                        "共 ${lyricValue.lines().count { it.isNotBlank() }} 行 · ${lyricValue.length} 字符"
                    },
                    style = TextStyle(fontSize = 12.sp, color = scheme.onSurfaceSecondary),
                )
                Spacer(Modifier.height(8.dp))
                // 与 Lyrico 一致：整段歌词完整展开（不设最大高度、不内部滚动），页内直接编辑
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (lyricValue.isEmpty()) {
                        Text(
                            text = "暂无歌词，可直接输入（支持 LRC 时间标签）…",
                            color = scheme.onSurfaceSecondary,
                            fontSize = 14.sp,
                        )
                    }
                    BasicTextField(
                        state = lyricState,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = draft != null && !busy,
                        textStyle = TextStyle(
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                            color = scheme.onSurface,
                        ),
                        cursorBrush = SolidColor(scheme.primary),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    // 字段编辑弹窗
    val editing = editField
    GlassDialog(
        show = editing != null,
        onDismissRequest = { if (!busy) editField = null },
        title = editing?.let { tagFieldLabel(it) }.orEmpty(),
        backdrop = backdrop,
    ) {
        if (editing != null) {
            Column(modifier = Modifier.fillMaxWidth()) {
                DialogTextField(
                    value = editText,
                    onValueChange = { next -> if (editing.accepts(next)) editText = next },
                    hint = if (editing == AudioTagField.TRACK) "仅接受数字" else "请输入${tagFieldLabel(editing)}",
                    singleLine = !editing.multiline,
                    maxLines = if (editing.multiline) 14 else 1,
                    textStyle = TextStyle(
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = scheme.onSurface,
                    ),
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        text = "取消",
                        onClick = { if (!busy) editField = null },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "确定",
                        onClick = {
                            draft = draft?.edited(editing, editText)
                            editField = null
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    // 封面操作
    AppSheet(
        visible = showCoverSheet,
        onDismiss = { showCoverSheet = false },
        title = "歌曲封面",
        backdrop = null,
        bodyScroll = true,
    ) {
        SettingsSection {
            ArrowPreference(
                title = "选择图片",
                summary = "从相册选择图片作为内嵌封面",
                enabled = !busy,
                onClick = { coverPicker.launch(arrayOf("image/*")) },
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            ArrowPreference(
                title = "恢复原封面",
                summary = "恢复为文件当前的内嵌封面",
                enabled = !busy,
                onClick = { coverDraft = original?.cover },
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            ArrowPreference(
                title = "确定",
                summary = "应用所选的封面（保存标签后写入文件）",
                enabled = !busy,
                onClick = {
                    draft = draft?.copy(cover = coverDraft)
                    showCoverSheet = false
                },
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    // 在线匹配
    if (draft != null) {
        TagOnlineSearchSheet(
            visible = showOnlineSearch,
            initialTitle = draft?.get(AudioTagField.TITLE).orEmpty().ifBlank { song.name },
            initialArtist = draft?.get(AudioTagField.ARTIST).orEmpty().ifBlank {
                song.artists.joinToString(" / ")
            },
            backdrop = null,
            onDismiss = { showOnlineSearch = false },
            onApply = { fields, cover ->
                var updated = draft ?: return@TagOnlineSearchSheet
                fields.forEach { (field, value) ->
                    if (field.accepts(value)) updated = updated.edited(field, value)
                }
                if (cover != null) updated = updated.copy(cover = cover)
                draft = updated
                showOnlineSearch = false
                Toast.makeText(context, "已应用所选信息，请点击保存写入文件", Toast.LENGTH_SHORT).show()
            },
        )
    }

    ConfirmDialog(
        show = showSaveConfirm,
        title = "保存标签修改？",
        summary = "修改将写入此音乐文件",
        confirmText = "保存",
        cancelText = "取消",
        onConfirm = {
            showSaveConfirm = false
            save()
        },
        onDismiss = { showSaveConfirm = false },
    )

    ConfirmDialog(
        show = showDiscardConfirm,
        title = "有尚未保存的修改",
        summary = "是否放弃修改并返回？",
        confirmText = "放弃修改",
        cancelText = "继续编辑",
        cancelDestructive = false,
        onConfirm = {
            showDiscardConfirm = false
            onBack()
        },
        onDismiss = { showDiscardConfirm = false },
    )

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        Toast.makeText(context, text, Toast.LENGTH_LONG).show()
        message = null
    }
}

private fun fieldSummary(field: AudioTagField, value: String): String {
    if (value.isBlank()) return "未填写"
    if (field == AudioTagField.LYRICS) {
        val lines = value.lines().count { it.isNotBlank() }
        val first = value.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        return "共 $lines 行 · ${first.take(40)}"
    }
    if (field == AudioTagField.COMMENT) {
        return value.lines().joinToString(" ").take(60)
    }
    return value.take(80)
}
