@file:OptIn(ExperimentalFoundationApi::class)

package com.carlauncher.app

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Dim {
    val radius = 28.dp
    val gap = 20.dp
    val pad = 24.dp
}

enum class Accent(val label: String, val color: Color) {
    Albastru("Albastru", Color(0xFF4FC3F7)),
    Verde("Verde", Color(0xFF69F0AE)),
    Portocaliu("Portocaliu", Color(0xFFFFB74D)),
    Rosu("Roșu", Color(0xFFFF6B6B)),
    Violet("Violet", Color(0xFFB388FF)),
    Roz("Roz", Color(0xFFFF80AB)),
    Gri("Gri", Color(0xFFCFD8DC)),
}

@Immutable
data class Palette(
    val night: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val glass: Color,
    val glassHi: Color,
    val stroke: Color,
    val text: Color,
    val textDim: Color,
    val accent: Color,
    val radius: Dp,
)

val LocalPalette = staticCompositionLocalOf<Palette> { error("Palette missing") }

private fun a(v: Float): Float = v.coerceIn(0f, 1f)

fun buildPalette(night: Boolean, cfg: ThemeConfig): Palette {
    val base = Accent.entries.getOrElse(cfg.accent) { Accent.Albastru }.color
    val acc = if (cfg.customAccent != 0) Color(cfg.customAccent) else base
    val g = cfg.glass
    val o = cfg.outline
    return if (night) Palette(
        night = true,
        bgTop = Color(0xFF111A2B),
        bgBottom = Color(0xFF05080D),
        glass = Color.White.copy(alpha = a(0.06f * g)),
        glassHi = Color.White.copy(alpha = a(0.12f * g)),
        stroke = Color.White.copy(alpha = a(0.14f * o)),
        text = Color(0xFFF2F5F8),
        textDim = Color(0xFF9AA7B5),
        accent = acc,
        radius = cfg.radius.dp,
    ) else Palette(
        night = false,
        bgTop = Color(0xFFF4F7FB),
        bgBottom = Color(0xFFDCE3ED),
        glass = Color.White.copy(alpha = a(0.65f * g)),
        glassHi = Color.White.copy(alpha = a(0.90f * g)),
        stroke = Color.Black.copy(alpha = a(0.08f * o)),
        text = Color(0xFF10151B),
        textDim = Color(0xFF5B6773),
        accent = lerp(acc, Color.Black, 0.25f),
        radius = cfg.radius.dp,
    )
}

@Composable
fun LauncherTheme(night: Boolean, cfg: ThemeConfig, content: @Composable () -> Unit) {
    val p = remember(night, cfg) { buildPalette(night, cfg) }
    val scheme = remember(p) {
        if (night) darkColorScheme(
            primary = p.accent, onPrimary = Color.Black,
            background = p.bgBottom, onBackground = p.text,
            surface = p.bgBottom, onSurface = p.text,
            surfaceVariant = Color(0xFF18202A), onSurfaceVariant = p.text,
            secondaryContainer = p.accent.copy(alpha = 0.28f), onSecondaryContainer = p.text,
        ) else lightColorScheme(
            primary = p.accent, onPrimary = Color.White,
            background = p.bgBottom, onBackground = p.text,
            surface = p.bgBottom, onSurface = p.text,
            surfaceVariant = Color.White, onSurfaceVariant = p.text,
            secondaryContainer = p.accent.copy(alpha = 0.22f), onSecondaryContainer = p.text,
        )
    }
    val family = when (cfg.font) {
        1 -> FontFamily.Serif
        2 -> FontFamily.Monospace
        3 -> FontFamily.Cursive
        else -> FontFamily.Default
    }
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme) {
            ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = family), content)
        }
    }
}

@Composable
private fun GradientBg(p: Palette) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(p.bgTop, p.bgBottom)))
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(
                            p.accent.copy(alpha = if (p.night) 0.20f else 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.1f),
                        radius = size.width * 0.6f,
                    )
                )
            }
    )
}

@Composable
fun AppBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val p = LocalPalette.current
    val t = Cfg.theme
    val img by produceState<ImageBitmap?>(null, t.bgMode, t.bgImage) {
        value = if (t.bgMode == 2 && t.bgImage.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                try {
                    BitmapFactory.decodeFile(t.bgImage)?.asImageBitmap()
                } catch (e: Exception) {
                    null
                }
            }
        } else {
            null
        }
    }
    Box(modifier.fillMaxSize()) {
        when (t.bgMode) {
            1 -> Box(Modifier.fillMaxSize().background(Color(t.bgColor)))
            2 -> {
                val b = img
                if (b != null) {
                    Image(
                        bitmap = b,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                            .then(if (t.bgBlur > 0) Modifier.blur(t.bgBlur.dp) else Modifier),
                    )
                } else {
                    GradientBg(p)
                }
            }
            3 -> { }
            else -> GradientBg(p)
        }
        if ((t.bgMode == 2 || t.bgMode == 3) && t.bgDim > 0f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = t.bgDim)))
        }
        content()
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(p.radius)
    Box(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(p.glassHi, p.glass)))
            .border(1.dp, if (highlight) p.accent.copy(alpha = 0.65f) else p.stroke, shape)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun GlassTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    highlight: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(stiffness = 600f),
        label = "press",
    )
    GlassPanel(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        highlight = highlight,
        content = content,
    )
}
