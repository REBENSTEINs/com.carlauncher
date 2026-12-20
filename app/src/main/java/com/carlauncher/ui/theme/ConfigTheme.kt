package com.carlauncher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.carlauncher.config.ThemeConfig

fun Long.toComposeColor(): Color = Color(this)

@Composable
@ReadOnlyComposable
fun ThemeConfig.toColors(): ConfigColors = ConfigColors(
    background = backgroundColor.toComposeColor(),
    accent = accentColor.toComposeColor(),
    text = textColor.toComposeColor(),
    glass = glassColor.toComposeColor().copy(alpha = glassOpacity)
)

data class ConfigColors(
    val background: Color,
    val accent: Color,
    val text: Color,
    val glass: Color
)
