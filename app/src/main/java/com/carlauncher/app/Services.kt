package com.carlauncher.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.IBinder
import android.os.Looper
import android.service.notification.NotificationListenerService
import androidx.compose.ui.graphics.asImageBitmap

/** Serviciu în prim-plan care ține GPS-ul activ și când ești în aplicația de navigație. */
class TrackerService : Service(), LocationListener {
    private var lm: LocationManager? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Live.init(applicationContext)
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel("drive", "Calculator de bord", NotificationManager.IMPORTANCE_MIN)
            )
            val n = Notification.Builder(this, "drive")
                .setContentTitle("Car Launcher")
                .setContentText("Înregistrez viteza și traseul")
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setOngoing(true)
                .build()
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        begin()
        return START_STICKY
    }

    private fun begin() {
        if (lm != null) return
        val m = getSystemService(LocationManager::class.java) ?: return
        try {
            m.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper())
            lm = m
        } catch (e: SecurityException) {
            Live.locationGranted = false
            stopSelf()
        } catch (e: Exception) {
            // GPS indisponibil momentan
        }
    }

    override fun onLocationChanged(location: Location) {
        Live.onLocation(location)
    }

    override fun onDestroy() {
        try { lm?.removeUpdates(this) } catch (_: Exception) { }
        lm = null
        Live.speedKmh = 0f
        Live.saveTrip()
        super.onDestroy()
    }
}

/** Gol, dar necesar: dă launcherului dreptul să citească sesiunile media (titlu, copertă). */
class MediaListenerService : NotificationListenerService()

class MediaWatcher(private val ctx: Context) {
    private val msm = ctx.getSystemService(MediaSessionManager::class.java)
    private val component = ComponentName(ctx, MediaListenerService::class.java)
    private var controller: MediaController? = null
    private var started = false

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) { publish(metadata) }
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            Live.mediaPlaying = state?.state == PlaybackState.STATE_PLAYING
        }
    }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list) }

    fun start() {
        if (started || msm == null) return
        try {
            msm.addOnActiveSessionsChangedListener(sessionsListener, component)
            started = true
            Live.mediaAccess = true
            pick(msm.getActiveSessions(component))
        } catch (e: SecurityException) {
            Live.mediaAccess = false
        } catch (e: Exception) {
            // ignorat
        }
    }

    fun stop() {
        try { msm?.removeOnActiveSessionsChangedListener(sessionsListener) } catch (_: Exception) { }
        try { controller?.unregisterCallback(callback) } catch (_: Exception) { }
        controller = null
        started = false
    }

    private fun pick(list: List<MediaController>?) {
        val c = list?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: list?.firstOrNull()
        if (c?.sessionToken == controller?.sessionToken) return
        try { controller?.unregisterCallback(callback) } catch (_: Exception) { }
        controller = c
        if (c == null) {
            Live.clearMedia()
            return
        }
        c.registerCallback(callback)
        publish(c.metadata)
        Live.mediaPlaying = c.playbackState?.state == PlaybackState.STATE_PLAYING
    }

    private fun publish(m: MediaMetadata?) {
        Live.mediaTitle = m?.getString(MediaMetadata.METADATA_KEY_TITLE)
        Live.mediaArtist = m?.getString(MediaMetadata.METADATA_KEY_ARTIST)
        val bmp = m?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: m?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        Live.mediaArt = try {
            bmp?.let { Bitmap.createScaledBitmap(it, 256, 256, true).asImageBitmap() }
        } catch (e: Exception) {
            null
        }
    }
}
