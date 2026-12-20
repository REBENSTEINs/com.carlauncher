package com.carlauncher.config

import org.json.JSONArray
import org.json.JSONObject

/**
 * Întreaga configurație a launcher-ului.
 * Serializare doar cu org.json (fără biblioteci noi).
 * schemaVersion permite migrări viitoare.
 */
data class LauncherConfig(
    val schemaVersion: Int = CURRENT_SCHEMA,
    val theme: ThemeConfig = ThemeConfig(),
    val background: BackgroundConfig = BackgroundConfig(),
    val presets: MutableList<PresetConfig> = mutableListOf(),
    val activePresetId: String? = null,
    // Pagini și widgeturi vor fi completate în 3B; aici le lăsăm goale dar serializabile
    val pages: MutableList<PageConfig> = mutableListOf()
) {
    companion object {
        const val CURRENT_SCHEMA = 1

        fun default(): LauncherConfig = LauncherConfig(
            pages = mutableListOf(
                PageConfig(id = "page_home", name = "Acasă")
            )
        )

        fun fromJson(json: JSONObject): LauncherConfig {
            val version = json.optInt("schemaVersion", 1)
            // Migrare viitoare: if (version < CURRENT_SCHEMA) { ... }
            return LauncherConfig(
                schemaVersion = version,
                theme = ThemeConfig.fromJson(json.optJSONObject("theme") ?: JSONObject()),
                background = BackgroundConfig.fromJson(json.optJSONObject("background") ?: JSONObject()),
                presets = json.optJSONArray("presets")?.let { arr ->
                    MutableList(arr.length()) { i ->
                        PresetConfig.fromJson(arr.getJSONObject(i))
                    }
                } ?: mutableListOf(),
                activePresetId = json.optString("activePresetId", null).takeIf { it.isNotBlank() },
                pages = json.optJSONArray("pages")?.let { arr ->
                    MutableList(arr.length()) { i ->
                        PageConfig.fromJson(arr.getJSONObject(i))
                    }
                } ?: mutableListOf(PageConfig(id = "page_home", name = "Acasă"))
            )
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("schemaVersion", schemaVersion)
        put("theme", theme.toJson())
        put("background", background.toJson())
        put("presets", JSONArray().apply {
            presets.forEach { put(it.toJson()) }
        })
        activePresetId?.let { put("activePresetId", it) }
        put("pages", JSONArray().apply {
            pages.forEach { put(it.toJson()) }
        })
    }
}

data class ThemeConfig(
    val backgroundColor: Long = 0xFF0D1117,          // ARGB
    val accentColor: Long = 0xFF58A6FF,
    val textColor: Long = 0xFFE6EDF3,
    val glassColor: Long = 0x33FFFFFF,               // sticlă semi-transparentă
    val glassOpacity: Float = 0.25f,                 // 0..1
    val cornerRadiusDp: Float = 16f,
    val spacingDp: Float = 12f,
    val fontFamily: String = "sans-serif",           // sistem
    val globalTextScale: Float = 1.0f,
    val iconSizeDp: Float = 48f,
    val iconShape: IconShape = IconShape.ROUNDED
) {
    enum class IconShape { CIRCLE, ROUNDED, ORIGINAL }

    fun toJson(): JSONObject = JSONObject().apply {
        put("backgroundColor", backgroundColor)
        put("accentColor", accentColor)
        put("textColor", textColor)
        put("glassColor", glassColor)
        put("glassOpacity", glassOpacity.toDouble())
        put("cornerRadiusDp", cornerRadiusDp.toDouble())
        put("spacingDp", spacingDp.toDouble())
        put("fontFamily", fontFamily)
        put("globalTextScale", globalTextScale.toDouble())
        put("iconSizeDp", iconSizeDp.toDouble())
        put("iconShape", iconShape.name)
    }

    companion object {
        fun fromJson(json: JSONObject): ThemeConfig = ThemeConfig(
            backgroundColor = json.optLong("backgroundColor", 0xFF0D1117),
            accentColor = json.optLong("accentColor", 0xFF58A6FF),
            textColor = json.optLong("textColor", 0xFFE6EDF3),
            glassColor = json.optLong("glassColor", 0x33FFFFFF),
            glassOpacity = json.optDouble("glassOpacity", 0.25).toFloat().coerceIn(0f, 1f),
            cornerRadiusDp = json.optDouble("cornerRadiusDp", 16.0).toFloat().coerceAtLeast(0f),
            spacingDp = json.optDouble("spacingDp", 12.0).toFloat().coerceAtLeast(0f),
            fontFamily = json.optString("fontFamily", "sans-serif"),
            globalTextScale = json.optDouble("globalTextScale", 1.0).toFloat().coerceIn(0.7f, 1.5f),
            iconSizeDp = json.optDouble("iconSizeDp", 48.0).toFloat().coerceIn(32f, 96f),
            iconShape = try {
                IconShape.valueOf(json.optString("iconShape", "ROUNDED"))
            } catch (_: Exception) {
                IconShape.ROUNDED
            }
        )
    }
}

data class BackgroundConfig(
    val type: BgType = BgType.GRADIENT,
    val solidColor: Long = 0xFF0D1117,
    val gradientStart: Long = 0xFF0D1117,
    val gradientEnd: Long = 0xFF161B22,
    val imageFileName: String? = null,               // nume fișier intern (copiat în filesDir)
    val blurRadius: Float = 0f,                      // 0..25
    val dimAmount: Float = 0.3f                      // 0..1 (întunecare)
) {
    enum class BgType { SOLID, GRADIENT, IMAGE }

    fun toJson(): JSONObject = JSONObject().apply {
        put("type", type.name)
        put("solidColor", solidColor)
        put("gradientStart", gradientStart)
        put("gradientEnd", gradientEnd)
        imageFileName?.let { put("imageFileName", it) }
        put("blurRadius", blurRadius.toDouble())
        put("dimAmount", dimAmount.toDouble())
    }

    companion object {
        fun fromJson(json: JSONObject): BackgroundConfig = BackgroundConfig(
            type = try {
                BgType.valueOf(json.optString("type", "GRADIENT"))
            } catch (_: Exception) {
                BgType.GRADIENT
            },
            solidColor = json.optLong("solidColor", 0xFF0D1117),
            gradientStart = json.optLong("gradientStart", 0xFF0D1117),
            gradientEnd = json.optLong("gradientEnd", 0xFF161B22),
            imageFileName = json.optString("imageFileName", null).takeIf { it.isNotBlank() },
            blurRadius = json.optDouble("blurRadius", 0.0).toFloat().coerceIn(0f, 25f),
            dimAmount = json.optDouble("dimAmount", 0.3).toFloat().coerceIn(0f, 1f)
        )
    }
}

data class PresetConfig(
    val id: String,
    val name: String,
    val configSnapshot: JSONObject,                  // snapshot complet al LauncherConfig (fără presets)
    val autoSwitch: AutoSwitch = AutoSwitch.NONE
) {
    enum class AutoSwitch { NONE, DAY_NIGHT, SPEED }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("configSnapshot", configSnapshot)
        put("autoSwitch", autoSwitch.name)
    }

    companion object {
        fun fromJson(json: JSONObject): PresetConfig = PresetConfig(
            id = json.optString("id", java.util.UUID.randomUUID().toString()),
            name = json.optString("name", "Preset"),
            configSnapshot = json.optJSONObject("configSnapshot") ?: JSONObject(),
            autoSwitch = try {
                AutoSwitch.valueOf(json.optString("autoSwitch", "NONE"))
            } catch (_: Exception) {
                AutoSwitch.NONE
            }
        )
    }
}

