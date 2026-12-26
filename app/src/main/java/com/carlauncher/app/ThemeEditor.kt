@file:OptIn(ExperimentalMaterial3Api::class)

package com.carlauncher.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun ThemeEditorScreen(vm: LauncherViewModel) {
    var tab by remember { mutableIntStateOf(0) }
    val t = Cfg.theme
    Column(Modifier.fillMaxSize().padding(Dim.pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            GlassTile({ vm.screen = Screen.Settings }, Modifier.width(150.dp).height(68.dp)) {
                Text("‹ Înapoi", fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
            listOf("Culori", "Panouri", "Text", "Fundal", "Presetări").forEachIndexed { i, n ->
                FilterChip(tab == i, { tab = i }, { Text(n, fontSize = 18.sp) })
            }
        }
        GlassPanel(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (tab) {
                    0 -> ColorsTab(t)
                    1 -> PanelsTab(t)
                    2 -> TextTab(t)
                    3 -> BackgroundTab(t)
                    else -> PresetsTab()
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun Chips(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        options.forEachIndexed { i, n ->
            FilterChip(selected == i, { onSelect(i) }, { Text(n, fontSize = 18.sp) })
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 20.sp)
            Text(display, fontSize = 20.sp, color = LocalPalette.current.accent)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun ColorSliders(argb: Int, onChange: (Int) -> Unit) {
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    fun pack(rr: Int, gg: Int, bb: Int): Int = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
    SliderRow("Roșu", r.toFloat(), 0f..255f, "$r") { onChange(pack(it.roundToInt(), g, b)) }
    SliderRow("Verde", g.toFloat(), 0f..255f, "$g") { onChange(pack(r, it.roundToInt(), b)) }
    SliderRow("Albastru", b.toFloat(), 0f..255f, "$b") { onChange(pack(r, g, it.roundToInt())) }
}

@Composable
private fun AccentPicker(t: ThemeConfig) {
    val p = LocalPalette.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Accent.entries.forEachIndexed { i, a ->
            val sel = t.customAccent == 0 && t.accent == i
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(a.color)
                    .then(if (sel) Modifier.border(4.dp, p.text, CircleShape) else Modifier)
                    .clickable { Cfg.update { copy(accent = i, customAccent = 0) } }
            )
        }
        Box(
            Modifier.size(48.dp).clip(CircleShape)
                .background(
                    Brush.sweepGradient(
                        listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                    )
                )
                .then(if (t.customAccent != 0) Modifier.border(4.dp, p.text, CircleShape) else Modifier)
                .clickable {
                    if (t.customAccent == 0) {
                        val c = Accent.entries.getOrElse(t.accent) { Accent.Albastru }.color.toArgb()
                        Cfg.update { copy(customAccent = c) }
                    }
                }
        )
    }
    if (t.customAccent != 0) {
        ColorSliders(t.customAccent) { c -> Cfg.update { copy(customAccent = c) } }
    }
}

@Composable
private fun ColorsTab(t: ThemeConfig) {
    Title("Culoare accent")
    AccentPicker(t)
    Title("Temă")
    Chips(listOf("Auto (zi/noapte)", "Zi", "Noapte"), t.themeMode) { m -> Cfg.update { copy(themeMode = m) } }
    SliderRow("Mărime pictograme", t.iconSize.toFloat(), 56f..128f, "${t.iconSize} dp") { v ->
        Cfg.update { copy(iconSize = v.roundToInt()) }
    }
    Title("Condus")
    SliderRow(
        "Blocare editare",
        t.driveLockKmh.toFloat(),
        0f..40f,
        if (t.driveLockKmh == 0) "oprită" else "peste ${t.driveLockKmh} km/h",
    ) { v -> Cfg.update { copy(driveLockKmh = v.roundToInt()) } }
    SliderRow(
        "Limită viteză",
        t.speedLimitKmh.toFloat(),
        0f..180f,
        if (t.speedLimitKmh == 0) "oprită" else "${t.speedLimitKmh} km/h",
    ) { v -> Cfg.update { copy(speedLimitKmh = v.roundToInt()) } }
}

@Composable
private fun GlassSlider(t: ThemeConfig) {
    SliderRow("Opacitate panouri", t.glass, 0f..2f, "${(t.glass * 100).roundToInt()}%") { v ->
        Cfg.update { copy(glass = v) }
    }
}

@Composable
private fun PanelsTab(t: ThemeConfig) {
    GlassSlider(t)
    SliderRow("Contur", t.outline, 0f..2f, "${(t.outline * 100).roundToInt()}%") { v ->
        Cfg.update { copy(outline = v) }
    }
    SliderRow("Rotunjire colțuri", t.radius.toFloat(), 0f..56f, "${t.radius} dp") { v ->
        Cfg.update { copy(radius = v.roundToInt()) }
    }
    Title("Previzualizare")
    GlassPanel(Modifier.fillMaxWidth().height(90.dp)) {
        Text("Exemplu de panou", fontSize = 22.sp)
    }
}

@Composable
private fun TextTab(t: ThemeConfig) {
    SliderRow("Mărime text", t.textScale, 0.7f..1.6f, "${(t.textScale * 100).roundToInt()}%") { v ->
        Cfg.update { copy(textScale = v) }
    }
    Title("Font")
    Chips(listOf("Implicit", "Serif", "Monospace", "Cursiv"), t.font) { f -> Cfg.update { copy(font = f) } }
    Text("Exemplu: Viteză 120 km/h", fontSize = 28.sp)
}

@Composable
private fun BackgroundTab(t: ThemeConfig) {
    val p = LocalPalette.current
    Title("Tip fundal")
    Chips(listOf("Degrade", "Culoare", "Imagine", "Transparent"), t.bgMode) { m ->
        Cfg.update { copy(bgMode = m) }
    }
    when (t.bgMode) {
        1 -> {
            val swatches = listOf(
                0xFF0B0F14, 0xFF000000, 0xFF1C1F24, 0xFF0D1B2A,
                0xFF0B1F17, 0xFF1A1030, 0xFFEFF2F6, 0xFF9AA7B5,
            ).map { it.toInt() }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                swatches.forEach { c ->
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(Color(c))
                            .border(if (t.bgColor == c) 4.dp else 1.dp, p.text, CircleShape)
                            .clickable { Cfg.update { copy(bgColor = c) } }
                    )
                }
            }
            ColorSliders(t.bgColor) { c -> Cfg.update { copy(bgColor = c) } }
        }
        2 -> {
            GlassTile(
                { Cfg.onPickImage?.invoke() },
                Modifier.width(300.dp).height(64.dp),
                highlight = true,
            ) { Text("Alege imagine din galerie", fontSize = 18.sp) }
            Text(
                if (t.bgImage.isEmpty()) "Nicio imagine aleasă" else "Imagine setată",
                fontSize = 16.sp, color = p.textDim,
            )
            SliderRow("Întunecare", t.bgDim, 0f..0.9f, "${(t.bgDim * 100).roundToInt()}%") { v ->
                Cfg.update { copy(bgDim = v) }
            }
            SliderRow("Estompare", t.bgBlur.toFloat(), 0f..25f, "${t.bgBlur}") { v ->
                Cfg.update { copy(bgBlur = v.roundToInt()) }
            }
        }
        3 -> {
            Text(
                "Arată fundalul sistemului unității în spatele launcherului. " +
                    "Dacă ecranul rămâne negru, firmware-ul nu permite asta: folosește „Imagine”.",
                fontSize = 16.sp, color = p.textDim,
            )
            SliderRow("Întunecare fundal", t.bgDim, 0f..0.9f, "${(t.bgDim * 100).roundToInt()}%") { v ->
                Cfg.update { copy(bgDim = v) }
            }
            GlassSlider(t)
        }
        else -> Text("Fundal degrade în culorile temei.", fontSize = 16.sp, color = p.textDim)
    }
}

@Composable
private fun PresetBtn(label: String, onClick: () -> Unit) {
    GlassTile(onClick, Modifier.width(190.dp).height(60.dp)) { Text(label, fontSize = 17.sp) }
}

@Composable
private fun PresetsTab() {
    val p = LocalPalette.current
    var selected by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    Title("Presetări salvate")
    if (Cfg.presets.isEmpty()) {
        Text("Nu ai nicio presetare.", fontSize = 16.sp, color = p.textDim)
    }
    Cfg.presets.forEach { pr ->
        val sel = selected == pr.name
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(if (sel) p.accent.copy(alpha = 0.2f) else Color.Transparent)
                .clickable { selected = pr.name; name = pr.name }
                .padding(14.dp)
        ) {
            Text(pr.name, fontSize = 22.sp, color = if (sel) p.accent else p.text)
        }
    }
    OutlinedTextField(
        value = name,
        onValueChange = { name = it.take(24) },
        singleLine = true,
        label = { Text("Nume presetare") },
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PresetBtn("Aplică") { selected?.let { Cfg.applyPreset(it) } }
        PresetBtn("Salvează curent") {
            if (name.isNotBlank()) {
                Cfg.savePreset(name)
                selected = name.trim()
            }
        }
        PresetBtn("Redenumește") {
            val s = selected
            if (s != null && name.isNotBlank() && Cfg.renamePreset(s, name)) selected = name.trim()
        }
        PresetBtn("Șterge") {
            selected?.let { Cfg.deletePreset(it) }
            selected = null
        }
    }
}
