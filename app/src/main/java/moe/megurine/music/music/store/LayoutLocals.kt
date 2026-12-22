package moe.megurine.music.music.store

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.LayerBackdrop

val LocalFixedWallpaperBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

val LocalIsWideScreen = staticCompositionLocalOf { false }

val LocalRailContentInset = staticCompositionLocalOf<() -> Dp> { { 0.dp } }

val LocalRailObstructionStart = staticCompositionLocalOf<() -> Dp?> { { null } }
