package moe.megurine.music.ui.theme
import androidx.compose.runtime.ProvidableCompositionLocal
import top.yukonga.miuix.kmp.theme.Colors

internal val miuixLocalColors: ProvidableCompositionLocal<Colors> by lazy {
    @Suppress("UNCHECKED_CAST")
    (Class.forName("top.yukonga.miuix.kmp.theme.ColorsKt")
        .getMethod("getLocalColors")
        .invoke(null) as ProvidableCompositionLocal<Colors>)
}
