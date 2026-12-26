package com.carlauncher.app

import android.Manifest
import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class Screen { Home, Drawer, Settings, Theme }

@Immutable
data class AppInfo(
    val label: String,
    val pkg: String,
    val component: ComponentName,
    val icon: ImageBitmap,
)

val KNOWN_NAV = listOf(
    "com.google.android.apps.maps", "com.waze", "com.sygic.aura", "com.sygic.truck",
    "com.here.app.maps", "app.organicmaps", "com.mapfactor.navigator", "com.tomtom.gplay.navapp",
)

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    var apps by mutableStateOf<List<AppInfo>>(emptyList()); private set
    var screen by mutableStateOf(Screen.Home)
    var navPkg by mutableStateOf(prefs.getString("nav", null)); private set
    var favs by mutableStateOf(prefs.getString("favs", "")!!.split(",").filter { it.isNotBlank() }); private set
    val iconSize: Int get() = Cfg.theme.iconSize
    val themeMode: Int get() = Cfg.theme.themeMode
    val accent: Int get() = Cfg.theme.accent

    init { load() }

    fun load() {
        viewModelScope.launch(Dispatchers.Default) {
            val ctx = getApplication<Application>()
            val pm = ctx.packageManager
            val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            apps = pm.queryIntentActivities(q, 0)
                .filter { it.activityInfo.packageName != ctx.packageName }
                .map { ri ->
                    AppInfo(
                        label = ri.loadLabel(pm).toString(),
                        pkg = ri.activityInfo.packageName,
                        component = ComponentName(ri.activityInfo.packageName, ri.activityInfo.name),
                        icon = ri.loadIcon(pm).toBitmap(128, 128).asImageBitmap(),
                    )
                }
                .distinctBy { it.pkg }
                .sortedBy { it.label.lowercase() }
        }
    }

    fun setNav(pkg: String) { navPkg = pkg; prefs.edit().putString("nav", pkg).apply() }
    fun changeIconSize(v: Int) { Cfg.update { copy(iconSize = v) } }
    fun changeAccent(i: Int) { Cfg.update { copy(accent = i, customAccent = 0) } }
    fun setTheme(v: Int) { Cfg.update { copy(themeMode = v) } }
    fun toggleFav(pkg: String) {
        favs = if (pkg in favs) favs - pkg else favs + pkg
        prefs.edit().putString("favs", favs.joinToString(",")).apply()
    }
}

class MainActivity : ComponentActivity() {
    private val vm: LauncherViewModel by viewModels()
    private lateinit var media: MediaWatcher

    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { vm.load() }
    }

    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val ok = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        Live.locationGranted = ok
        if (ok) startTracker()
    }
        private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) Cfg.importImage(applicationContext, uri)
    }

    private val exporter = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) Backup.writeTo(applicationContext, uri)
    }

    private val importer = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            Pages.notice = if (Backup.readFrom(applicationContext, uri)) "Backup restaurat" else "Backup invalid"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Cfg.init(applicationContext)
        Pages.init(applicationContext)
        Live.init(applicationContext)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Cfg.onPickImage = { imagePicker.launch("image/*") }
        Backup.onExport = { exporter.launch("launcher-auto-backup.json") }
        Backup.onImport = { importer.launch(arrayOf("application/json", "*/*")) }
        Park.init(applicationContext)
        media = MediaWatcher(this)
        Live.onRequestLocation = { requestLocation() }
        ContextCompat.registerReceiver(
            this, pkgReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addDataScheme("package")
            },
            ContextCompat.RECEIVER_EXPORTED,
        )
        setContent { LauncherApp(vm) }
    }

    override fun onStart() {
        super.onStart()
        val ok = hasLocation()
        Live.locationGranted = ok
        if (ok) {
            startTracker()
        } else {
            val prefs = getSharedPreferences("launcher", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("loc_asked", false)) {
                prefs.edit().putBoolean("loc_asked", true).apply()
                requestLocation()
            }
        }
        media.start()
    }

    override fun onStop() {
        media.stop()
        Cfg.writeNow()
        Pages.writeNow()
        Live.saveTrip()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) vm.screen = Screen.Home
    }

    override fun onDestroy() {
        Cfg.onPickImage = null
        Backup.onExport = null
        Backup.onImport = null
        Live.onRequestLocation = null
        unregisterReceiver(pkgReceiver)
        super.onDestroy()
    }

    private fun hasLocation(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun requestLocation() {
        locationPermission.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    private fun startTracker() {
        try {
            ContextCompat.startForegroundService(this, Intent(this, TrackerService::class.java))
        } catch (_: Exception) { }
    }
}
