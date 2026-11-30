package com.mohamed.tracking.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.mohamed.tracking.data.AppDatabase
import com.mohamed.tracking.data.LocationPoint
import com.mohamed.tracking.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground service that updates the location ONLY while sharing is ON.
 * It shows a persistent notification with a stop action, and saves the
 * location to the local Room history (throttled: at least 60 seconds or
 * 50 metres since the last saved point).
 * Stopping is immediate: stopSharing() / the notification action /
 * the in-app button all call the same path.
 */
class LocationSharingService : Service() {

    companion object {
        const val ACTION_START = "com.mohamed.tracking.ACTION_START_SHARING"
        const val ACTION_STOP = "com.mohamed.tracking.ACTION_STOP_SHARING"
        const val CHANNEL_ID = "tracking_sharing"
        const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, LocationSharingService::class.java).apply {
                action = ACTION_START
            }
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, LocationSharingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var listener: android.location.LocationListener? = null
    private var lastSavedLocation: LatLng? = null
    private var lastSavedTime: Long = 0L

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSharing()
                return START_NOT_STICKY
            }
            else -> {
                startForeground(NOTIFICATION_ID, buildNotification(null))
                SharingState.setSharing(true)
                startUpdates()
            }
        }
        return START_STICKY
    }

    private fun startUpdates() {
        if (listener != null) return
        // Show the last known position immediately, then live updates.
        LocationHelper.lastKnownLocation(this)?.let { onNewLocation(it, save = false) }
        listener = LocationHelper.requestUpdates(
            context = this,
            minTimeMs = 10_000L,
            minDistanceM = 10f
        ) { latLng -> onNewLocation(latLng, save = true) }
    }

    private fun onNewLocation(latLng: LatLng, save: Boolean) {
        serviceScope.launch {
            val address = runCatching { LocationHelper.reverseGeocode(applicationContext, latLng) }.getOrNull()
            SharingState.updateLocation(latLng, address)
            updateNotification(latLng)
            if (save) {
                val now = System.currentTimeMillis()
                val farEnough = lastSavedLocation == null ||
                    LocationHelper.distanceInMetres(lastSavedLocation!!, latLng) >= 50f
                if (farEnough || now - lastSavedTime >= 60_000L) {
                    lastSavedLocation = latLng
                    lastSavedTime = now
                    runCatching {
                        AppDatabase.get(applicationContext).trackingDao().insertPoint(
                            LocationPoint(
                                latitude = latLng.latitude,
                                longitude = latLng.longitude,
                                timestamp = now,
                                address = address
                            )
                        )
                    }
                }
            }
        }
    }

    private fun stopSharing() {
        LocationHelper.removeUpdates(this, listener)
        listener = null
        SharingState.setSharing(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        LocationHelper.removeUpdates(this, listener)
        listener = null
        SharingState.setSharing(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "مشاركة الموقع",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "إشعار ظاهر أثناء مشاركة موقعك، مع زر إيقاف"
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(location: LatLng?): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = Intent(this, LocationSharingService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val text = if (location == null) {
            "جارٍ تحديد موقعك… — دوس إيقاف لإنهاء المشاركة"
        } else {
            "موقعك الآن: ${location.latitude}، ${location.longitude}"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("تتبع — مشاركة الموقع مفعّلة")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(openPending)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف المشاركة", stopPending)
            .build()
    }

    private fun updateNotification(location: LatLng) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { manager.notify(NOTIFICATION_ID, buildNotification(location)) }
    }
}
