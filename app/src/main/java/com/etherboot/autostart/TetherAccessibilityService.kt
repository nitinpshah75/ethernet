package com.etherboot.autostart

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat

class TetherAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var pendingEnable = false
    private var pendingDeadlineMs = 0L
    private var clickedSubmenu = false
    private var actionInFlight = false

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_USER_PRESENT && pendingEnable) {
                handler.postDelayed({ openTetheringScreen() }, 600L)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        ContextCompat.registerReceiver(
            this,
            unlockReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        if (Prefs.isAutoEnabled(this) && InterfaceDetector.hasEthernetAdapter()) {
            requestEnable(force = false, reason = "service_connected")
        }
    }

    override fun onDestroy() {
        instance = null
        try {
            unregisterReceiver(unlockReceiver)
        } catch (_: Exception) {
        }
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    fun requestEnable(force: Boolean, reason: String) {
        if (!force && !Prefs.canAttemptNow(this)) return
        Prefs.markAttempt(this)
        pendingEnable = true
        clickedSubmenu = false
        actionInFlight = false
        pendingDeadlineMs = System.currentTimeMillis() + 20_000L
        Prefs.recordStatus(this, "Enabling Ethernet tethering (trigger: $reason)")

        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguard?.isKeyguardLocked == true) {
            Prefs.recordStatus(this, "Waiting for screen unlock to toggle Ethernet tethering")
            return
        }
        openTetheringScreen()
    }

    private fun openTetheringScreen() {
        if (!pendingEnable) return
        val candidates = listOf(
            Intent().apply {
                component = ComponentName(
                    "com.android.settings",
                    "com.android.settings.TetherSettings"
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            Intent(Settings.ACTION_TETHERING_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        )

        for (intent in candidates) {
            try {
                startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
        pendingEnable = false
        Prefs.recordStatus(this, "Failed to open Samsung Tethering Settings")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!pendingEnable || actionInFlight) return
        if (System.currentTimeMillis() > pendingDeadlineMs) {
            pendingEnable = false
            Prefs.recordStatus(this, "Timed out finding 'Ethernet tethering' switch")
            return
        }

        val root = rootInActiveWindow ?: return
        val targetNode = findTextNode(root, Prefs.SWITCH_LABEL)

        if (targetNode != null) {
            val switchNode = findToggleNear(targetNode)
            if (switchNode != null) {
                if (switchNode.isChecked) {
                    finishCycle("Ethernet tethering is already ON")
                    return
                }
                if (!switchNode.isEnabled) {
                    Prefs.recordStatus(this, "Ethernet tethering toggle is disabled — check USB cable")
                    return
                }
                actionInFlight = true
                val clicked = performClickUp(switchNode) || performClickUp(targetNode)
                if (clicked) {
                    finishCycle("Ethernet tethering switched ON automatically")
                } else {
                    actionInFlight = false
                    Prefs.recordStatus(this, "Could not click Ethernet tethering switch")
                }
                return
            }
        }

        // Fallback if Android landed on Connections instead of Tethering submenu
        if (!clickedSubmenu) {
            val submenuNode =
                findTextNode(root, "Mobile Hotspot and Tethering")
                    ?: findTextNode(root, "Hotspot and tethering")
            if (submenuNode != null) {
                clickedSubmenu = performClickUp(submenuNode)
            }
        }
    }

    private fun finishCycle(message: String) {
        pendingEnable = false
        actionInFlight = false
        Prefs.recordStatus(this, message)
        handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_BACK) }, 750L)
    }

    private fun findTextNode(node: AccessibilityNodeInfo?, query: String): AccessibilityNodeInfo? {
        if (node == null) return null
        val text = node.text?.toString() ?: ""
        val desc = node.contentDescription?.toString() ?: ""
        if (text.contains(query, ignoreCase = true) || desc.contains(query, ignoreCase = true)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val found = findTextNode(node.getChild(i), query)
            if (found != null) return found
        }
        return null
    }

    private fun findToggleNear(labelNode: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = labelNode
        repeat(4) {
            val row = current ?: return@repeat
            val checkable = findCheckable(row)
            if (checkable != null) return checkable
            current = row.parent
        }
        return null
    }

    private fun findCheckable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isCheckable) return node
        for (i in 0 until node.childCount) {
            val found = findCheckable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private fun performClickUp(node: AccessibilityNodeInfo?): Boolean {
        var current = node
        repeat(4) {
            val target = current ?: return false
            if (target.isClickable) {
                return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = target.parent
        }
        return false
    }

    override fun onInterrupt() {
        pendingEnable = false
        actionInFlight = false
    }

    companion object {
        @Volatile
        private var instance: TetherAccessibilityService? = null

        fun isConnected(): Boolean = instance != null

        fun trigger(force: Boolean, reason: String): Boolean {
            val service = instance ?: return false
            service.handler.post { service.requestEnable(force, reason) }
            return true
        }
    }
}
