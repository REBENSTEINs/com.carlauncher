package com.carlauncher.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@Immutable
data class ThemeConfig(
    val accent: Int = 0,
    val customAccent: Int = 0, // 0 = nefolosit, altfel culoare ARGB
    val themeMode: Int = 0, // 0 auto, 1 zi, 2 noapte
    val iconSize: Int = 88,
    val glass: Float = 1f, // opacitate panouri, 0..2
    val outline: Float = 1f, // contur, 0..2
    val radius: Int = 28, // rotunjire colțuri, dp
    val textScale: Float = 1f,
    val font: Int = 0, // 0 implicit, 1 serif, 2 monospace, 3 cursiv
    val bgMode: Int = 0, // 0 degrade, 1 culoare, 2 imagine, 3 transparent
    val bgColor: Int = 0xFF0B0F14.toInt(),
    val bgImage: String = "",
    val bgDim: Float = 0.3f,
    val bgBlur: Int = 0,
    val driveLockKmh: Int = 8,
    val speedLimitKmh: Int = 0,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("accent", accent)
        put("customAccent", customAccent)
        put("themeMode", themeMode)
        put("iconSize", iconSize)
        put("glass", glass.toDouble())
        put("outline", outline.toDouble())
        put("radius", radius)
        put("textScale", textScale.toDouble())
        put("font", font)
        put("bgMode", bgMode)
        put("bgColor", bgColor)
        put("bgImage", bgImage)
        put("bgDim", bgDim.toDouble())
        put("bgBlur", bgBlur)
        put("driveLockKmh", driveLockKmh)
        put("speedLimitKmh", speedLimitKmh)
    }

    companion object {
        fun fromJson(o: JSONObject): ThemeConfig {
            val d = ThemeConfig()
            return ThemeConfig(
                accent = o.optInt("accent", d.accent).coerceIn(0, Accent.entries.size - 1),
                customAccent = o.optInt("customAccent", 0),
                themeMode = o.optInt("themeMode", d.themeMode).coerceIn(0, 2),
                iconSize = o.optInt("iconSize", d.iconSize).coerceIn(48, 140),
                glass = o.optDouble("glass", d.glass.toDouble()).toFloat().coerceIn(0f, 2f),
                outline = o.optDouble("outline", d.outline.toDouble()).toFloat().coerceIn(0f, 2f),
                radius = o.optInt("radius", d.radius).coerceIn(0, 56),
                textScale = o.optDouble("textScale", d.textScale.toDouble()).toFloat().coerceIn(0.7f, 1.6f),
                font = o.optInt("font", d.font).coerceIn(0, 3),
                bgMode = o.optInt("bgMode", d.bgMode).coerceIn(0, 3),
                bgColor = o.optInt("bgColor", d.bgColor),
                bgImage = o.optString("bgImage", ""),
                bgDim = o.optDouble("bgDim", d.bgDim.toDouble()).toFloat().coerceIn(0f, 0.9f),
                bgBlur = o.optInt("bgBlur", d.bgBlur).coerceIn(0, 25),
                driveLockKmh = o.optInt("driveLockKmh", d.driveLockKmh).coerceIn(0, 80),
                speedLimitKmh = o.optInt("speedLimitKmh", d.speedLimitKmh).coerceIn(0, 240),
            )
        }
    }
}

@Immutable
data class Preset(val name: String, val theme: ThemeConfig)

/** Configurația aplicației, salvată în config.json (scriere atomică). */
object Cfg {
    var theme by mutableStateOf(ThemeConfig())
        private set
    var presets by mutableStateOf<List<Preset>>(emptyList())
        private set

    var onPickImage: (() -> Unit)? = null

    private var file: File? = null
    private val handler = Handler(Looper.getMainLooper())
    private val saver = Runnable { writeNow() }

