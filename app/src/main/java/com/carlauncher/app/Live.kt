package com.carlauncher.app

import android.content.Context
import android.content.SharedPreferences
import android.location.Location
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Stare partajată între serviciul GPS, widgeturile media și interfață. */
object Live {
    private var prefs: SharedPreferences? = null
    private var prev: Location? = null
    private var lastSaveMs = 0L

    // Condus
    var speedKmh by mutableFloatStateOf(0f)
    var heading by mutableFloatStateOf(0f)
    var headingAcc by mutableFloatStateOf(0f)
    var hasHeading by mutableStateOf(false)
    var locationGranted by mutableStateOf(false)
    var tripMeters by mutableDoubleStateOf(0.0)
    var tripSeconds by mutableLongStateOf(0L)
    var maxKmh by mutableFloatStateOf(0f)
    var lastLat by mutableStateOf<Double?>(null)
    var lastLon by mutableStateOf<Double?>(null)
    var lastFixMs = 0L
    var onRequestLocation: (() -> Unit)? = null

    // Media
    var mediaAccess by mutableStateOf(false)
    var mediaTitle by mutableStateOf<String?>(null)
    var mediaArtist by mutableStateOf<String?>(null)
    var mediaArt by mutableStateOf<ImageBitmap?>(null)
    var mediaPlaying by mutableStateOf(false)

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences("launcher", Context.MODE_PRIVATE)
        prefs = p
        tripMeters = p.getFloat("trip_m", 0f).toDouble()
        tripSeconds = p.getLong("trip_s", 0L)
        maxKmh = p.getFloat("trip_max", 0f)
        if (p.contains("lat") && p.contains("lon")) {
            lastLat = p.getFloat("lat", 0f).toDouble()
            lastLon = p.getFloat("lon", 0f).toDouble()
        }
    }

    fun saveTrip() {
        val e = prefs?.edit() ?: return
        e.putFloat("trip_m", tripMeters.toFloat())
        e.putLong("trip_s", tripSeconds)
        e.putFloat("trip_max", maxKmh)
        val la = lastLat
        val lo = lastLon
        if (la != null && lo != null) {
            e.putFloat("lat", la.toFloat())
            e.putFloat("lon", lo.toFloat())
        }
        e.apply()
    }

    fun resetTrip() {
        tripMeters = 0.0
        tripSeconds = 0L
        maxKmh = 0f
        saveTrip()
    }

    fun clearMedia() {
        mediaTitle = null
        mediaArtist = null
        mediaArt = null
        mediaPlaying = false
    }

    fun onLocation(loc: Location) {
        val now = System.currentTimeMillis()
        val v = if (loc.hasSpeed()) loc.speed * 3.6f else 0f
        val moving = v > 3f
        speedKmh = if (v < 2f) 0f else v

        if (moving && loc.hasBearing()) {
            val b = loc.bearing
            val delta = ((b - heading + 540f) % 360f) - 180f
            headingAcc += delta
            heading = b
            hasHeading = true
        }

        val p = prev
        if (p != null && moving && loc.accuracy < 40f) {
            val dist = p.distanceTo(loc)
            if (dist < 200f) {
                tripMeters += dist.toDouble()
                tripSeconds += ((loc.time - p.time) / 1000L).coerceIn(0L, 10L)
            }
            if (v > maxKmh) maxKmh = v
        }
        prev = loc
        lastFixMs = now

        val la = lastLat
        val lo = lastLon
        if (la == null || lo == null || abs(la - loc.latitude) > 0.05 || abs(lo - loc.longitude) > 0.05) {
            lastLat = loc.latitude
            lastLon = loc.longitude
        }
        if (now - lastSaveMs > 30_000L) {
            lastSaveMs = now
            saveTrip()
        }
    }
}

/** Calculează dacă e noapte la coordonatele date (formula standard răsărit/apus). */
object Sun {
    fun isNight(lat: Double, lon: Double, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val jd = nowMillis / 86_400_000.0 + 2_440_587.5
        val n = Math.round(jd - 2_451_545.0 + lon / 360.0).toDouble()
        val jStar = n - lon / 360.0
        val m = (357.5291 + 0.98560028 * jStar).mod(360.0)
        val mr = Math.toRadians(m)
        val c = 1.9148 * sin(mr) + 0.02 * sin(2 * mr) + 0.0003 * sin(3 * mr)
        val lambda = (m + c + 180.0 + 102.9372).mod(360.0)
        val lr = Math.toRadians(lambda)
        val transit = 2_451_545.0 + jStar + 0.0053 * sin(mr) - 0.0069 * sin(2 * lr)
        val sinDec = sin(lr) * sin(Math.toRadians(23.44))
        val cosDec = sqrt(1.0 - sinDec * sinDec)
        val latR = Math.toRadians(lat)
        val cosW = (sin(Math.toRadians(-0.833)) - sin(latR) * sinDec) / (cos(latR) * cosDec)
        if (cosW > 1.0) return true
        if (cosW < -1.0) return false
        val w = Math.toDegrees(acos(cosW))
        return jd < transit - w / 360.0 || jd > transit + w / 360.0
    }
}
