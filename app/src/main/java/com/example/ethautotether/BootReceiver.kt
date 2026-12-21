package com.example.ethautotether

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class BootReceiver : BroadcastReceiver() {
    companion object {
        const val PREFS = "ethernet_auto_tether_preferences"
        const val KEY_ENABLED = "automatic_service_enabled"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        // Restart only if the user had left the feature enabled.
        val enabled = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)
        if (!enabled) return

        val startIntent = Intent(context, EthernetMonitorService::class.java)
            .setAction(EthernetMonitorService.ACTION_START)
        runCatching {
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(startIntent)
            else context.startService(startIntent)
        }
    }
}
