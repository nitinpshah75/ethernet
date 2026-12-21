package com.etherboot.autostart

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class TetherMonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastAdapterPresent = false

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!Prefs.isAutoEnabled(context)) return
            when (intent.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    handler.postDelayed({ attemptEnable(force = false, reason = "usb_broadcast") }, 2500L)
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    lastAdapterPresent = InterfaceDetector.hasEthernetAdapter()
                }
            }
        }
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (Prefs.isAutoEnabled(this@TetherMonitorService)) {
                val present = InterfaceDetector.hasEthernetAdapter()
                if (present && !lastAdapterPresent) {
                    attemptEnable(force = false, reason = "interface_detected")
                }
                lastAdapterPresent = present
            }
            handler.postDelayed(this, Prefs.POLL_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Monitoring Ethernet adapter"))

        val filter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(this, usbReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        handler.postDelayed(pollRunnable, Prefs.POLL_INTERVAL_MS)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val reason = intent?.getStringExtra(EXTRA_REASON) ?: "manual"
        val delayMs = intent?.getLongExtra(EXTRA_DELAY_MS, 0L) ?: 0L
        val force = intent?.getBooleanExtra(EXTRA_FORCE, false) ?: false

        if (reason != "keepalive") {
            handler.postDelayed({
                if (Prefs.isAutoEnabled(this) || force) {
                    if (force || InterfaceDetector.hasEthernetAdapter() || reason == "boot") {
                        attemptEnable(force = force, reason = reason)
                    }
                }
            }, delayMs)
        }

        return START_STICKY
    }

    private fun attemptEnable(force: Boolean, reason: String) {
        val ok = TetherAccessibilityService.trigger(force = force, reason = reason)
        if (!ok) {
            Prefs.recordStatus(this, "Accessibility service is disabled — enable it in Settings")
        }
        updateNotification(Prefs.getLastStatus(this))
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_description)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pending)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(text))
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try {
            unregisterReceiver(usbReceiver)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "etherboot_monitor"
        private const val NOTIFICATION_ID = 1001
        private const val EXTRA_REASON = "reason"
        private const val EXTRA_DELAY_MS = "delay_ms"
        private const val EXTRA_FORCE = "force"

        fun start(context: Context, reason: String, delayMs: Long = 0L, force: Boolean = false) {
            val intent = Intent(context, TetherMonitorService::class.java).apply {
                putExtra(EXTRA_REASON, reason)
                putExtra(EXTRA_DELAY_MS, delayMs)
                putExtra(EXTRA_FORCE, force)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
