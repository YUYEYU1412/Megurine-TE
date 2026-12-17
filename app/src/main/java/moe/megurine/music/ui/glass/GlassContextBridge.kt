package moe.megurine.music.ui.glass

internal val localGlassTopAppBarContext: Any? by lazy {
    Class.forName("top.yukonga.miuix.kmp.glass.internal.GlassHeaderContextKt")
        .getMethod("getLocalGlassHeaderContext")
        .invoke(null)
}
