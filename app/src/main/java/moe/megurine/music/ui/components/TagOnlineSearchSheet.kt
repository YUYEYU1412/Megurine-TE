package moe.megurine.music.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.music.tags.AudioTagField
import moe.megurine.music.music.tags.OnlineMetadataSource
import moe.megurine.music.music.tags.OnlineTagCandidate
import moe.megurine.music.music.tags.OnlineTagMetadataClient
import moe.megurine.music.music.tags.TagCover
import moe.megurine.music.ui.basic.DialogTextField
import moe.megurine.music.ui.player.formatDuration
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val ResultCardShape = RoundedCornerShape(18.dp)
private val DetailPanelShape = RoundedCornerShape(14.dp)
private val SearchFieldHeight = 54.dp

/** 标签字段的中文标题，标签编辑页与在线匹配面板共用。 */
internal fun tagFieldLabel(field: AudioTagField): String = when (field) {
    AudioTagField.TITLE -> "歌曲名"
    AudioTagField.ARTIST -> "艺术家"
    AudioTagField.ALBUM -> "专辑"
    AudioTagField.COMPOSER -> "作曲家"
    AudioTagField.LYRICIST -> "作词家"
    AudioTagField.YEAR -> "年份"
    AudioTagField.TRACK -> "音轨号"
    AudioTagField.ALBUM_ARTIST -> "专辑艺术家"
    AudioTagField.RELEASE_DATE -> "专辑发行日期"
    AudioTagField.COMMENT -> "注释"
    AudioTagField.LYRICS -> "歌词"
}

/**
 * 在线歌曲信息匹配面板（与选择歌词同款沉浸式 AppSheet）。
 * 数据源：网易云音乐 / 酷狗音乐 / QQ音乐 / Apple Music / MusicBrainz；
 * 顶部数据源栏与「选择歌词」一致使用 GlassScrollableTabRow，搜索框与圆形搜索按钮等宽高，
 * 歌词完整平铺展示。
 */
