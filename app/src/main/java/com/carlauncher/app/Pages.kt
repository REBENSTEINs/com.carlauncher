package com.carlauncher.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

const val COLS = 12
const val ROWS = 6

@Immutable
data class WidgetCfg(
    val id: String,
    val type: String,
    val col: Int,
    val row: Int,
    val w: Int,
    val h: Int,
    val arg: String = "",
)

@Immutable
data class PageCfg(val widgets: List<WidgetCfg>)

class WidgetKind(
    val type: String,
    val label: String,
    val minW: Int,
    val minH: Int,
    val defW: Int,
    val defH: Int,
)

val WIDGET_KINDS = listOf(
    WidgetKind("nav", "Navigație", 3, 2, 7, 4),
    WidgetKind("favs", "Favorite (rând)", 3, 2, 7, 2),
    WidgetKind("favgrid", "Favorite (grilă)", 4, 3, 12, 6),
    WidgetKind("clock", "Ceas", 3, 2, 5, 2),
    WidgetKind("media", "Media", 4, 2, 5, 2),
    WidgetKind("speed", "Vitezometru", 4, 4, 7, 6),
    WidgetKind("compass", "Busolă", 3, 3, 5, 3),
    WidgetKind("trip", "Călătorie", 4, 3, 5, 3),
    WidgetKind("apps", "Buton aplicații", 2, 1, 3, 2),
    WidgetKind("settings", "Buton setări", 2, 1, 2, 2),
    WidgetKind("app", "Scurtătură aplicație", 1, 1, 2, 2),
    WidgetKind("text", "Text", 2, 1, 4, 1),
    WidgetKind("shortcuts", "Scurtături unitate", 4, 2, 6, 2),
    WidgetKind("park", "Cronometru parcare", 3, 2, 4, 2),
)

fun kindOf(type: String): WidgetKind? = WIDGET_KINDS.firstOrNull { it.type == type }

private fun newId(): String = UUID.randomUUID().toString().take(8)

private fun mk(type: String, c: Int, r: Int, wd: Int, hd: Int, arg: String = ""): WidgetCfg =
    WidgetCfg(newId(), type, c, r, wd, hd, arg)

private fun defaultPages(): List<PageCfg> = listOf(
    PageCfg(
        listOf(
            mk("nav", 0, 0, 7, 4),
            mk("favs", 0, 4, 7, 2),
            mk("clock", 7, 0, 5, 2),
            mk("media", 7, 2, 5, 2),
            mk("apps", 7, 4, 3, 2),
            mk("settings", 10, 4, 2, 2),
        )
    ),
    PageCfg(
        listOf(
            mk("speed", 0, 0, 7, 6),
            mk("compass", 7, 0, 5, 3),
            mk("trip", 7, 3, 5, 3),
        )
    ),
    PageCfg(listOf(mk("favgrid", 0, 0, 12, 6))),
)

private fun overlaps(a: WidgetCfg, b: WidgetCfg): Boolean =
    a.col < b.col + b.w && b.col < a.col + a.w && a.row < b.row + b.h && b.row < a.row + a.h

fun fits(list: List<WidgetCfg>, c: WidgetCfg, ignoreId: String?): Boolean {
    if (c.col < 0 || c.row < 0 || c.col + c.w > COLS || c.row + c.h > ROWS) return false
    return list.none { it.id != ignoreId && overlaps(it, c) }
}

/** Aranjarea paginilor și widgeturilor, salvată în layout.json (scriere atomică). */
object Pages {
    var pages by mutableStateOf<List<PageCfg>>(defaultPages())
        private set
    var editing by mutableStateOf(false)

    fun drivingLocked(): Boolean {
        val lock = Cfg.theme.driveLockKmh
        return lock > 0 && Live.speedKmh > lock
    }

    fun beginEdit() {
        if (drivingLocked()) {
            notice = "Editarea e blocată peste ${Cfg.theme.driveLockKmh} km/h"
            return
        }
        editing = true
    }

    fun reload(ctx: Context) {
        file = null
        init(ctx)
    }
    var selected by mutableStateOf<String?>(null)
    var dragging by mutableStateOf(false)
    var notice by mutableStateOf("")

