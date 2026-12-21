package com.etherboot.autostart

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Prefs {
    private const val PREF_NAME = "etherboot_prefs"
    private const val KEY_AUTO_ENABLED = "auto_enabled"
    private const val KEY_LAST_ATTEMPT_MS = "last_attempt_ms"
    private const val KEY_LAST_STATUS = "last_status"
    private const val KEY_LAST_TIME = "last_time"

    const val SWITCH_LABEL = "Ethernet tethering"
    const val BOOT_DELAY_MS = 8000L
    const val COOLDOWN_MS = 45000L
    const val POLL_INTERVAL_MS = 10000L
    val INTERFACE_PREFIXES = listOf("eth", "enx", "usb")

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isAutoEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_ENABLED, true)

    fun setAutoEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_ENABLED, enabled).apply()
    }

    fun canAttemptNow(context: Context, force: Boolean = false): Boolean {
        if (force) return true
        val last = prefs(context).getLong(KEY_LAST_ATTEMPT_MS, 0L)
        return System.currentTimeMillis() - last >= COOLDOWN_MS
    }

    fun markAttempt(context: Context) {
        prefs(context).edit().putLong(KEY_LAST_ATTEMPT_MS, System.currentTimeMillis()).apply()
    }

    fun recordStatus(context: Context, status: String) {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        prefs(context).edit()
            .putString(KEY_LAST_STATUS, status)
            .putString(KEY_LAST_TIME, stamp)
            .apply()
    }

    fun getLastStatus(context: Context): String =
        prefs(context).getString(KEY_LAST_STATUS, "Waiting for first trigger") ?: "Waiting for first trigger"

    fun getLastTime(context: Context): String =
        prefs(context).getString(KEY_LAST_TIME, "Never") ?: "Never"
}