/** Minimal pentru 3A – va fi extins în 3B */
data class PageConfig(
    val id: String,
    val name: String = "Pagină",
    val widgets: MutableList<WidgetConfig> = mutableListOf()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("widgets", JSONArray().apply {
            widgets.forEach { put(it.toJson()) }
        })
    }

    companion object {
        fun fromJson(json: JSONObject): PageConfig = PageConfig(
            id = json.optString("id", java.util.UUID.randomUUID().toString()),
            name = json.optString("name", "Pagină"),
            widgets = json.optJSONArray("widgets")?.let { arr ->
                MutableList(arr.length()) { i ->
                    WidgetConfig.fromJson(arr.getJSONObject(i))
                }
            } ?: mutableListOf()
        )
    }
}

/** Stub pentru 3A – detaliat în 3B */
data class WidgetConfig(
    val id: String,
    val type: String = "empty",
    val col: Int = 0,
    val row: Int = 0,
    val colSpan: Int = 2,
    val rowSpan: Int = 2,
    val options: JSONObject = JSONObject()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type)
        put("col", col)
        put("row", row)
        put("colSpan", colSpan)
        put("rowSpan", rowSpan)
        put("options", options)
    }

    companion object {
        fun fromJson(json: JSONObject): WidgetConfig = WidgetConfig(
            id = json.optString("id", java.util.UUID.randomUUID().toString()),
            type = json.optString("type", "empty"),
            col = json.optInt("col", 0),
            row = json.optInt("row", 0),
            colSpan = json.optInt("colSpan", 2),
            rowSpan = json.optInt("rowSpan", 2),
            options = json.optJSONObject("options") ?: JSONObject()
        )
    }
}