@Composable
internal fun TagOnlineSearchSheet(
    visible: Boolean,
    initialTitle: String,
    initialArtist: String,
    backdrop: Backdrop?,
    bottomInset: Dp = 0.dp,
    onDismiss: () -> Unit,
    onApply: (fields: Map<AudioTagField, String>, cover: TagCover?) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val defaultQuery = remember(initialTitle, initialArtist) {
        listOf(initialTitle.trim(), initialArtist.trim())
            .filter { it.isNotEmpty() && it != "未知艺术家" }
            .joinToString(" ")
    }
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val contentHeight = (screenHeight * 0.72f).coerceAtLeast(400.dp)
    val tabBackdrop = rememberLayerBackdrop()

    var query by remember { mutableStateOf(defaultQuery) }
    var source by remember { mutableStateOf(OnlineMetadataSource.NETEASE) }
    var results by remember { mutableStateOf<List<OnlineTagCandidate>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<OnlineTagCandidate?>(null) }
    var enriching by remember { mutableStateOf(false) }
    var selectedFields by remember { mutableStateOf<Set<AudioTagField>>(emptySet()) }
    var includeCover by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    var applyError by remember { mutableStateOf<String?>(null) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var searchGeneration by remember { mutableStateOf(0) }

    fun runSearch(target: OnlineMetadataSource, raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty() || applying) return
        searchJob?.cancel()
        val generation = searchGeneration + 1
        searchGeneration = generation
        searching = true
        error = null
        selected = null
        applyError = null
        searchJob = scope.launch {
            try {
                val found = OnlineTagMetadataClient.search(target, clean)
                if (generation == searchGeneration) results = found
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (generation == searchGeneration) {
                    results = emptyList()
                    error = "搜索失败，请检查网络或切换其他数据源"
                }
            } finally {
                if (generation == searchGeneration) searching = false
            }
        }
    }

    LaunchedEffect(visible) {
        if (visible && results.isEmpty() && defaultQuery.isNotBlank()) {
            query = defaultQuery
            runSearch(source, defaultQuery)
        }
        if (!visible) {
            searchJob?.cancel()
            searchGeneration += 1
            searching = false
            enriching = false
            applying = false
            selected = null
            applyError = null
        }
    }

    fun selectCandidate(c: OnlineTagCandidate) {
        if (applying) return
        selected = c
        applyError = null
        selectedFields = c.availableFields().toSet()
        includeCover = c.bestCoverUrl.isNotBlank()
        if (!c.detailsLoaded) {
            scope.launch {
                enriching = true
                try {
                    val enriched = OnlineTagMetadataClient.enrichDetails(c)
                    if (selected?.id == c.id && selected?.source == c.source) {
                        selected = enriched
                        selectedFields = enriched.availableFields().toSet()
                        includeCover = enriched.bestCoverUrl.isNotBlank()
                    }
                } finally {
                    enriching = false
                }
            }
        }
    }

    fun applySelection() {
        val cand = selected ?: return
        if (applying) return
        applying = true
        applyError = null
        scope.launch {
            try {
                val cover = if (includeCover && cand.bestCoverUrl.isNotBlank()) {
                    OnlineTagMetadataClient.downloadCover(cand.highResCoverUrl, cand.coverUrl)
                } else null
                val fields = selectedFields
                    .associateWith { cand.fieldValue(it) }
                    .filterValues { it.isNotBlank() }
                onApply(fields, cover)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                applyError = if (includeCover) "封面下载失败，可重试或取消勾选封面" else "应用失败，请重试"
            } finally {
                applying = false
            }
        }
    }

    fun closeSheet() {
        if (!applying) onDismiss()
    }

    AppSheet(
        visible = visible,
        onDismiss = ::closeSheet,
        backdrop = backdrop,
        insideMargin = DpSize(0.dp, 0.dp),
        immersive = true,
        progressiveBlur = true,
        title = if (selected != null) "选择要写入的信息" else "获取歌曲信息",
        startAction = {
            val detailMode = selected != null
            TopBarGlassAction(
                imageVector = if (detailMode) {
                    MiuixIcons.Symbol.ChevronBackward.toTopBarVector()
                } else {
                    MiuixIcons.Symbol.Close1.toTopBarVector()
                },
                description = if (detailMode) "返回" else "关闭",
                onClick = {
                    if (detailMode) {
                        if (!applying) selected = null
                    } else {
                        closeSheet()
                    }
                },
                modifier = Modifier.padding(start = 12.dp),
            )
        },
        headerBottomContent = {
            if (selected == null) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    GlassScrollableTabRow(
                        tabs = OnlineMetadataSource.entries.map { it.shortLabel },
                        selectedIndex = source.ordinal,
                        onSelect = { index ->
                            val next = OnlineMetadataSource.entries[index]
                            if (next != source && !applying) {
                                source = next
                                runSearch(next, query)
                            }
                        },
                        backdrop = tabBackdrop,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                    )
                    val canSearch = query.isNotBlank() && !applying
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(SearchFieldHeight),
                        ) {
                            DialogTextField(
                                value = query,
                                onValueChange = { query = it },
                                hint = "搜索歌曲名 / 歌手",
                                singleLine = true,
                                onDone = { runSearch(source, query) },
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .size(SearchFieldHeight)
                                .clip(CircleShape)
                                .background(scheme.primary)
                                .clickable(enabled = canSearch) {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    runSearch(source, query)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                                contentDescription = "搜索",
                                colorFilter = ColorFilter.tint(scheme.onPrimary),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        val detail = selected
        if (detail != null) {
            CandidateDetailView(
                candidate = detail,
                enriching = enriching,
                selectedFields = selectedFields,
                includeCover = includeCover,
                applying = applying,
                applyError = applyError,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(contentHeight)
                    .padding(innerPadding),
                onToggleField = { field ->
                    selectedFields = if (field in selectedFields) selectedFields - field else selectedFields + field
                },
                onToggleCover = { includeCover = !includeCover },
                onApply = { applySelection() },
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(contentHeight)
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
            ) {
                when {
                    searching -> Box(
                        modifier = Modifier.align(Alignment.Center),
                        contentAlignment = Alignment.Center,
                    ) {
                        InfiniteProgressIndicator(
                            color = scheme.onSurfaceSecondary,
                            size = 28.dp,
                            strokeWidth = 2.5.dp,
                            orbitingDotSize = 2.5.dp,
                        )
                    }
                    error != null -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(error!!, color = scheme.error, fontSize = 14.sp)
                        Spacer(Modifier.height(8.dp))
                        TextButton(text = "重试", onClick = { runSearch(source, query) })
                    }
                    results.isEmpty() -> Text(
                        text = if (query.isBlank()) {
                            "输入歌曲名或歌手开始搜索"
                        } else {
                            "暂无结果，可更换数据源或调整关键词"
                        },
                        style = TextStyle(fontSize = 14.sp, color = scheme.onSurfaceSecondary),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp),
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(results, key = { "${it.source.id}:${it.id}" }) { candidate ->
                            OnlineResultCard(
                                candidate = candidate,
                                onClick = { selectCandidate(candidate) },
                            )
                        }
                        item { Spacer(Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineResultCard(
    candidate: OnlineTagCandidate,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ResultCardShape)
            .background(scheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetCover(
            url = candidate.bestCoverUrl.takeIf { it.isNotBlank() },
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(12.dp)),
            corner = 12.dp,
            maxSize = 200,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = candidate.title,
                color = scheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = listOf(candidate.artist, candidate.album)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                    .ifBlank { "未知艺术家" },
                style = TextStyle(fontSize = 12.sp, color = scheme.onSurfaceSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = candidate.source.label +
                    if (candidate.durationMs > 0) " · " + formatDuration(candidate.durationMs) else "",
                style = TextStyle(fontSize = 11.sp, color = scheme.onSurfaceSecondary),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "详情",
            style = TextStyle(fontSize = 12.sp, color = scheme.primary),
        )
    }
}

@Composable
private fun CandidateDetailView(
    candidate: OnlineTagCandidate,
    enriching: Boolean,
    selectedFields: Set<AudioTagField>,
    includeCover: Boolean,
    applying: Boolean,
    applyError: String?,
    modifier: Modifier = Modifier,
    onToggleField: (AudioTagField) -> Unit,
    onToggleCover: () -> Unit,
    onApply: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ResultCardShape)
                .background(scheme.surfaceContainer)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NetCover(
                url = candidate.bestCoverUrl.takeIf { it.isNotBlank() },
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp)),
                corner = 14.dp,
                maxSize = 300,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = candidate.title,
                    color = scheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = candidate.artist.ifBlank { "未知艺术家" },
                    style = TextStyle(fontSize = 13.sp, color = scheme.onSurfaceSecondary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (candidate.album.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = candidate.album,
                        style = TextStyle(fontSize = 12.sp, color = scheme.onSurfaceSecondary),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (candidate.durationMs > 0) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatDuration(candidate.durationMs),
                        style = TextStyle(fontSize = 11.sp, color = scheme.onSurfaceSecondary),
                    )
                }
            }
        }

        if (enriching) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "正在获取歌词与详细信息…",
                style = TextStyle(fontSize = 12.sp, color = scheme.onSurfaceSecondary),
            )
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "选择要写入的字段",
            style = TextStyle(fontSize = 13.sp, color = scheme.onSurfaceSecondary),
        )
        Spacer(Modifier.height(4.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(DetailPanelShape)
                .background(scheme.surfaceContainer)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            val available = candidate.availableFields()
            if (available.isEmpty()) {
                Text(
                    text = "该来源暂无可用字段",
                    style = TextStyle(fontSize = 13.sp, color = scheme.onSurfaceSecondary),
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            for (field in available) {
                val checked = field in selectedFields
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !applying) { onToggleField(field) }
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        state = if (checked) ToggleableState.On else ToggleableState.Off,
                        onClick = { onToggleField(field) },
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = tagFieldLabel(field),
                        color = scheme.onSurface,
                        fontSize = 13.sp,
                        modifier = if (field == AudioTagField.LYRICS) {
                            Modifier.weight(1f)
                        } else {
                            Modifier.width(96.dp)
                        },
                    )
                    if (field != AudioTagField.LYRICS) {
                        Text(
                            text = fieldPreview(candidate.fieldValue(field)),
                            style = TextStyle(fontSize = 12.sp, color = scheme.onSurfaceSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (candidate.bestCoverUrl.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !applying, onClick = onToggleCover)
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        state = if (includeCover) ToggleableState.On else ToggleableState.Off,
                        onClick = onToggleCover,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "封面",
                        color = scheme.onSurface,
                        fontSize = 13.sp,
                        modifier = Modifier.width(96.dp),
                    )
                    Text(
                        text = "下载并替换内嵌封面",
                        style = TextStyle(fontSize = 12.sp, color = scheme.onSurfaceSecondary),
                    )
                }
            }
        }

        val lyrics = candidate.lyrics.trim()
        if (lyrics.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "歌词（共 ${lyrics.lines().count { it.isNotBlank() }} 行）",
                style = TextStyle(fontSize = 13.sp, color = scheme.onSurfaceSecondary),
            )
            Spacer(Modifier.height(4.dp))
            LyricsBlock(
                text = lyrics,
                modifier = Modifier.fillMaxWidth(),
            )
        } else if (!enriching) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "该结果暂无歌词",
                style = TextStyle(fontSize = 12.sp, color = scheme.onSurfaceSecondary),
            )
        }

        if (applyError != null) {
            Spacer(Modifier.height(8.dp))
            Text(applyError, color = scheme.error, fontSize = 13.sp)
        }
        Spacer(Modifier.height(12.dp))
        TextButton(
            text = if (applying) "正在应用…" else "应用到标签",
            onClick = onApply,
            enabled = !applying && !enriching && (selectedFields.isNotEmpty() || includeCover),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
    }
}

/** 完整歌词展示框：MIUIX 配色圆角卡片，完整展开（随页面滚动，不截断）。 */
@Composable
internal fun LyricsBlock(
    text: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    Box(
        modifier = modifier
            .clip(DetailPanelShape)
            .background(scheme.surfaceContainer),
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = scheme.onSurface,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        )
    }
}

private fun fieldPreview(value: String): String =
    if (value.isBlank()) "—" else value.lineSequence().joinToString(" ").take(80)

