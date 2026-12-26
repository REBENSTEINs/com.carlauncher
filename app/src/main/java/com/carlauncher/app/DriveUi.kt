package com.carlauncher.app

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DrivePage() {
    Row(
        Modifier.fillMaxSize().padding(start = Dim.pad, end = Dim.pad, top = Dim.pad, bottom = 30.dp),
        horizontalArrangement = Arrangement.spacedBy(Dim.gap),
    ) {
        GlassPanel(Modifier.weight(1.3f).fillMaxHeight(), highlight = true) { Speedometer() }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Dim.gap)) {
            GlassPanel(Modifier.weight(1f).fillMaxWidth()) { Compass() }
            GlassPanel(Modifier.weight(1.15f).fillMaxWidth()) { TripPanel() }
        }
    }
}

@Composable
fun Speedometer() {
    val p = LocalPalette.current
    val fresh by produceState(false) {
        while (true) {
            value = System.currentTimeMillis() - Live.lastFixMs < 5000L
            delay(1000)
        }
    }
    val target = if (fresh) Live.speedKmh else 0f
    val speed by animateFloatAsState(target, tween(450), label = "speed")

    Box(
        Modifier.fillMaxSize().clickable(enabled = !Live.locationGranted) { Live.onRequestLocation?.invoke() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 26.dp.toPx()
            val d = minOf(size.width, size.height) - sw
            val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            val arc = Size(d, d)
            drawArc(
                color = p.textDim.copy(alpha = 0.25f),
                startAngle = 135f, sweepAngle = 270f, useCenter = false,
                topLeft = topLeft, size = arc,
                style = Stroke(width = sw, cap = StrokeCap.Round),
            )
            val limit = Cfg.theme.speedLimitKmh
            val over = limit > 0 && speed.roundToInt() > limit
            val arcColor = if (over) Color(0xFFFF5252) else p.accent
            val frac = (speed / 240f).coerceIn(0f, 1f)
            if (frac > 0.004f) {
                drawArc(
                    color = arcColor,
                    startAngle = 135f, sweepAngle = 270f * frac, useCenter = false,
                    topLeft = topLeft, size = arc,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(speed.roundToInt().toString(), fontSize = 130.sp, fontWeight = FontWeight.Light)
            Text("km/h", fontSize = 26.sp, color = p.textDim)
            val hint = when {
                !Live.locationGranted -> "Atinge pentru a permite locația"
                !fresh -> "Caut semnal GPS…"
                else -> ""
            }
            val limit = Cfg.theme.speedLimitKmh
            val over = limit > 0 && speed.roundToInt() > limit
            val shown = if (over) "Peste limita de $limit km/h" else hint
            if (shown.isNotEmpty()) {
                Text(shown, fontSize = 16.sp, color = if (over) Color(0xFFFF5252) else p.accent, textAlign = TextAlign.Center)
            }
        }
    }
}

private fun cardinal(deg: Float): String {
    val names = arrayOf("N", "NE", "E", "SE", "S", "SV", "V", "NV")
    return names[(((deg + 22.5f) / 45f).toInt()) % 8]
}

@Composable
fun Compass() {
    val p = LocalPalette.current
    val angle by animateFloatAsState(-Live.headingAcc, tween(500), label = "heading")
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 6.dp.toPx()
            val r = minOf(size.width, size.height) / 2f - sw * 3f
            val c = center
            drawCircle(color = p.stroke, radius = r, center = c, style = Stroke(width = sw))
            rotate(degrees = angle, pivot = c) {
                drawLine(
                    color = Color(0xFFFF5252),
                    start = Offset(c.x, c.y - r - sw),
                    end = Offset(c.x, c.y - r + 34.dp.toPx()),
                    strokeWidth = 8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                for (i in 1..3) {
                    rotate(degrees = i * 90f, pivot = c) {
                        drawLine(
                            color = p.textDim,
                            start = Offset(c.x, c.y - r),
                            end = Offset(c.x, c.y - r + 20.dp.toPx()),
                            strokeWidth = 5.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (Live.hasHeading) cardinal(Live.heading) else "—", fontSize = 44.sp, fontWeight = FontWeight.Bold)
            Text(
                if (Live.hasHeading) "${Live.heading.roundToInt() % 360}°" else "",
                fontSize = 18.sp, color = p.textDim,
            )
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    val p = LocalPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 30.sp, fontWeight = FontWeight.Medium)
        Text(label, fontSize = 15.sp, color = p.textDim)
    }
}

private fun fmtTime(secs: Long): String {
    val h = secs / 3600L
    val m = (secs % 3600L) / 60L
    return if (h > 0L) "$h h $m min" else "$m min"
}

@Composable
fun TripPanel() {
    val km = Live.tripMeters / 1000.0
    val secs = Live.tripSeconds
    val avg = if (secs > 30L) km / (secs / 3600.0) else 0.0
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Călătorie", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            GlassTile({ Live.resetTrip() }, Modifier.width(150.dp).height(56.dp)) {
                Text("Resetează", fontSize = 16.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat("Distanță", String.format(Locale.getDefault(), "%.1f km", km))
            Stat("Timp", fmtTime(secs))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat("Medie", "${avg.roundToInt()} km/h")
            Stat("Maximă", "${Live.maxKmh.roundToInt()} km/h")
        }
    }
}

private fun sendMediaKey(am: AudioManager, code: Int) {
    am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
    am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
}

private fun openNotificationAccess(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) { }
}

@Composable
fun MediaPanel(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val am = remember { ctx.getSystemService(AudioManager::class.java) }
    val polled by produceState(false) {
        while (true) { value = am.isMusicActive; delay(1500) }
    }
    val playing = if (Live.mediaAccess) Live.mediaPlaying else polled

    GlassPanel(modifier) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().weight(1f)
                    .clickable(enabled = !Live.mediaAccess) { openNotificationAccess(ctx) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).background(p.glass),
                    contentAlignment = Alignment.Center,
                ) {
                    val art = Live.mediaArt
                    if (art != null) {
                        Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Text("♪", fontSize = 30.sp, color = p.textDim)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        Live.mediaTitle ?: (if (Live.mediaAccess) "Nimic nu rulează" else "Media"),
                        fontSize = 20.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        Live.mediaArtist ?: (if (Live.mediaAccess) "" else "Atinge pentru titlu și copertă"),
                        fontSize = 14.sp, color = p.textDim,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                PlayerBtn(0, false, p.text) { sendMediaKey(am, KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
                PlayerBtn(1, playing, p.accent) { sendMediaKey(am, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
                PlayerBtn(2, false, p.text) { sendMediaKey(am, KeyEvent.KEYCODE_MEDIA_NEXT) }
            }
        }
    }
}

@Composable
private fun PlayerBtn(kind: Int, playing: Boolean, color: Color, onClick: () -> Unit) {
    Box(Modifier.size(68.dp).clip(CircleShape).clickable(onClick = onClick).padding(18.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun tri(x0: Float, x1: Float) = Path().apply {
                moveTo(x0 * w, 0.1f * h); lineTo(x0 * w, 0.9f * h); lineTo(x1 * w, 0.5f * h); close()
            }
            when (kind) {
                0 -> {
                    drawRect(color, Offset(0.05f * w, 0.1f * h), Size(0.12f * w, 0.8f * h))
                    drawPath(tri(0.95f, 0.25f), color)
                }
                2 -> {
                    drawRect(color, Offset(0.83f * w, 0.1f * h), Size(0.12f * w, 0.8f * h))
                    drawPath(tri(0.05f, 0.75f), color)
                }
                else -> if (playing) {
                    drawRect(color, Offset(0.15f * w, 0.1f * h), Size(0.25f * w, 0.8f * h))
                    drawRect(color, Offset(0.60f * w, 0.1f * h), Size(0.25f * w, 0.8f * h))
                } else {
                    drawPath(tri(0.15f, 0.9f), color)
                }
            }
        }
    }
}
