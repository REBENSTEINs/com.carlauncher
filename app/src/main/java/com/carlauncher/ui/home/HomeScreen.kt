package com.carlauncher.ui.home

import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlauncher.config.LauncherConfig
import com.carlauncher.ui.theme.toComposeColor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LaunchableApp(
    val label: String,
    val packageName: String
)

@Composable
fun HomeScreen(
    config: LauncherConfig,
    onOpenTheme: () -> Unit
) {
    val context = LocalContext.current
    val theme = config.theme
    val textColor = theme.textColor.toComposeColor()
    val accent = theme.accentColor.toComposeColor()
    val glass = Color.White.copy(alpha = theme.glassOpacity.coerceIn(0.15f, 0.55f))
    val shape = RoundedCornerShape(theme.cornerRadiusDp.dp)

    var now by remember { mutableStateOf(Date()) }
    var showApps by remember { mutableStateOf(false) }
    val apps = remember {
        loadLaunchableApps(context.packageManager)
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }

    val time = remember(now) {
        SimpleDateFormat("HH:mm", Locale("ro")).format(now)
    }
    val date = remember(now) {
        SimpleDateFormat("EEEE, d MMMM", Locale("ro")).format(now)
    }

    Box(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        if (!showApps) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .clip(shape)
                            .background(glass)
                            .padding(horizontal = 28.dp, vertical = 16.dp)
                    ) {
                        Text(
                            text = time,
                            color = textColor,
                            fontSize = (64 * theme.globalTextScale).sp,
                            fontWeight = FontWeight.Light
                        )
                        Text(
                            text = date.replaceFirstChar { it.titlecase(Locale("ro")) },
                            color = textColor.copy(alpha = 0.85f),
                            fontSize = (20 * theme.globalTextScale).sp
                        )
                    }
                    TextButton(onClick = onOpenTheme) {
                        Text("Temă", color = accent, fontSize = 18.sp)
                    }
                }

                Spacer(Modifier.height(24.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    HomeTile("Toate aplicațiile", accent, glass, shape, textColor) {
                        showApps = true
                    }
                    HomeTile("Setări", accent, glass, shape, textColor) {
                        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    HomeTile("Radio", accent, glass, shape, textColor) {
                        openFirst(
                            context,
                            listOf(
                                "com.android.fmradio",
                                "com.android.car.radio",
                                "com.syu.radio"
                            )
                        )
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Aplicații", color = textColor, fontSize = 28.sp)
                    Button(onClick = { showApps = false }) { Text("Înapoi") }
                }
                Spacer(Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(160.dp),
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(apps, key = { it.packageName }) { app ->
                        Box(
                            modifier = Modifier
                                .height(72.dp)
                                .clip(shape)
                                .background(glass)
                                .clickable {
                                    val launch = context.packageManager.getLaunchIntentForPackage(app.packageName)
                                    if (launch != null) {
                                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(launch)
                                    }
                                }
                                .padding(12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(app.label, color = textColor, fontSize = 16.sp, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTile(
    label: String,
    accent: Color,
    glass: Color,
    shape: RoundedCornerShape,
    textColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(180.dp)
            .height(88.dp)
            .clip(shape)
            .background(glass)
            .clickable(onClick = onClick)
            .padding(16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(label, color = textColor, fontSize = 18.sp, fontWeight = FontWeight.Medium)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .width(28.dp)
                .height(4.dp)
                .background(accent)
        )
    }
}

private fun loadLaunchableApps(pm: PackageManager): List<LaunchableApp> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .mapNotNull { info ->
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (label.isEmpty() || pkg == "com.carlauncher") null
            else LaunchableApp(label, pkg)
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase(Locale("ro")) }
}

private fun openFirst(context: android.content.Context, packages: List<String>) {
    for (pkg in packages) {
        val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: continue
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return
    }
    context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
