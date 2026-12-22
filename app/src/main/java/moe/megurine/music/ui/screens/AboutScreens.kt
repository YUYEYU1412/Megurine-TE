package moe.megurine.music.ui.screens
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.R
import moe.megurine.music.ui.effects.glass.AuroraBackground
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import moe.megurine.music.ui.utils.horizontalContentPadding
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Recording
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.theme.AppColors

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.let {}
}

@Composable
fun AboutAppScreen(onBack: () -> Unit, backdrop: LayerBackdrop) {
    val context = LocalContext.current

    @Suppress("DEPRECATION")
    val versionName = rememberSafeVersion(context)
    val horizontalPadding = horizontalContentPadding()
    val auroraBackdrop = rememberLayerBackdrop()
    val scheme = MiuixTheme.colorScheme
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerSpace = if (headerHeightPx > 0) {
        with(density) { headerHeightPx.toDp() }
    } else {
        264.dp
    }
    val collapseSpace = headerSpace + 126.dp
    val scrollProgress by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val spacer = info.visibleItemsInfo.firstOrNull { it.key == "logoSpacer" }
            if (spacer != null && spacer.size > 0) {
                val scrolled = -spacer.offset
                (scrolled.toFloat() / spacer.size).coerceIn(0f, 1f)
            } else {
                val passed = info.visibleItemsInfo.lastOrNull()?.index ?: listState.firstVisibleItemIndex
                if (passed > 1) 1f else 0f
            }
        }
    }

    DetailPage(
        title = "关于",
        onBack = onBack,
        backdrop = backdrop,

        compactTitle = true,
        autoHideTitle = true,
        hideWallpaper = true,
        activeBackdrop = auroraBackdrop,

        listState = listState,
        background = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(auroraBackdrop),
            ) {
                AuroraBackground(modifier = Modifier.fillMaxSize())
            }
        },
        header = {},
        overlay = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { headerHeightPx = it.height }
                    .padding(top = 92.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .graphicsLayer {
                            val iconProgress = ((scrollProgress - 0.35f) / 0.15f).coerceIn(0f, 1f)
                            clip = true
                            shape = RoundedCornerShape(24.dp)
                            alpha = 1f - iconProgress
                            scaleX = 1f - iconProgress * 0.05f
                            scaleY = 1f - iconProgress * 0.05f
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AboutLogoIcon(
                        modifier = Modifier.size(82.dp),
                        backdrop = auroraBackdrop,
                    )
                }
                AboutLogoTitle(
                    text = "Megurine TE",
                    backdrop = auroraBackdrop,
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 5.dp)
                        .graphicsLayer {
                            val titleProgress = ((scrollProgress - 0.20f) / 0.15f).coerceIn(0f, 1f)
                            alpha = 1f - titleProgress
                            scaleX = 1f - titleProgress * 0.05f
                            scaleY = 1f - titleProgress * 0.05f
                        },
                )
                Text(
                    text = "版本 $versionName",
                    fontSize = 14.sp,
                    color = scheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val versionProgress = ((scrollProgress - 0.05f) / 0.15f).coerceIn(0f, 1f)
                            alpha = 1f - versionProgress
                            scaleX = 1f - versionProgress * 0.05f
                            scaleY = 1f - versionProgress * 0.05f
                        },
                )
            }
        },
        list = {
            item(key = "logoSpacer") { Spacer(Modifier.height(collapseSpace)) }
            item {
                Box(Modifier.padding(horizontal = horizontalPadding)) {
                    AboutSection(title = "项目", backdrop = auroraBackdrop) {
                        ArrowPreference(
                            title = "开源许可",
                            summary = "AGPL-3.0 License",
                            onClick = {
                                openUrl(context, "https://www.gnu.org/licenses/agpl-3.0.en.html")
                            },
                        )
                        ArrowPreference(
                            title = "项目主页",
                            onClick = {
                                openUrl(context, "https://github.com/YUYEYU1412/Megurine-TE")
                            },
                        )
                    }
                }
            }
            item {
                Spacer(Modifier.height(12.dp))
                Box(Modifier.padding(horizontal = horizontalPadding)) {
                    AboutSection(title = "框架", backdrop = auroraBackdrop) {
                        ArrowPreference(
                            title = "Compose Miuix",
                            summary = "界面基础框架",
                            onClick = {
                                openUrl(context, "https://compose-miuix-ui.github.io/miuix/")
                            },
                        )
                        ArrowPreference(
                            title = "AndroidX Media3",
                            summary = "音频播放框架",
                            onClick = {
                                openUrl(context, "https://developer.android.com/media/media3")
                            },
                        )
                        ArrowPreference(
                            title = "OkHttp3",
                            summary = "网络连接框架",
                            onClick = {
                                openUrl(context, "https://okhttp.org/")
                            },
                        )
                    }
                }
            }
            item {
                Spacer(Modifier.height(12.dp))
                Box(Modifier.padding(horizontal = horizontalPadding)) {
                    AboutSection(title = "致谢", backdrop = auroraBackdrop) {
                        ArrowPreference(
                            title = "MusicFree",
                            summary = "音源服务提供",
                            onClick = {
                                openUrl(context, "https://github.com/maotoumao/MusicFree")
                            },
                        )
                        ArrowPreference(
                            title = "LISTEN.moe",
                            summary = "电台模式服务提供",
                            onClick = {
                                openUrl(context, "https://listen.moe/")
                            },
                        )
                        ArrowPreference(
                            title = "Melox",
                            summary = "部分 UI/UX 方案参考",
                            onClick = {
                                openUrl(context, "https://github.com/Inefy-03/Melox")
                            },
                        )
                        ArrowPreference(
                            title = "Halcyon",
                            summary = "部分 UI/UX 方案参考",
                            onClick = {
                                openUrl(context, "https://github.com/Kifranei/Halcyon")
                            },
                        )
                        ArrowPreference(
                            title = "Lyrico",
                            summary = "歌词插件服务支持",
                            onClick = {
                                openUrl(context, "https://github.com/Replica0110/Lyrico-Plugins")
                            },
                        )
                        ArrowPreference(
                            title = "Sonance",
                            summary = "高级音效算法提供",
                            onClick = {
                                openUrl(context, "https://github.com/gxslcl/Sonance")
                            },
                        )
                        ArrowPreference(
                            title = "bdFun",
                            summary = "专辑库设计方案参考",
                            onClick = {
                                openUrl(context, "https://github.com/QxTeak/bdFun")
                            },
                        )
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding)
                        .padding(top = 28.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_hyperify_mark),
                        contentDescription = null,
                        modifier = Modifier.width(200.dp),
                        colorFilter = ColorFilter.tint(scheme.onBackground),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "本应用是 Hyperify Project 的一部分",
                        modifier = Modifier.fillMaxWidth(),
                        color = scheme.onBackgroundVariant,
                        style = MiuixTheme.textStyles.subtitle,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
    )
}

@Composable
private fun rememberLogoBlend(): List<BlendColorEntry> {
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

@Composable
private fun AboutLogoIcon(
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    val advanced = LocalAdvancedMaterialEnabled.current
    if (advanced) {
        Image(
            imageVector = MiuixIcons.Symbol.Recording.toImageVector(),
            contentDescription = null,
            modifier = modifier.textureBlur(
                backdrop = backdrop,
                shape = RoundedCornerShape(24.dp),
                blurRadius = 150f,
                colors = BlurDefaults.blurColors(blendColors = rememberLogoBlend()),
                contentBlendMode = BlendMode.DstIn,
            ),
        )
    } else {
        Image(
            imageVector = MiuixIcons.Symbol.Recording.toImageVector(),
            contentDescription = null,
            colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onBackground),
            modifier = modifier,
        )
    }
}

@Composable
private fun AboutLogoTitle(
    text: String,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    val advanced = LocalAdvancedMaterialEnabled.current
    val logoBlend = rememberLogoBlend()
    Text(
        text = text,
        fontSize = 30.sp,
        fontWeight = FontWeight.Bold,
        color = MiuixTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = modifier.then(
            if (advanced) {
                Modifier.textureBlur(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(16.dp),
                    blurRadius = 150f,
                    colors = BlurDefaults.blurColors(blendColors = logoBlend),
                    contentBlendMode = BlendMode.DstIn,
                )
            } else {
                Modifier
            },
        ),
    )
}

@Composable
private fun AboutSection(
    title: String,
    backdrop: LayerBackdrop,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val advanced = LocalAdvancedMaterialEnabled.current
    val shape = rememberSquircleShape(20.dp)

    val tint = scheme.surfaceContainer.copy(alpha = 0.55f)

    Column(modifier = Modifier.fillMaxWidth()) {
        SmallTitle(text = title, modifier = Modifier.offset(x = (-15).dp))
        Card(
            cornerRadius = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (advanced) {
                        Modifier.drawBackdrop(
                            backdrop = backdrop,
                            shape = { shape },
                            effects = { blur(40f) },
                            onDrawSurface = { drawRect(color = tint) },
                        )
                    } else {
                        Modifier.background(color = tint, shape = shape)
                    }
                ),
            insideMargin = PaddingValues(0.dp),
            colors = CardDefaults.defaultColors(
                color = AppColors.Transparent,
                contentColor = scheme.onSurfaceContainer,
            ),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        }
    }
}

@Composable
private fun rememberSafeVersion(context: Context): String {
    return remember {
        try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }
}