    private val history = ArrayDeque<List<PageCfg>>()
    private var file: File? = null
    private val handler = Handler(Looper.getMainLooper())
    private val saver = Runnable { writeNow() }

    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "layout.json")
        file = f
        if (!f.exists()) return
        try {
            val arr = JSONObject(f.readText()).getJSONArray("pages")
            val list = mutableListOf<PageCfg>()
            for (i in 0 until arr.length()) {
                val ws = arr.getJSONObject(i).optJSONArray("widgets") ?: JSONArray()
                val out = mutableListOf<WidgetCfg>()
                for (j in 0 until ws.length()) {
                    val o = ws.optJSONObject(j) ?: continue
                    val type = o.optString("type")
                    val k = kindOf(type) ?: continue
                    val wd = o.optInt("w", k.defW).coerceIn(k.minW, COLS)
                    val hd = o.optInt("h", k.defH).coerceIn(k.minH, ROWS)
                    val c = o.optInt("col", 0).coerceIn(0, COLS - wd)
                    val r = o.optInt("row", 0).coerceIn(0, ROWS - hd)
                    val id = o.optString("id", "").ifEmpty { newId() }
                    val cand = WidgetCfg(id, type, c, r, wd, hd, o.optString("arg", ""))
                    if (fits(out, cand, null)) out.add(cand)
                }
                list.add(PageCfg(out))
            }
            if (list.isNotEmpty()) pages = list
        } catch (e: Exception) {
            try { f.renameTo(File(f.parentFile, "layout.bad.json")) } catch (_: Exception) { }
        }
    }

    private fun scheduleSave() {
        handler.removeCallbacks(saver)
        handler.postDelayed(saver, 400L)
    }

    fun writeNow() {
        val f = file ?: return
        try {
            val arr = JSONArray()
            pages.forEach { p ->
                val ws = JSONArray()
                p.widgets.forEach { w ->
                    ws.put(
                        JSONObject().put("id", w.id).put("type", w.type)
                            .put("col", w.col).put("row", w.row)
                            .put("w", w.w).put("h", w.h).put("arg", w.arg)
                    )
                }
                arr.put(JSONObject().put("widgets", ws))
            }
            val root = JSONObject().put("v", 1).put("pages", arr)
            val tmp = File(f.parentFile, "layout.json.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(f)) {
                f.writeText(root.toString())
                tmp.delete()
            }
        } catch (_: Exception) { }
    }

    private fun commit(newPages: List<PageCfg>) {
        history.addLast(pages)
        while (history.size > 20) history.removeFirst()
        pages = newPages
        scheduleSave()
    }

    private fun editPage(pi: Int, f: (List<WidgetCfg>) -> List<WidgetCfg>) {
        if (pi !in pages.indices) return
        commit(pages.mapIndexed { i, p -> if (i == pi) PageCfg(f(p.widgets)) else p })
    }

    fun undo() {
        val last = history.removeLastOrNull() ?: return
        pages = last
        selected = null
        scheduleSave()
    }

    fun moveTo(pi: Int, id: String, col: Int, row: Int) {
        val p = pages.getOrNull(pi) ?: return
        val w = p.widgets.firstOrNull { it.id == id } ?: return
        val cand = w.copy(col = col.coerceIn(0, COLS - w.w), row = row.coerceIn(0, ROWS - w.h))
        if (cand.col == w.col && cand.row == w.row) return
        if (!fits(p.widgets, cand, id)) {
            notice = "Loc ocupat"
            return
        }
        editPage(pi) { l -> l.map { if (it.id == id) cand else it } }
    }

    fun resizeTo(pi: Int, id: String, wd: Int, hd: Int) {
        val p = pages.getOrNull(pi) ?: return
        val w = p.widgets.firstOrNull { it.id == id } ?: return
        val k = kindOf(w.type) ?: return
        val cand = w.copy(
            w = wd.coerceIn(k.minW, COLS - w.col),
            h = hd.coerceIn(k.minH, ROWS - w.row),
        )
        if (cand.w == w.w && cand.h == w.h) return
        if (!fits(p.widgets, cand, id)) {
            notice = "Loc ocupat"
            return
        }
        editPage(pi) { l -> l.map { if (it.id == id) cand else it } }
    }

    fun setArg(pi: Int, id: String, arg: String) {
        editPage(pi) { l -> l.map { if (it.id == id) it.copy(arg = arg) else it } }
    }

    fun remove(pi: Int, id: String) {
        editPage(pi) { l -> l.filter { it.id != id } }
        selected = null
    }

    fun add(pi: Int, type: String, arg: String = ""): Boolean {
        val k = kindOf(type) ?: return false
        val p = pages.getOrNull(pi) ?: return false
        var wd = k.defW
        var hd = k.defH
        while (true) {
            for (r in 0..(ROWS - hd)) {
                for (c in 0..(COLS - wd)) {
                    val cand = WidgetCfg(newId(), type, c, r, wd, hd, arg)
                    if (fits(p.widgets, cand, null)) {
                        editPage(pi) { it + cand }
                        selected = cand.id
                        return true
                    }
                }
            }
            if (wd > k.minW) wd-- else if (hd > k.minH) hd-- else break
        }
        notice = "Nu e loc liber pe această pagină"
        return false
    }

    fun addPage(): Int {
        if (pages.size >= 8) {
            notice = "Maximum 8 pagini"
            return pages.size - 1
        }
        commit(pages + PageCfg(emptyList()))
        return pages.size - 1
    }

    fun removePage(pi: Int) {
        if (pages.size <= 1 || pi !in pages.indices) {
            notice = "Trebuie să rămână cel puțin o pagină"
            return
        }
        commit(pages.filterIndexed { i, _ -> i != pi })
        selected = null
    }

    fun movePage(pi: Int, dir: Int): Int {
        val to = pi + dir
        if (pi !in pages.indices || to !in pages.indices) return -1
        val l = pages.toMutableList()
        val t = l[pi]
        l[pi] = l[to]
        l[to] = t
        commit(l)
        return to
    }

    fun resetAll() {
        commit(defaultPages())
        selected = null
    }
}
