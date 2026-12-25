package com.carlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.carlauncher.config.BackgroundConfig
import com.carlauncher.config.ConfigManager
import com.carlauncher.ui.home.HomeScreen
import com.carlauncher.ui.settings.ThemeEditorScreen
import com.carlauncher.ui.theme.toComposeColor

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val configManager = ConfigManager(applicationContext)
        setContent {
            var showEditor by remember { mutableStateOf(false) }
            var config by remember { mutableStateOf(configManager.getConfig()) }
            val bg = config.background
            val theme = config.theme

            val brush = when (bg.type) {
                BackgroundConfig.BgType.SOLID ->
                    Brush.verticalGradient(
                        listOf(bg.solidColor.toComposeColor(), bg.solidColor.toComposeColor())
                    )
                BackgroundConfig.BgType.GRADIENT ->
                    Brush.verticalGradient(
                        listOf(bg.gradientStart.toComposeColor(), bg.gradientEnd.toComposeColor())
                    )
                BackgroundConfig.BgType.IMAGE ->
                    Brush.verticalGradient(
                        listOf(
                            theme.backgroundColor.toComposeColor(),
                            theme.backgroundColor.toComposeColor()
                        )
                    )
            }

            MaterialTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(brush)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = bg.dimAmount))
                    )
                    if (showEditor) {
                        ThemeEditorScreen(
                            configManager = configManager,
                            onBack = {
                                config = configManager.getConfig()
                                showEditor = false
                            }
                        )
                    } else {
                        HomeScreen(
                            config = config,
                            onOpenTheme = { showEditor = true }
                        )
                    }
                }
            }
        }
    }
}
