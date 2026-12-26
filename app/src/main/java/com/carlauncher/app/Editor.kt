package com.carlauncher.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun WidgetContent(vm: LauncherViewModel, w: WidgetCfg) {
    when (w.type) {
        "nav" -> NavTile(vm)
        "favs" -> FavStrip(vm)
        "favgrid" -> FavGrid(vm)
        "clock" -> ClockBlock(Modifier.fillMaxSize())
        "media" -> MediaPanel(Modifier.fillMaxSize())
        "speed" -> GlassPanel(Modifier.fillMaxSize(), highlight = true) { Speedometer() }
        "compass" -> GlassPanel(Modifier.fillMaxSize()) { Compass() }
        "trip" -> GlassPanel(Modifier.fillMaxSize()) { TripPanel() }
        "apps" -> AppsTile(vm)
        "settings" -> SettingsTile(vm)
        "app" -> AppTile(vm, w.arg)
        "text" -> GlassPanel(Modifier.fillMaxSize()) {
            Text(w.arg, fontSize = 26.sp, textAlign = TextAlign.Center)
        }
        "shortcuts" -> ShortcutsPanel(Modifier.fillMaxSize())
        "park" -> ParkPanel(Modifier.fillMaxSize())
        else -> Unit
    }
}

@Composable
fun PageGrid(vm: LauncherViewModel, pageIndex: Int) {
    val page = Pages.pages.getOrNull(pageIndex) ?: return
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .padding(start = Dim.pad, end = Dim.pad, top = Dim.pad, bottom = 30.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { Pages.selected = null },
                    onLongPress = { Pages.beginEdit() },
                )
            }
    ) {
        val gap = with(LocalDensity.current) { Dim.gap.toPx() }
        val cw = (constraints.maxWidth - gap * (COLS - 1)) / COLS
        val ch = (constraints.maxHeight - gap * (ROWS - 1)) / ROWS
        page.widgets.forEach { w ->
            key(w.id) { WidgetHost(vm, pageIndex, w, cw, ch, gap) }
        }
    }
}

