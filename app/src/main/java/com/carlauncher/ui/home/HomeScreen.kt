package com.carlauncher.ui.home

import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.carlauncher.config.ConfigManager
import com.carlauncher.config.LauncherConfig
import com.carlauncher.config.WidgetConfig
import com.carlauncher.ui.theme.toComposeColor
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val COLS = 8
private const val ROWS = 4

private val catalog = listOf(
    "clock" to "Ceas",
    "date" to "Dată",
    "apps" to "Toate aplicațiile",
    "settings" to "Setări",
    "radio" to "Radio",
    "text" to "Text liber"
)

data class LaunchableApp(val label: String, val packageName: String)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    configManager: ConfigManager,
    onOpenTheme: () -> Unit
) {
    val context = LocalContext.current
    var config by remember { mutableStateOf(configManager.getConfig()) }
    var editing by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var showApps by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(Date()) }

    LaunchedEffect(Unit) {
        if (config.pages.firstOrNull()?.widgets.isNullOrEmpty()) {
            configManager.update { seed(it) }
            config = configManager.getConfig()
        }
        while (true) {
            now = Date()
            delay(1000)
        }
    }

    val theme = config.theme
    val textColor = theme.textColor.toComposeColor()
    val accent = theme.accentColor.toComposeColor()
    val glass = Color.White.copy(alpha = theme.glassOpacity.coerceIn(0.12f, 0.6f))
    val shape = RoundedCornerShape(theme.cornerRadiusDp.dp)
    val page = config.pages.firstOrNull()
    val widgets = page?.widgets.orEmpty()
    val apps = remember { loadLaunchableApps(context.packageManager) }
    val time = remember(now) { SimpleDateFormat("HH:mm", Locale("ro")).format(now) }
    val date = remember(now) {
        SimpleDateFormat("EEEE, d MMMM", Locale("ro")).format(now)
            .replaceFirstChar { it.titlecase(Locale("ro")) }
    }

    fun save(nextWidgets: List<WidgetConfig>) {
        configManager.update { cfg ->
            val pages = cfg.pages.toMutableList()
            if (pages.isEmpty()) pages += com.carlauncher.config.PageConfig(id = "page_home", name = "Acasă")
            pages[0] = pages[0].copy(widgets = nextWidgets.toMutableList())
            cfg.copy(pages = pages)
        }
        config = configManager.getConfig()
    }

    Box(Modifier.fillMaxSize()) {
        if (showApps) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Aplicații", color = textColor, fontSize = 26.sp)
                    Button(onClick = { showApps = false }) { Text("Înapoi") }
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(170.dp),
                    contentPadding = PaddingValues(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(apps, key = { it.packageName }) { app ->
                        Box(
                            Modifier.height(72.dp).clip(shape).background(glass)
                                .combinedClickable {
                                    context.packageManager.getLaunchIntentForPackage(app.packageName)?.let {
                                        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(it)
                                    }
                                }.padding(12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) { Text(app.label, color = textColor, fontSize = 16.sp, maxLines = 2) }
                    }
                }
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)) {
                val cellW = maxWidth / COLS
                val cellH = if (editing) (maxHeight - 88.dp) / ROWS else maxHeight / ROWS
                widgets.forEach { widget ->
                    val label = widgetLabel(widget, time, date)
                    Box(
                        Modifier
                            .offset(cellW * widget.col, cellH * widget.row)
                            .size(cellW * widget.colSpan - 8.dp, cellH * widget.rowSpan - 8.dp)
                            .clip(shape)
                            .background(glass)
                            .border(
                                width = if (selectedId == widget.id) 2.dp else 0.dp,
                                color = accent,
                                shape = shape
                            )
                            .combinedClickable(
                                onClick = {
                                    if (editing) selectedId = widget.id
                                    else activate(context, widget) { showApps = true }
                                },
                                onLongClick = {
                                    editing = true
                                    selectedId = widget.id
                                }
                            )
                            .padding(12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            label,
                            color = textColor,
                            fontSize = if (widget.type == "clock") (42 * theme.globalTextScale).sp else (18 * theme.globalTextScale).sp,
                            fontWeight = if (widget.type == "clock") FontWeight.Light else FontWeight.Medium,
                            maxLines = 3
                        )
                    }
                }
            }

            Row(
                Modifier.align(Alignment.TopEnd).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(onClick = { editing = !editing; if (!editing) selectedId = null }) {
                    Text(if (editing) "Gata" else "Editează", color = accent, fontSize = 18.sp)
                }
                if (!editing) {
                    TextButton(onClick = onOpenTheme) {
                        Text("Temă", color = accent, fontSize = 18.sp)
                    }
                }
            }

            if (editing) {
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xCC000000)).padding(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { showAdd = !showAdd }) { Text("Adaugă") }
                        Button(onClick = {
                            val id = selectedId ?: return@Button
                            save(widgets.filter { it.id != id })
                            selectedId = null
                        }) { Text("Șterge") }
                        Button(onClick = { selectedId?.let { move(widgets, it, 0, -1)?.let(::save) } }) { Text("Sus") }
                        Button(onClick = { selectedId?.let { move(widgets, it, 0, 1)?.let(::save) } }) { Text("Jos") }
                        Button(onClick = { selectedId?.let { move(widgets, it, -1, 0)?.let(::save) } }) { Text("Stânga") }
                        Button(onClick = { selectedId?.let { move(widgets, it, 1, 0)?.let(::save) } }) { Text("Dreapta") }
                        Button(onClick = { selectedId?.let { resize(widgets, it, 1, 0)?.let(::save) } }) { Text("+Lat") }
                        Button(onClick = { selectedId?.let { resize(widgets, it, -1, 0)?.let(::save) } }) { Text("-Lat") }
                        Button(onClick = { selectedId?.let { resize(widgets, it, 0, 1)?.let(::save) } }) { Text("+Înalt") }
                        Button(onClick = { selectedId?.let { resize(widgets, it, 0, -1)?.let(::save) } }) { Text("-Înalt") }
                    }
                    if (showAdd) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                            catalog.forEach { (type, name) ->
                                TextButton(onClick = {
                                    val spot = firstFree(widgets) ?: return@TextButton
                                    val widget = WidgetConfig(
                                        id = UUID.randomUUID().toString(),
                                        type = type,
                                        col = spot.first,
                                        row = spot.second,
                                        colSpan = if (type == "clock") 3 else 2,
                                        rowSpan = if (type == "clock") 2 else 1,
                                        options = JSONObject().put("label", name)
                                    )
                                    if (!overlaps(widgets, widget)) {
                                        save(widgets + widget)
                                        selectedId = widget.id
                                        showAdd = false
                                    }
                                }) { Text(name, color = Color.White) }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun seed(cfg: LauncherConfig): LauncherConfig {
    val widgets = mutableListOf(
        WidgetConfig("w_clock", "clock", 0, 0, 4, 2, JSONObject().put("label", "Ceas")),
        WidgetConfig("w_date", "date", 0, 2, 4, 1, JSONObject().put("label", "Dată")),
        WidgetConfig("w_apps", "apps", 5, 0, 3, 1, JSONObject().put("label", "Toate aplicațiile")),
        WidgetConfig("w_settings", "settings", 5, 1, 3, 1, JSONObject().put("label", "Setări")),
        WidgetConfig("w_radio", "radio", 5, 2, 3, 1, JSONObject().put("label", "Radio"))
    )
    val pages = cfg.pages.toMutableList()
    if (pages.isEmpty()) pages += com.carlauncher.config.PageConfig("page_home", "Acasă")
    pages[0] = pages[0].copy(widgets = widgets)
    return cfg.copy(pages = pages)
}

private fun widgetLabel(widget: WidgetConfig, time: String, date: String): String {
    val custom = widget.options.optString("label", "")
    return when (widget.type) {
        "clock" -> time
        "date" -> date
        else -> if (custom.isNotBlank()) custom else widget.type
    }
}

private fun activate(context: android.content.Context, widget: WidgetConfig, openApps: () -> Unit) {
    when (widget.type) {
        "apps" -> openApps()
        "settings" -> context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        "radio" -> openFirst(context, listOf("com.android.fmradio", "com.android.car.radio", "com.syu.radio"))
    }
}

private fun move(widgets: List<WidgetConfig>, id: String, dx: Int, dy: Int): List<WidgetConfig>? {
    val current = widgets.find { it.id == id } ?: return null
    val next = current.copy(
        col = (current.col + dx).coerceIn(0, COLS - current.colSpan),
        row = (current.row + dy).coerceIn(0, ROWS - current.rowSpan)
    )
    if (next.col == current.col && next.row == current.row) return null
    if (overlaps(widgets.filter { it.id != id }, next)) return null
    return widgets.map { if (it.id == id) next else it }
}

private fun resize(widgets: List<WidgetConfig>, id: String, dw: Int, dh: Int): List<WidgetConfig>? {
    val current = widgets.find { it.id == id } ?: return null
    val next = current.copy(
        colSpan = (current.colSpan + dw).coerceIn(1, COLS - current.col),
        rowSpan = (current.rowSpan + dh).coerceIn(1, ROWS - current.row)
    )
    if (next.colSpan == current.colSpan && next.rowSpan == current.rowSpan) return null
    if (overlaps(widgets.filter { it.id != id }, next)) return null
    return widgets.map { if (it.id == id) next else it }
}

private fun overlaps(others: List<WidgetConfig>, widget: WidgetConfig): Boolean {
    return others.any { other ->
        widget.col < other.col + other.colSpan &&
            widget.col + widget.colSpan > other.col &&
            widget.row < other.row + other.rowSpan &&
            widget.row + widget.rowSpan > other.row
    }
}

private fun firstFree(widgets: List<WidgetConfig>): Pair<Int, Int>? {
    for (row in 0 until ROWS) {
        for (col in 0 until COLS - 1) {
            val probe = WidgetConfig("probe", "text", col, row, 2, 1)
            if (!overlaps(widgets, probe)) return col to row
        }
    }
    return null
}

private fun loadLaunchableApps(pm: PackageManager): List<LaunchableApp> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0).mapNotNull { info ->
        val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
        if (label.isEmpty() || pkg == "com.carlauncher") null else LaunchableApp(label, pkg)
    }.distinctBy { it.packageName }.sortedBy { it.label.lowercase(Locale("ro")) }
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
