package moe.megurine.music.ui.screens
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sqrt
import kotlinx.coroutines.launch
import moe.megurine.music.music.store.LocalRailContentInset
import moe.megurine.music.music.api.UpdateCheckResult
import moe.megurine.music.music.api.UpdateChecker
import moe.megurine.music.music.api.UpdateInfo
import moe.megurine.music.ui.components.GlassMenuOption
import moe.megurine.music.ui.components.GlassMenuSection
import moe.megurine.music.ui.components.GlassMenuSectionsPopup
import moe.megurine.music.ui.components.GlassTopBarBandDefaults
import moe.megurine.music.ui.components.GlassTopBarBandHost
import moe.megurine.music.ui.components.MarkdownText
import moe.megurine.music.ui.components.StableTopAppBarInset
import moe.megurine.music.ui.components.TopBarIcon
import moe.megurine.music.ui.components.stableTopAppBarHorizontalInsets
import moe.megurine.music.ui.effects.glass.AuroraBackground
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.utils.isAppDarkTheme
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Recording
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.utils.displayCutoutPadding
import moe.megurine.music.ui.utils.pageContentWindowInsets
import moe.megurine.music.ui.theme.AppColors

@Composable
fun CheckUpdateScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MiuixTheme.colorScheme
    val versionName = remember(context) { safeVersionName(context) }
    val scrollBehavior = MiuixScrollBehavior()
    val cutoutPadding = displayCutoutPadding()
    val contentStart = 24.dp + LocalRailContentInset.current() +
        cutoutPadding.calculateStartPadding(LayoutDirection.Ltr)
    val contentEnd = 24.dp + cutoutPadding.calculateEndPadding(LayoutDirection.Ltr)
    val haptic = LocalHapticFeedback.current
    val moreAnchor = rememberGlassPopupAnchor()
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var includePrerelease by remember { mutableStateOf(UpdateChecker.includePrerelease(context)) }

    val popupSourceBackdrop = rememberLayerBackdrop()

    var checking by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var lastInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    fun runCheck(prerelease: Boolean = includePrerelease) {
        scope.launch {
            checking = true
            result = null
            val checked = UpdateChecker.check(versionName, prerelease)
            result = checked
            checking = false
            if (checked is UpdateCheckResult.Failed) {
                Toast.makeText(context, "检查更新失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) { runCheck() }

    val available = result as? UpdateCheckResult.Available
    if (available != null) lastInfo = available.info
    val titleAlpha by animateFloatAsState(
        targetValue = if (available != null) 1f else 0f,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "updateTitleAlpha",
    )

    val transition by animateFloatAsState(
        targetValue = if (available != null) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 32.31f / (2f * sqrt(322.2f)),
            stiffness = 322.2f,
        ),
        label = "updateTransition",
    )

    fun downloadUpdate(info: UpdateInfo) {
        if (downloading || info.downloadUrl.isBlank()) return
        scope.launch {
            downloading = true
            progress = 0f
            val uri = UpdateChecker.download(
                context,
                info.downloadUrl,
                info.apkName.ifBlank { "MegurineTE-update.apk" },
            ) { progress = it }
            downloading = false
            if (uri == null) {
                Toast.makeText(context, "下载失败", Toast.LENGTH_SHORT).show()
                return@launch
            }

            if (!context.packageManager.canRequestPackageInstalls()) {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}"),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }.let {}
                return@launch
            }
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }.let {}
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .layerBackdrop(popupSourceBackdrop),
    ) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .background(scheme.surface),
    )
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = pageContentWindowInsets(),
        containerColor = scheme.surface,
        topBar = {
            GlassTopBarBandHost(
                backdrop = backdrop,
                advanced = LocalAdvancedMaterialEnabled.current,
                strength = { 1f },
            ) {
                StableTopAppBarInset {
                GlassTopAppBar(
                    title = if (available != null) "发现新版本" else "",
                    largeTitle = if (available != null) "发现新版本" else "",
                    contentModifier = Modifier
                        .stableTopAppBarHorizontalInsets()
                        .padding(start = LocalRailContentInset.current()),
                    subtitle = "",
                    expandable = true,
                    defaultWindowInsetsPadding = false,
                    isContentScrolled = false,
                    scrollBehavior = scrollBehavior,
                    backdrop = backdrop,
                    progressiveBlur = false,
                    bandBrush = GlassTopBarBandDefaults.TransparentBrush,
                    bandOverhang = 0.dp,
                    titleAlpha = { titleAlpha },
                    navigationIcon = {
                        GlassIconButton(onClick = onBack) {
                        TopBarIcon(
                            symbol = MiuixIcons.Symbol.ChevronBackward,
                            contentDescription = null,
                            tint = scheme.onSurface,
                        )
                        }
                    },
                    actions = {
                        GlassIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                moreMenuExpanded = !moreMenuExpanded
                            },
                            modifier = Modifier.glassPopupAnchor(
                                anchor = moreAnchor,
                                cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                                floating = true,
                            ),
                        ) {
                            TopBarIcon(
                                symbol = MiuixIcons.Symbol.More,
                                contentDescription = null,
                                modifier = Modifier.glassPopupAnchorContent(moreAnchor),
                                tint = scheme.onSurface,
                            )
                        }
                    },
                )
                }
            }
        },
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val areaWidth = maxWidth

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = contentStart, end = contentEnd)
                    .graphicsLayer { translationX = -areaWidth.toPx() * transition },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Recording.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(44.dp)
                                .offset(y = 2.dp),
                            tint = scheme.onBackground,
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = "Megurine TE",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onBackground,
                        )
                    }
                    Spacer(Modifier.height(28.dp))

                    Text(
                        text = if (checking) "正在检查更新..." else "$versionName | 已经是最新版本",
                        fontSize = 14.sp,
                        color = scheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                    )
                }
                Button(
                    onClick = { runCheck() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = !checking,
                    colors = ButtonDefaults.buttonColors(),
                ) {
                    Text(text = "检查更新")
                }
                Spacer(Modifier.height(16.dp))
            }

            lastInfo?.let { info ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = contentStart, end = contentEnd)
                        .graphicsLayer { translationX = areaWidth.toPx() * (1f - transition) },
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        UpdateCard(info = info)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { downloadUpdate(info) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        enabled = !downloading,
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(
                            text = if (downloading) {
                                "下载更新 ${(progress * 100).toInt()}%"
                            } else {
                                "下载更新"
                            },
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
    }

    GlassMenuSectionsPopup(
        expanded = moreMenuExpanded,
        anchor = moreAnchor,
        anchorContent = {
            TopBarIcon(
                symbol = MiuixIcons.Symbol.More,
                contentDescription = null,
                tint = scheme.onSurface,
            )
        },

        backdrop = popupSourceBackdrop,
        onDismiss = { moreMenuExpanded = false },
        sections = listOf(
            GlassMenuSection(
                options = listOf(
                    GlassMenuOption(
                        label = "获取测试版更新",
                        selected = includePrerelease,
                    ) {
                        val next = !includePrerelease
                        includePrerelease = next
                        UpdateChecker.setIncludePrerelease(context, next)
                        runCheck(next)
                    },
                ),
            ),
        ),
    )
}

