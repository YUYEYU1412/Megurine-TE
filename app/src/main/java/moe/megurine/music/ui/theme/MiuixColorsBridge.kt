package moe.megurine.music.ui.theme
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import top.yukonga.miuix.kmp.theme.Colors

internal val miuixLocalColors: ProvidableCompositionLocal<Colors> by lazy {
    @Suppress("UNCHECKED_CAST")
    (Class.forName("top.yukonga.miuix.kmp.theme.ColorsKt")
        .getMethod("getLocalColors")
        .invoke(null) as ProvidableCompositionLocal<Colors>)
}

internal object PopupPaletteOverride {
    var colors by mutableStateOf<Colors?>(null)
}
