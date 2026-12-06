package com.framescope.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.framescope.monitor.shell.WirelessAdbRunner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * User-visible foreground owner for live QStats sampling.
 *
 * The sampler is still held in the app's shared container, but its lifetime is
 * now tied to this service rather than the Activity/Application foreground
 * lifetime. Shizuku is only one ShellHub transport; this service can keep
 * sampling through QStats' own paired Wireless ADB session.
 */
class MonitoringService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("QStats monitoring active")
            .setContentText("Live FPS and device telemetry are running")
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val app = application as? FrameScopeApp
        app?.container?.engine?.start()

        // Wireless ADB's connect port is randomized by Android. Re-resolve the
        // mDNS endpoint periodically so a temporary Wi-Fi/debugging reconnect
        // doesn't require reopening QStats or re-pairing.
        serviceScope.launch {
            while (true) {
                runCatching { app?.container?.hub?.reconnectWirelessAdb() }
                delay(RECONNECT_INTERVAL_MS)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            (application as? FrameScopeApp)?.container?.engine?.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        (application as? FrameScopeApp)?.container?.engine?.start()
        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        (application as? FrameScopeApp)?.container?.engine?.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "QStats monitoring",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps live FPS and performance telemetry active"
                setShowBadge(false)
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    companion object {
        const val ACTION_STOP = "com.framescope.monitor.monitoring.STOP"
        private const val CHANNEL_ID = "qstats_monitoring_service"
        private const val NOTIFICATION_ID = 4071
        private const val RECONNECT_INTERVAL_MS = 18_000L

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, MonitoringService::class.java)
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MonitoringService::class.java))
        }
    }
}