@Composable
private fun UpdateCard(info: UpdateInfo) {
    val scheme = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)

    val cardText = if (isAppDarkTheme()) AppColors.White else scheme.onSurface
    val advanced = LocalAdvancedMaterialEnabled.current
    val cardBackdrop = rememberLayerBackdrop()
    val logoBlend = rememberCardLogoBlend()
    var showNotes by remember { mutableStateOf(false) }

    val cardMask: @Composable (RoundedCornerShape, List<BlendColorEntry>) -> Modifier =
        { maskShape, blendColors ->
            if (advanced) {
                Modifier.textureBlur(
                    backdrop = cardBackdrop,
                    shape = maskShape,
                    blurRadius = 150f,
                    colors = BlurDefaults.blurColors(blendColors = blendColors),
                    contentBlendMode = BlendMode.DstIn,
                )
            } else {
                Modifier
            }
        }

    Box(
        modifier = Modifier
            .fillMaxWidth()

            .height(516.dp)
            .clip(shape)
            .background(scheme.surface),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .layerBackdrop(cardBackdrop),
        ) {
            AuroraBackground(
                modifier = Modifier.fillMaxSize(),
                static = true,
                cardStyle = true,

                baseColor = if (isAppDarkTheme()) AppColors.UpdateHeaderBaseline else null,
            )
        }
        Crossfade(
            targetState = showNotes,
            animationSpec = tween(240, easing = FastOutSlowInEasing),
            label = "updateCardState",
        ) { notesVisible ->
            if (notesVisible) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                ) {
                    Text(
                        text = "更新日志",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = cardText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    MarkdownText(text = info.notes, color = cardText)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                ) {
                    val iconModifier = Modifier
                        .size(112.dp)
                        .offset(x = -14.dp)
                    if (advanced) {
                        Image(
                            imageVector = MiuixIcons.Symbol.Recording.toImageVector(),
                            contentDescription = null,
                            modifier = iconModifier.then(
                                cardMask(RoundedCornerShape(28.dp), logoBlend),
                            ),
                        )
                    } else {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Recording.toImageVector(),
                            contentDescription = null,
                            modifier = iconModifier,
                            tint = cardText,
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "Megurine TE ${info.version}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = cardText,

                        modifier = Modifier
                            .fillMaxWidth()
                            .then(cardMask(RoundedCornerShape(16.dp), logoBlend)),
                    )
                    Spacer(Modifier.height(4.dp))
                    val releaseType = if (info.isPrerelease) "测试版" else "正式版"
                    val sizeText = if (info.apkSizeBytes > 0L) {
                        "$releaseType | %.1f MB".format(info.apkSizeBytes / (1024f * 1024f))
                    } else {
                        releaseType
                    }
                    Text(
                        text = sizeText,
                        fontSize = 14.sp,
                        color = cardText.copy(alpha = 0.7f),
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            NotesButton(onClick = { showNotes = true }, tint = cardText)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "点击查看更新日志",
                                fontSize = 14.sp,
                                color = cardText.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesButton(
    onClick: () -> Unit,
    tint: Color,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
        label = "notesButtonScale",
    )

    val circleColor = if (isAppDarkTheme()) AppColors.Black else AppColors.White
    Box(
        modifier = Modifier
            .size(72.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onClick() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .background(circleColor.copy(alpha = 0.5f))
                .blur(12.dp),
        )
        Icon(
            imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(SymbolWeights.Demibold),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = tint,
        )
    }
}

@Composable
private fun rememberCardLogoBlend(): List<BlendColorEntry> {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    return remember(isDark) {
        if (isDark) {
            listOf(
                BlendColorEntry(AppColors.BlendDodgeGray, BlurBlendMode.ColorDodge),
                BlendColorEntry(AppColors.BlendLinearLightGray, BlurBlendMode.LinearLight),
                BlendColorEntry(AppColors.BlendLabGreen, BlurBlendMode.Lab),
            )
        } else {
            listOf(
                BlendColorEntry(AppColors.BlendBurnGray, BlurBlendMode.ColorBurn),
                BlendColorEntry(AppColors.BlendMidGray, BlurBlendMode.LinearLight),
                BlendColorEntry(AppColors.BlendLabGreenSoft, BlurBlendMode.Lab),
            )
        }
    }
}

private fun safeVersionName(context: Context): String = try {
    @Suppress("DEPRECATION")
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
} catch (_: Throwable) {
    "1.0.0"
}
