package dev.chargebench

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager

/** Runs only for an explicit benchmark. No job, alarm, boot receiver or automatic restart. */
class RecordingService : Service() {
    private val monitor get() = (application as ChargeBenchApp).monitor
    private val handler = Handler(Looper.getMainLooper())
    private var lock: PowerManager.WakeLock? = null
    private var started = false
    private var listening = false
    private val events = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            monitor.transition(when (intent.action) {
                Intent.ACTION_SCREEN_ON -> true
                Intent.ACTION_SCREEN_OFF -> false
                else -> null
            })
        }
    }

    // A bounded lease is renewed only while the user-visible service is running.
    private val renew = object : Runnable {
        override fun run() {
            lock?.acquire(20 * 60_000L)
            handler.postDelayed(this, 15 * 60_000L)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            if (started) monitor.finish() else stopSelf()
        } else if (!started) {
            try {
                val note = notification()
                if (Build.VERSION.SDK_INT >= 34) {
                    startForeground(NOTIFICATION, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                } else startForeground(NOTIFICATION, note)
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_POWER_CONNECTED)
                    addAction(Intent.ACTION_POWER_DISCONNECTED)
                }
                if (Build.VERSION.SDK_INT >= 33) registerReceiver(events, filter, RECEIVER_NOT_EXPORTED)
                else registerReceiver(events, filter)
                listening = true
                lock = checkNotNull(getSystemService(PowerManager::class.java))
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ChargeBench:recording")
                    .apply { setReferenceCounted(false) }
                renew.run()
                started = true
                monitor.begin {
                    started = false
                    releaseResources()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            } catch (e: RuntimeException) {
                releaseResources()
                monitor.startFailed(e)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun notification(): Notification {
        val channel = NotificationChannel(CHANNEL, "Recording", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), flags)
        val stop = PendingIntent.getService(this, 1,
            Intent(this, RecordingService::class.java).setAction(STOP), flags)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_pulse)
            .setContentTitle("ChargeBench is recording")
            .setContentText("Sampling battery and screen state every second")
            .setContentIntent(open)
            .setUsesChronometer(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(
                Icon.createWithResource(this, android.R.drawable.ic_media_pause), "Stop & save", stop,
            ).build())
            .build()
    }

    private fun releaseResources() {
        handler.removeCallbacks(renew)
        if (listening) unregisterReceiver(events)
        listening = false
        lock?.let { if (it.isHeld) it.release() }
        lock = null
    }

    override fun onDestroy() {
        if (started) monitor.finish(interrupted = true)
        releaseResources()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    private companion object {
        const val CHANNEL = "battery_sessions"
        const val NOTIFICATION = 101
        const val STOP = "dev.chargebench.STOP"
    }
}
