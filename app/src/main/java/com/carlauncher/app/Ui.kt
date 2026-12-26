@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package com.carlauncher.app

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun isNightHour(): Boolean = LocalTime.now().hour.let { it < 7 || it >= 19 }

fun launchApp(ctx: Context, app: AppInfo) {
    try {
        ctx.startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(app.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        )
    } catch (_: Exception) { }
}

@Composable
fun LauncherApp(vm: LauncherViewModel) {
    val cfg = Cfg.theme
    val autoNight by produceState(isNightHour()) {
        while (true) {
            val la = Live.lastLat
            val lo = Live.lastLon
            value = if (la != null && lo != null) Sun.isNight(la, lo) else isNightHour()
            delay(60_000)
        }
    }
    val night = when (cfg.themeMode) { 1 -> false; 2 -> true; else -> autoNight }

    LauncherTheme(night = night, cfg = cfg) {
        BackHandler(enabled = vm.screen != Screen.Home) {
            vm.screen = if (vm.screen == Screen.Theme) Screen.Settings else Screen.Home
        }
        BackHandler(enabled = Pages.editing) { Pages.editing = false }
        val p = LocalPalette.current
        Surface(Modifier.fillMaxSize(), color = Color.Transparent, contentColor = p.text) {
            AppBackground {
                // Layout proiectat pentru 600dp înălțime; se scalează automat pe orice ecran
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val fs = LocalDensity.current.fontScale * cfg.textScale
                    val d = Density(constraints.maxHeight / 600f, fs)
                    CompositionLocalProvider(LocalDensity provides d) {
                        Crossfade(targetState = vm.screen, animationSpec = tween(160), label = "screen") { s ->
                            when (s) {
                                Screen.Home -> HomeScreen(vm)
                                Screen.Drawer -> DrawerScreen(vm)
                                Screen.Settings -> SettingsScreen(vm)
                                Screen.Theme -> ThemeEditorScreen(vm)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppLabel(a: AppInfo, size: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Image(a.icon, null, Modifier.size(size.dp))
                Spacer(Modifier.height(8.dp))
        Text(a.label, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { i ->
            Box(
                Modifier
                    .size(if (i == current) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(if (i == current) p.accent else p.textDim.copy(alpha = 0.5f))
            )
        }
    }
}

@Composable
fun HomeScreen(vm: LauncherViewModel) {
    val pager = rememberPagerState { Pages.pages.size }
    Column(Modifier.fillMaxSize()) {
        LaunchedEffect(Live.speedKmh, Cfg.theme.driveLockKmh) {
            if (Pages.editing && Pages.drivingLocked()) {
                Pages.editing = false
                Pages.selected = null
                Pages.notice = "Editarea s-a închis: ești în mers"
            }
        }
        if (Pages.editing) EditToolbar(pager, vm)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = !Pages.dragging,
            ) { page -> PageGrid(vm, page) }
            PageDots(
                count = Pages.pages.size,
                current = pager.currentPage,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
            )
        }
    }
}

@Composable
fun NavTile(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val nav = remember(vm.apps, vm.navPkg) {
        vm.apps.firstOrNull { it.pkg == vm.navPkg } ?: vm.apps.firstOrNull { it.pkg in KNOWN_NAV }
    }
    GlassTile(
        onClick = { if (nav != null) launchApp(ctx, nav) else vm.screen = Screen.Settings },
        modifier = Modifier.fillMaxSize(),
        highlight = true,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            if (nav != null) Image(nav.icon, null, Modifier.size(112.dp))
            Column {
                Text("Navigație", fontSize = 44.sp, fontWeight = FontWeight.Bold)
                Text(nav?.label ?: "Alege aplicația în Setări", fontSize = 20.sp, color = p.textDim)
            }
        }
    }
}

@Composable
fun FavStrip(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val favApps = remember(vm.apps, vm.favs) { vm.favs.mapNotNull { f -> vm.apps.firstOrNull { it.pkg == f } } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sz = minOf(vm.iconSize, 88, (maxHeight.value - 70f).toInt()).coerceAtLeast(24)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (favApps.isEmpty()) {
                GlassTile({ vm.screen = Screen.Drawer }, Modifier.fillMaxSize()) {
                    Text(
                        "Ține apăsat pe o aplicație din listă ca s-o adaugi aici",
                        fontSize = 20.sp, textAlign = TextAlign.Center, color = p.textDim,
                    )
                }
            } else favApps.take(5).forEach { a ->
                GlassTile(
                    onClick = { launchApp(ctx, a) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onLongClick = { vm.toggleFav(a.pkg) },
                ) { AppLabel(a, sz) }
            }
        }
    }
}

@Composable
fun FavGrid(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val favApps = remember(vm.apps, vm.favs) { vm.favs.mapNotNull { f -> vm.apps.firstOrNull { it.pkg == f } } }
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(Dim.gap),
        verticalArrangement = Arrangement.spacedBy(Dim.gap),
    ) {
        items(favApps, key = { it.pkg }) { a ->
            GlassTile(
                onClick = { launchApp(ctx, a) },
                modifier = Modifier.fillMaxWidth().height(170.dp),
                onLongClick = { vm.toggleFav(a.pkg) },
            ) { AppLabel(a, vm.iconSize) }
        }
        item(key = "add") {
            GlassTile({ vm.screen = Screen.Drawer }, Modifier.fillMaxWidth().height(170.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("+", fontSize = 56.sp, color = p.accent)
                    Text("Adaugă", fontSize = 16.sp, color = p.textDim)
                }
            }
        }
    }
}

@Composable
fun AppsTile(vm: LauncherViewModel) {
    val p = LocalPalette.current
    GlassTile({ vm.screen = Screen.Drawer }, Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            DotsIcon(p.accent, Modifier.size(34.dp))
            Text("Aplicații", fontSize = 22.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun SettingsTile(vm: LauncherViewModel) {
    GlassTile({ vm.screen = Screen.Settings }, Modifier.fillMaxSize()) {
        Text("Setări", fontSize = 22.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun AppTile(vm: LauncherViewModel, pkg: String) {
    val ctx = LocalContext.current
    val app = remember(vm.apps, pkg) { vm.apps.firstOrNull { it.pkg == pkg } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sz = minOf(vm.iconSize, (maxHeight.value - 70f).toInt()).coerceAtLeast(24)
        GlassTile({ app?.let { launchApp(ctx, it) } }, Modifier.fillMaxSize()) {
            if (app != null) AppLabel(app, sz) else Text("Aplicație lipsă", fontSize = 16.sp)
        }
    }
}

@Composable
fun ClockBlock(modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }
    Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), fontSize = 96.sp, fontWeight = FontWeight.Light)
        Text(
            now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())),
            fontSize = 22.sp, color = p.textDim,
        )
    }
}

@Composable
private fun DotsIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val step = size.width / 3f
        for (r in 0..2) for (c in 0..2)
            drawCircle(color, radius = step * 0.28f, center = Offset(step * (c + 0.5f), step * (r + 0.5f)))
    }
}

@Composable
private fun BackTile(vm: LauncherViewModel) {
    GlassTile({ vm.screen = Screen.Home }, Modifier.width(150.dp).height(68.dp)) {
        Text("‹ Înapoi", fontSize = 22.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun DrawerScreen(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var q by remember { mutableStateOf("") }
    val list = remember(vm.apps, q) { if (q.isBlank()) vm.apps else vm.apps.filter { it.label.contains(q, true) } }
    Column(Modifier.fillMaxSize().padding(Dim.pad)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BackTile(vm)
            OutlinedTextField(
                value = q, onValueChange = { q = it }, singleLine = true,
                placeholder = { Text("Caută aplicație") },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("Ține apăsat pe o aplicație = favorită ★", fontSize = 14.sp, color = p.textDim)
        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive((vm.iconSize + 56).dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(list, key = { it.pkg }) { a ->
                Box(
                    Modifier.padding(4.dp).clip(RoundedCornerShape(20.dp))
                        .combinedClickable(onClick = { launchApp(ctx, a) }, onLongClick = { vm.toggleFav(a.pkg) })
                        .padding(10.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    AppLabel(a, vm.iconSize)
                    if (a.pkg in vm.favs) Text("★", color = p.accent, fontSize = 22.sp, modifier = Modifier.align(Alignment.TopEnd))
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun SettingsScreen(vm: LauncherViewModel) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().padding(Dim.pad), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BackTile(vm)
            GlassTile({ vm.screen = Screen.Theme }, Modifier.width(260.dp).height(68.dp), highlight = true) {
                                Text("Aspect și teme", fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
            GlassTile({ Pages.beginEdit(); vm.screen = Screen.Home }, Modifier.width(260.dp).height(68.dp)) {
                Text("Editează ecranul", fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
        }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dim.gap)) {
            GlassPanel(Modifier.weight(1f).fillMaxHeight()) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SectionTitle("Culoare accent")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Accent.entries.forEachIndexed { i, a ->
                            Box(
                                Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(a.color)
                                    .then(if (vm.accent == i) Modifier.border(4.dp, p.text, CircleShape) else Modifier)
                                    .clickable { vm.changeAccent(i) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    SectionTitle("Mărime pictograme")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("Mică" to 72, "Medie" to 88, "Mare" to 108).forEach { (n, v) ->
                            FilterChip(vm.iconSize == v, { vm.changeIconSize(v) }, { Text(n, fontSize = 18.sp) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    SectionTitle("Siguranță la volan")
                    Text(
                        if (Cfg.theme.driveLockKmh == 0) "Editarea rămâne permisă în mers"
                        else "Editarea se blochează peste ${Cfg.theme.driveLockKmh} km/h",
                        fontSize = 16.sp, color = p.textDim,
                    )
                    Text(
                        if (Cfg.theme.speedLimitKmh == 0) "Fără limită de viteză pe ceas"
                        else "Ceasul se înroșește peste ${Cfg.theme.speedLimitKmh} km/h",
                        fontSize = 16.sp, color = p.textDim,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassTile({ Backup.onExport?.invoke() }, Modifier.height(56.dp).weight(1f)) {
                            Text("Salvează backup", fontSize = 16.sp)
                        }
                        GlassTile({ Backup.onImport?.invoke() }, Modifier.height(56.dp).weight(1f)) {
                            Text("Restaurează", fontSize = 16.sp)
                        }
                    }
                    SectionTitle("Temă")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("Auto" to 0, "Zi" to 1, "Noapte" to 2).forEach { (n, v) ->
                            FilterChip(vm.themeMode == v, { vm.setTheme(v) }, { Text(n, fontSize = 18.sp) })
                        }
                    }
                }
            }
            GlassPanel(Modifier.weight(1f).fillMaxHeight()) {
                Column(Modifier.fillMaxSize()) {
                    SectionTitle("Aplicația de navigație")
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(vm.apps, key = { it.pkg }) { a ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                    .clickable { vm.setNav(a.pkg) }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Image(a.icon, null, Modifier.size(44.dp))
                                Text(a.label, fontSize = 20.sp, modifier = Modifier.weight(1f))
                                if (a.pkg == vm.navPkg) Text("✓", color = p.accent, fontSize = 26.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

