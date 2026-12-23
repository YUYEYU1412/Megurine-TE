package moe.megurine.music.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.megurine.music.music.AutoEqProfile
import moe.megurine.music.music.AUTO_EQ_PROFILES
import moe.megurine.music.ui.basic.DialogTextField
import moe.megurine.music.ui.basic.rememberNativeTextFieldHandle
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val AutoEqCategories = listOf("全部", "入耳式", "头戴式", "耳塞式")
private val AutoEqCategoryKeys = listOf("", "in-ear", "over-ear", "earbud")

private fun AutoEqCategoryLabel(category: String): String = when (category) {
    "in-ear" -> "入耳式"
    "over-ear" -> "头戴式"
    "earbud" -> "耳塞式"
    else -> category
}

/** AutoEQ 耳机补偿曲线选择面板（数据来自 AutoEq 开源项目 oratory1990 Harman 目标）。 */
@Composable
fun AutoEqPresetSheet(
    visible: Boolean,
    currentProfile: String,
    onDismiss: () -> Unit,
    onSelect: (AutoEqProfile) -> Unit,
    backdrop: Backdrop? = null,
) {
    val haptic = LocalHapticFeedback.current
    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val fieldHandle = rememberNativeTextFieldHandle()
    var query by remember { mutableStateOf("") }
    var category by remember { mutableIntStateOf(0) }
    val filtered by remember(query, category) {
        derivedStateOf {
            val keywords = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            AUTO_EQ_PROFILES.filter { profile ->
                val categoryMatch = AutoEqCategoryKeys[category].isEmpty() ||
                    profile.category == AutoEqCategoryKeys[category]
                val keywordMatch = keywords.isEmpty() || keywords.all { word ->
                    profile.name.contains(word, ignoreCase = true) ||
                        AutoEqCategoryLabel(profile.category).contains(word, ignoreCase = true)
                }
                categoryMatch && keywordMatch
            }
        }
    }
    AppSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "AutoEQ 耳机补偿",
        backdrop = backdrop,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DialogTextField(
                value = query,
                onValueChange = { query = it },
                hint = "搜索耳机型号，例如 Sony / Moondrop / ATH-M50x",
                handle = fieldHandle,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            )
            GlassScrollableTabRow(
                tabs = AutoEqCategories,
                selectedIndex = category,
                onSelect = { category = it },
                backdrop = backdrop?.takeIf { advancedMaterial },
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                colors = GlassTabRowDefaults.primaryColors(),
            )
            Text(
                text = "共 ${filtered.size} 款耳机 · 自动匹配 32 段频响补偿",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                items(filtered, key = { it.category + "/" + it.name }) { profile ->
                    BasicComponent(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        title = profile.name,
                        summary = AutoEqCategoryLabel(profile.category),
                        titleColor = if (profile.name == currentProfile) {
                            BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.primary)
                        } else {
                            BasicComponentDefaults.titleColor()
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onSelect(profile)
                        },
                    )
                }
                if (filtered.isEmpty()) {
                    item {
                        Text(
                            text = "没有匹配的耳机型号，可尝试更短的关键词",
                            style = MiuixTheme.textStyles.subtitle,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 16.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
