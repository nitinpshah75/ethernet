package com.etherboot.autostart

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            if (!Prefs.isAutoEnabled(context)) return
            Prefs.recordStatus(context, "Boot event received — scheduling Ethernet check")
            TetherMonitorService.start(context, reason = "boot", delayMs = Prefs.BOOT_DELAY_MS)
        }
    }
}
