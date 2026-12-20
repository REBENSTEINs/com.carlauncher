package com.carlauncher.config

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class ConfigManager(private val context: Context) {

    private val configFile: File
        get() = File(context.filesDir, "launcher_config.json")

    private val lock = Any()

    @Volatile
    private var cached: LauncherConfig? = null

    fun getConfig(): LauncherConfig {
        cached?.let { return it }
        synchronized(lock) {
            cached?.let { return it }
            val loaded = loadFromDisk()
            cached = loaded
            return loaded
        }
    }

    fun update(transform: (LauncherConfig) -> LauncherConfig) {
        synchronized(lock) {
            val current = getConfig()
            val newConfig = transform(current)
            saveAtomic(newConfig)
            cached = newConfig
        }
    }

    fun replaceEntire(config: LauncherConfig) {
        synchronized(lock) {
            saveAtomic(config)
            cached = config
        }
    }

    private fun loadFromDisk(): LauncherConfig {
        return try {
            if (!configFile.exists()) {
                Log.i(TAG, "Fișier config inexistent → defaults")
                return LauncherConfig.default().also { saveAtomic(it) }
            }
            val text = configFile.readText(Charsets.UTF_8)
            if (text.isBlank()) {
                Log.w(TAG, "Fișier config gol → defaults")
                return LauncherConfig.default()
            }
            val json = JSONObject(text)
            LauncherConfig.fromJson(json)
        } catch (e: Exception) {
            Log.e(TAG, "Eroare la citire/parsare config → defaults", e)
            LauncherConfig.default()
        }
    }

    private fun saveAtomic(config: LauncherConfig) {
        try {
            val tmp = File(context.filesDir, "launcher_config.json.tmp")
            FileOutputStream(tmp).use { fos ->
                fos.write(config.toJson().toString(2).toByteArray(Charsets.UTF_8))
                fos.fd.sync()
            }
            if (!tmp.renameTo(configFile)) {
                // fallback pe unele firmware-uri
                tmp.copyTo(configFile, overwrite = true)
                tmp.delete()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Eroare la scriere atomică config", e)
            // nu aruncăm – UI-ul rămâne cu cache-ul vechi
        }
    }

    // ---------- Presets helpers ----------

    fun saveCurrentAsPreset(name: String, autoSwitch: PresetConfig.AutoSwitch = PresetConfig.AutoSwitch.NONE): String {
        val id = UUID.randomUUID().toString()
        update { cfg ->
            val snapshot = cfg.toJson().apply {
                remove("presets")
                remove("activePresetId")
            }
            val preset = PresetConfig(id, name, snapshot, autoSwitch)
            cfg.copy(presets = (cfg.presets + preset).toMutableList())
        }
        return id
    }

    fun applyPreset(presetId: String) {
        update { cfg ->
            val preset = cfg.presets.find { it.id == presetId } ?: return@update cfg
            val restored = LauncherConfig.fromJson(preset.configSnapshot)
            restored.copy(
                presets = cfg.presets,
                activePresetId = presetId
            )
        }
    }

    fun renamePreset(presetId: String, newName: String) {
        update { cfg ->
            cfg.copy(presets = cfg.presets.map {
                if (it.id == presetId) it.copy(name = newName) else it
            }.toMutableList())
        }
    }

    fun deletePreset(presetId: String) {
        update { cfg ->
            cfg.copy(
                presets = cfg.presets.filter { it.id != presetId }.toMutableList(),
                activePresetId = if (cfg.activePresetId == presetId) null else cfg.activePresetId
            )
        }
    }

    companion object {
        private const val TAG = "ConfigManager"
    }
}