    fun init(ctx: Context) {
        if (file != null) return
        val app = ctx.applicationContext
        val f = File(app.filesDir, "config.json")
        file = f
        var loaded = false
        if (f.exists()) {
            try {
                val root = JSONObject(f.readText())
                theme = ThemeConfig.fromJson(root.optJSONObject("theme") ?: JSONObject())
                val arr = root.optJSONArray("presets") ?: JSONArray()
                val list = mutableListOf<Preset>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val n = o.optString("name", "")
                    if (n.isNotBlank()) {
                        list.add(Preset(n, ThemeConfig.fromJson(o.optJSONObject("theme") ?: JSONObject())))
                    }
                }
                presets = list
                loaded = true
            } catch (e: Exception) {
                try { f.renameTo(File(app.filesDir, "config.bad.json")) } catch (_: Exception) { }
            }
        }
        if (!loaded) {
            // migrare din setările vechi
            val p = app.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            theme = ThemeConfig(
                accent = p.getInt("accent", 0).coerceIn(0, Accent.entries.size - 1),
                themeMode = p.getInt("theme", 0).coerceIn(0, 2),
                iconSize = p.getInt("icon", 88).coerceIn(48, 140),
            )
            presets = defaultPresets()
            writeNow()
        }
    }

    private fun defaultPresets(): List<Preset> = listOf(
        Preset("Noapte", ThemeConfig(themeMode = 2)),
        Preset("Zi", ThemeConfig(themeMode = 1)),
        Preset("Transparent", ThemeConfig(themeMode = 2, glass = 0.5f, bgMode = 3, bgDim = 0.35f)),
    )

    fun update(block: ThemeConfig.() -> ThemeConfig) {
        theme = theme.block()
        scheduleSave()
    }

    private fun scheduleSave() {
        handler.removeCallbacks(saver)
        handler.postDelayed(saver, 400L)
    }

    fun reload(ctx: Context) {
        file = null
        init(ctx)
    }

    fun writeNow() {
        val f = file ?: return
        try {
            val root = JSONObject()
            root.put("v", 1)
            root.put("theme", theme.toJson())
            val arr = JSONArray()
            presets.forEach { arr.put(JSONObject().put("name", it.name).put("theme", it.theme.toJson())) }
            root.put("presets", arr)
            val tmp = File(f.parentFile, "config.json.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(f)) {
                f.writeText(root.toString())
                tmp.delete()
            }
        } catch (_: Exception) { }
    }

    // ---------- Presetări ----------

    fun savePreset(name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        presets = (presets.filter { it.name != n } + Preset(n, theme)).takeLast(20)
        writeNow()
    }

    fun applyPreset(name: String) {
        val pr = presets.firstOrNull { it.name == name } ?: return
        var t = pr.theme
        if (t.bgMode == 2 && !File(t.bgImage).exists()) t = t.copy(bgMode = 0, bgImage = "")
        theme = t
        scheduleSave()
    }

    fun deletePreset(name: String) {
        presets = presets.filter { it.name != name }
        writeNow()
        cleanupImages()
    }

    fun renamePreset(old: String, new: String): Boolean {
        val n = new.trim()
        if (n.isEmpty() || presets.any { it.name == n }) return false
        presets = presets.map { if (it.name == old) it.copy(name = n) else it }
        writeNow()
        return true
    }

    // ---------- Imagine de fundal ----------

    fun importImage(ctx: Context, uri: Uri) {
        val app = ctx.applicationContext
        Thread {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 1280 && bounds.outHeight / (sample * 2) >= 720) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = app.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: return@Thread
                val longSide = maxOf(bmp.width, bmp.height)
                val scaled = if (longSide > 1920) {
                    val s = 1920f / longSide
                    Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt(), (bmp.height * s).toInt(), true)
                } else {
                    bmp
                }
                val dest = File(app.filesDir, "bg_${System.currentTimeMillis()}.jpg")
                dest.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                update { copy(bgImage = dest.absolutePath, bgMode = 2) }
                cleanupImages()
            } catch (e: Exception) {
                // ignorat
            } catch (e: OutOfMemoryError) {
                // imagine prea mare
            }
        }.start()
    }

    private fun cleanupImages() {
        val dir = file?.parentFile ?: return
        val keep = (listOf(theme.bgImage) + presets.map { it.theme.bgImage }).toSet()
        dir.listFiles()?.forEach { f ->
            if (f.name.startsWith("bg_") && f.absolutePath !in keep) f.delete()
        }
    }
}