@Composable
private fun WidgetHost(vm: LauncherViewModel, pi: Int, w: WidgetCfg, cw: Float, ch: Float, gap: Float) {
    val d = LocalDensity.current
    val p = LocalPalette.current
    val cur by rememberUpdatedState(w)
    var dx by remember { mutableFloatStateOf(0f) }
    var dy by remember { mutableFloatStateOf(0f) }
    var rw by remember { mutableFloatStateOf(0f) }
    var rh by remember { mutableFloatStateOf(0f) }
    var showText by remember { mutableStateOf(false) }

    val x = w.col * (cw + gap)
    val y = w.row * (ch + gap)
    val wPx = w.w * cw + (w.w - 1) * gap
    val hPx = w.h * ch + (w.h - 1) * gap
    val selected = Pages.selected == w.id

    Box(
        Modifier
            .offset { IntOffset((x + dx).roundToInt(), (y + dy).roundToInt()) }
            .size(with(d) { (wPx + rw).toDp() }, with(d) { (hPx + rh).toDp() })
    ) {
        WidgetContent(vm, w)
        if (Pages.editing) {
            Box(
                Modifier
                    .fillMaxSize()
                    .border(
                        if (selected) 4.dp else 2.dp,
                        if (selected) p.accent else p.textDim.copy(alpha = 0.6f),
                        RoundedCornerShape(p.radius),
                    )
                    .pointerInput(w.id, cw, ch) {
                        detectTapGestures(onTap = {
                            if (Pages.selected == cur.id && cur.type == "text") showText = true
                            Pages.selected = cur.id
                        })
                    }
                    .pointerInput(w.id, cw, ch) {
                        detectDragGestures(
                            onDragStart = {
                                Pages.dragging = true
                                Pages.selected = cur.id
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                dx += amount.x
                                dy += amount.y
                            },
                            onDragEnd = {
                                val c = cur
                                val nc = ((c.col * (cw + gap) + dx) / (cw + gap)).roundToInt()
                                val nr = ((c.row * (ch + gap) + dy) / (ch + gap)).roundToInt()
                                dx = 0f
                                dy = 0f
                                Pages.dragging = false
                                Pages.moveTo(pi, c.id, nc, nr)
                            },
                            onDragCancel = {
                                dx = 0f
                                dy = 0f
                                Pages.dragging = false
                            },
                        )
                    }
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.accent)
                    .pointerInput(w.id, cw, ch) {
                        detectDragGestures(
                            onDragStart = {
                                Pages.dragging = true
                                Pages.selected = cur.id
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                rw += amount.x
                                rh += amount.y
                            },
                            onDragEnd = {
                                val c = cur
                                val w2 = c.w * cw + (c.w - 1) * gap + rw
                                val h2 = c.h * ch + (c.h - 1) * gap + rh
                                val nw = ((w2 + gap) / (cw + gap)).roundToInt()
                                val nh = ((h2 + gap) / (ch + gap)).roundToInt()
                                rw = 0f
                                rh = 0f
                                Pages.dragging = false
                                Pages.resizeTo(pi, c.id, nw, nh)
                            },
                            onDragCancel = {
                                rw = 0f
                                rh = 0f
                                Pages.dragging = false
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) { Text("◢", color = Color.Black, fontSize = 24.sp) }
        }
    }
    if (showText) {
        TextDialog(
            initial = w.arg,
            onDone = { Pages.setArg(pi, w.id, it); showText = false },
            onDismiss = { showText = false },
        )
    }
}

@Composable
private fun TextDialog(initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var t by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Text") },
        text = {
            OutlinedTextField(value = t, onValueChange = { t = it.take(60) }, singleLine = true)
        },
        confirmButton = { TextButton({ onDone(t) }) { Text("Salvează") } },
        dismissButton = { TextButton(onDismiss) { Text("Anulează") } },
    )
}

@Composable
private fun RowScope.TBtn(label: String, highlight: Boolean = false, onClick: () -> Unit) {
    GlassTile(onClick, Modifier.weight(1f).fillMaxHeight(), highlight = highlight) {
        Text(label, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
fun EditToolbar(pager: PagerState, vm: LauncherViewModel) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var catalog by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val pi = pager.currentPage

    LaunchedEffect(Pages.notice) {
        if (Pages.notice.isNotEmpty()) {
            delay(2500)
            Pages.notice = ""
        }
    }

    Column(Modifier.fillMaxWidth().padding(start = Dim.pad, end = Dim.pad, top = 12.dp)) {
        Row(Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TBtn("Gata", true) {
                Pages.editing = false
                Pages.selected = null
            }
            TBtn("+ Widget") { catalog = true }
            TBtn("Șterge") { Pages.selected?.let { Pages.remove(pi, it) } }
            TBtn("Anulează") { Pages.undo() }
            TBtn("+ Pagină") {
                val n = Pages.addPage()
                scope.launch { pager.animateScrollToPage(n) }
            }
            TBtn("− Pagină") { Pages.removePage(pi) }
            TBtn("‹") {
                val n = Pages.movePage(pi, -1)
                if (n >= 0) scope.launch { pager.animateScrollToPage(n) }
            }
            TBtn("›") {
                val n = Pages.movePage(pi, 1)
                if (n >= 0) scope.launch { pager.animateScrollToPage(n) }
            }
            TBtn("Reset") { confirm = true }
        }
        if (Pages.notice.isNotEmpty()) {
            Text(Pages.notice, color = p.accent, fontSize = 14.sp)
        }
    }

    if (catalog) CatalogDialog(vm, pi) { catalog = false }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Resetezi toate paginile?") },
            text = { Text("Revii la aranjarea inițială. Poți apăsa Anulează după.") },
            confirmButton = { TextButton({ Pages.resetAll(); confirm = false }) { Text("Da") } },
            dismissButton = { TextButton({ confirm = false }) { Text("Nu") } },
        )
    }
}

@Composable
private fun CatalogDialog(vm: LauncherViewModel, pi: Int, onDismiss: () -> Unit) {
    var pickApp by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (pickApp) "Alege aplicația" else "Adaugă widget") },
        text = {
            LazyColumn(Modifier.height(360.dp)) {
                if (!pickApp) {
                    items(WIDGET_KINDS, key = { it.type }) { k ->
                        Text(
                            k.label,
                            fontSize = 22.sp,
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (k.type == "app") {
                                    pickApp = true
                                } else {
                                    Pages.add(pi, k.type, if (k.type == "text") "Text" else "")
                                    onDismiss()
                                }
                            }.padding(14.dp),
                        )
                    }
                } else {
                    items(vm.apps, key = { it.pkg }) { a ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                Pages.add(pi, "app", a.pkg)
                                onDismiss()
                            }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Image(a.icon, null, Modifier.size(40.dp))
                            Text(a.label, fontSize = 20.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { },
        dismissButton = { TextButton(onDismiss) { Text("Închide") } },
    )
}
