package com.carlauncher.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlauncher.config.BackgroundConfig
import com.carlauncher.config.ConfigManager
import com.carlauncher.config.PresetConfig
import com.carlauncher.config.ThemeConfig
import com.carlauncher.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeEditorScreen(
    configManager: ConfigManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var config by remember { mutableStateOf(configManager.getConfig()) }
    val theme = config.theme
    val bg = config.background

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val fileName = copyImageToAppStorage(context, uri)
            if (fileName != null) {
                configManager.update {
                    it.copy(
                        background = it.background.copy(
                            type = BackgroundConfig.BgType.IMAGE,
                            imageFileName = fileName
                        )
                    )
                }
                config = configManager.getConfig()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Editor temă și fundal") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Înapoi") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SectionTitle("Temă globală")

            ColorRow("Fundal", theme.backgroundColor) { newColor ->
                configManager.update { it.copy(theme = it.theme.copy(backgroundColor = newColor)) }
                config = configManager.getConfig()
            }
            ColorRow("Accent", theme.accentColor) { newColor ->
                configManager.update { it.copy(theme = it.theme.copy(accentColor = newColor)) }
                config = configManager.getConfig()
            }
            ColorRow("Text", theme.textColor) { newColor ->
                configManager.update { it.copy(theme = it.theme.copy(textColor = newColor)) }
                config = configManager.getConfig()
            }

            SliderRow("Opacitate sticlă", theme.glassOpacity, 0f, 1f) { v ->
                configManager.update { it.copy(theme = it.theme.copy(glassOpacity = v)) }
                config = configManager.getConfig()
            }
            SliderRow("Rotunjire colțuri (dp)", theme.cornerRadiusDp, 0f, 40f) { v ->
                configManager.update { it.copy(theme = it.theme.copy(cornerRadiusDp = v)) }
                config = configManager.getConfig()
            }
            SliderRow("Spațiere (dp)", theme.spacingDp, 4f, 32f) { v ->
                configManager.update { it.copy(theme = it.theme.copy(spacingDp = v)) }
                config = configManager.getConfig()
            }
            SliderRow("Scală text global", theme.globalTextScale, 0.7f, 1.5f) { v ->
                configManager.update { it.copy(theme = it.theme.copy(globalTextScale = v)) }
                config = configManager.getConfig()
            }
            SliderRow("Mărime pictograme (dp)", theme.iconSizeDp, 32f, 96f) { v ->
                configManager.update { it.copy(theme = it.theme.copy(iconSizeDp = v)) }
                config = configManager.getConfig()
            }

            Text("Formă pictograme", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeConfig.IconShape.entries.forEach { shape ->
                    FilterChip(
                        selected = theme.iconShape == shape,
                        onClick = {
                            configManager.update { it.copy(theme = it.theme.copy(iconShape = shape)) }
                            config = configManager.getConfig()
                        },
                        label = {
                            Text(
                                when (shape) {
                                    ThemeConfig.IconShape.CIRCLE -> "Cerc"
                                    ThemeConfig.IconShape.ROUNDED -> "Rotunjit"
                                    ThemeConfig.IconShape.ORIGINAL -> "Original"
                                }
                            )
                        }
                    )
                }
            }

            SectionTitle("Fundal")

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    BackgroundConfig.BgType.SOLID to "Culoare",
                    BackgroundConfig.BgType.GRADIENT to "Gradient",
                    BackgroundConfig.BgType.IMAGE to "Imagine"
                ).forEach { (type, label) ->
                    FilterChip(
                        selected = bg.type == type,
                        onClick = {
                            configManager.update { it.copy(background = it.background.copy(type = type)) }
                            config = configManager.getConfig()
                        },
                        label = { Text(label) }
                    )
                }
            }

            when (bg.type) {
                BackgroundConfig.BgType.SOLID -> {
                    ColorRow("Culoare solidă", bg.solidColor) { c ->
                        configManager.update { it.copy(background = it.background.copy(solidColor = c)) }
                        config = configManager.getConfig()
                    }
                }
                BackgroundConfig.BgType.GRADIENT -> {
                    ColorRow("Gradient start", bg.gradientStart) { c ->
                        configManager.update { it.copy(background = it.background.copy(gradientStart = c)) }
                        config = configManager.getConfig()
                    }
                    ColorRow("Gradient end", bg.gradientEnd) { c ->
                        configManager.update { it.copy(background = it.background.copy(gradientEnd = c)) }
                        config = configManager.getConfig()
                    }
                }
                BackgroundConfig.BgType.IMAGE -> {
                    Button(onClick = { imagePicker.launch(arrayOf("image/*")) }) {
                        Text(if (bg.imageFileName != null) "Schimbă imaginea" else "Alege imagine din galerie")
                    }
                    if (bg.imageFileName != null) {
                        Text("Imagine activă: ${bg.imageFileName}", fontSize = 12.sp)
                    }
                }
            }

            SliderRow("Estompare (salvat, desenat mai târziu)", bg.blurRadius, 0f, 25f) { v ->
                configManager.update { it.copy(background = it.background.copy(blurRadius = v)) }
                config = configManager.getConfig()
            }
            SliderRow("Întunecare", bg.dimAmount, 0f, 1f) { v ->
                configManager.update { it.copy(background = it.background.copy(dimAmount = v)) }
                config = configManager.getConfig()
            }

            SectionTitle("Preseturi")

            config.presets.forEach { preset ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(preset.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            when (preset.autoSwitch) {
                                PresetConfig.AutoSwitch.NONE -> "Manual"
                                PresetConfig.AutoSwitch.DAY_NIGHT -> "Zi/Noapte"
                                PresetConfig.AutoSwitch.SPEED -> "După viteză"
                            },
                            fontSize = 12.sp
                        )
                    }
                    Row {
                        TextButton(onClick = {
                            configManager.applyPreset(preset.id)
                            config = configManager.getConfig()
                        }) { Text("Aplică") }
                        TextButton(onClick = {
                            configManager.deletePreset(preset.id)
                            config = configManager.getConfig()
                        }) { Text("Șterge") }
                    }
                }
            }

            var newPresetName by remember { mutableStateOf("") }
            OutlinedTextField(
                value = newPresetName,
                onValueChange = { newPresetName = it },
                label = { Text("Nume preset nou") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (newPresetName.isNotBlank()) {
                        configManager.saveCurrentAsPreset(newPresetName.trim())
                        newPresetName = ""
                        config = configManager.getConfig()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Salvează configurația curentă ca preset")
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun ColorRow(label: String, colorLong: Long, onColor: (Long) -> Unit) {
    val presets = listOf(
        0xFF0D1117, 0xFF161B22, 0xFF21262D, 0xFF58A6FF,
        0xFF3FB950, 0xFFF78166, 0xFFD2A8FF, 0xFFE6EDF3
    )
    Column {
        Text(label)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { c ->
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(c.toComposeColor())
                        .border(
                            width = if (c == colorLong) 3.dp else 1.dp,
                            color = if (c == colorLong) Color.White else Color.Gray,
                            shape = CircleShape
                        )
                        .clickable { onColor(c) }
                )
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    onValue: (Float) -> Unit
) {
    Column {
        Text("$label: ${"%.1f".format(value)}")
        Slider(
            value = value,
            onValueChange = onValue,
            valueRange = min..max,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private suspend fun copyImageToAppStorage(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        try {
            val name = "bg_${UUID.randomUUID()}.jpg"
            val dest = File(context.filesDir, name)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            name
        } catch (_: Exception) {
            null
        }
    }
