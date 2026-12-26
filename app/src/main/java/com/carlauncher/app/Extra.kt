package com.carlauncher.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.File

private fun openUnit(ctx: Context, action: String, label: String) {
    try {
        ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        Toast.makeText(ctx, "$label nu e disponibil pe această unitate", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun ShortcutsPanel(modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Unitate", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UnitBtn("Setări") { openUnit(ctx, Settings.ACTION_SETTINGS, "Setările") }
            UnitBtn("Bluetooth") { openUnit(ctx, Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth") }
        }
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UnitBtn("Wi-Fi") { openUnit(ctx, Settings.ACTION_WIFI_SETTINGS, "Wi-Fi") }
            UnitBtn("Ecran") { openUnit(ctx, Settings.ACTION_DISPLAY_SETTINGS, "Ecranul") }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.UnitBtn(label: String, onClick: () -> Unit) {
    GlassTile(onClick, Modifier.weight(1f).fillMaxSize()) {
        Text(label, fontSize = 20.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    }
}

object Park {
    var running by mutableStateOf(false)
        private set
    var accumulated by mutableLongStateOf(0L)
        private set
    private var startedAt = 0L

    fun init(ctx: Context) {
        val p = ctx.applicationContext.getSharedPreferences("launcher", Context.MODE_PRIVATE)
        accumulated = p.getLong("park_acc", 0L)
        running = p.getBoolean("park_run", false)
        startedAt = if (running) p.getLong("park_start", System.currentTimeMillis()) else 0L
    }

    fun elapsed(): Long {
        val extra = if (running) (System.currentTimeMillis() - startedAt).coerceAtLeast(0L) else 0L
        return accumulated + extra
    }

    fun toggle(ctx: Context) {
        val now = System.currentTimeMillis()
        if (running) {
            accumulated += (now - startedAt).coerceAtLeast(0L)
            running = false
            startedAt = 0L
        } else {
            running = true
            startedAt = now
        }
        save(ctx)
    }

    fun reset(ctx: Context) {
        running = false
        accumulated = 0L
        startedAt = 0L
        save(ctx)
    }

    private fun save(ctx: Context) {
        ctx.applicationContext.getSharedPreferences("launcher", Context.MODE_PRIVATE).edit()
            .putLong("park_acc", accumulated)
            .putBoolean("park_run", running)
            .putLong("park_start", startedAt)
            .apply()
    }
}

@Composable
fun ParkPanel(modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val tick by produceState(0) {
        while (true) {
            delay(1000)
            value++
        }
    }
    val ms = if (tick >= 0) Park.elapsed() else 0L
    val total = ms / 1000L
    val h = total / 3600L
    val m = (total % 3600L) / 60L
    val s = total % 60L
    val label = if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    Column(
        modifier,
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (Park.running) "Parcare în curs" else "Parcare", fontSize = 18.sp, color = p.textDim)
        Text(label, fontSize = 42.sp, fontWeight = FontWeight.Light)
        Row(Modifier.fillMaxWidth().height(56.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassTile({ Park.toggle(ctx) }, Modifier.weight(1f).fillMaxSize(), highlight = Park.running) {
                Text(if (Park.running) "Oprește" else "Pornește", fontSize = 18.sp)
            }
            GlassTile({ Park.reset(ctx) }, Modifier.weight(1f).fillMaxSize()) {
                Text("Zero", fontSize = 18.sp)
            }
        }
    }
}

object Backup {
    var onExport: (() -> Unit)? = null
    var onImport: (() -> Unit)? = null

    fun writeTo(ctx: Context, uri: Uri) {
        try {
            Cfg.writeNow()
            Pages.writeNow()
            val root = JSONObject()
            root.put("kind", "launcher-auto")
            root.put("v", 1)
            val cfg = File(ctx.filesDir, "config.json")
            val layout = File(ctx.filesDir, "layout.json")
            root.put("config", if (cfg.exists()) JSONObject(cfg.readText()) else JSONObject())
            root.put("layout", if (layout.exists()) JSONObject(layout.readText()) else JSONObject())
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(root.toString().toByteArray()) }
            Pages.notice = "Backup salvat"
        } catch (_: Exception) {
            Pages.notice = "Nu am putut salva backup-ul"
        }
    }

    fun readFrom(ctx: Context, uri: Uri): Boolean {
        return try {
            val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: return false
            val root = JSONObject(text)
            if (root.optString("kind") != "launcher-auto") return false
            val cfg = root.optJSONObject("config") ?: return false
            val layout = root.optJSONObject("layout") ?: return false
            File(ctx.filesDir, "config.json").writeText(cfg.toString())
            File(ctx.filesDir, "layout.json").writeText(layout.toString())
            Cfg.reload(ctx)
            Pages.reload(ctx)
            true
        } catch (_: Exception) {
            false
        }
    }
}
