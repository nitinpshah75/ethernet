
package com.example.ethautotether

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class TetherAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        private var instance: TetherAccessibilityService? = null

        @Volatile
        private var lastAttemptMs = 0L

        fun requestAutomation(context: Context) {
            instance?.openTetherSettingsAndTry()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val pkg = event.packageName?.toString().orEmpty()

        if (pkg == "com.android.settings" ||
            pkg == "com.samsung.android.settings") {
            tryEnableEthernetTethering()
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    private fun openTetherSettingsAndTry() {
        val now = SystemClock.elapsedRealtime()

        if (now - lastAttemptMs < 10_000) return
        lastAttemptMs = now

        runCatching {
            val intent = Intent("android.settings.TETHER_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }

        tryEnableEthernetTethering()
    }

    private fun tryEnableEthernetTethering() {
        val now = SystemClock.elapsedRealtime()

        if (now - lastAttemptMs < 1500) return
        lastAttemptMs = now

        val root = rootInActiveWindow ?: return
        val matches = root.findAccessibilityNodeInfosByText(
            "Ethernet tethering"
        )

        for (node in matches) {
            if (isAlreadyChecked(node)) return

            val clickable = findClickableAncestor(node) ?: node

            if (clickable.isEnabled) {
                clickable.performAction(
                    AccessibilityNodeInfo.ACTION_CLICK
                )
                return
            }
        }
    }

    private fun isAlreadyChecked(node: AccessibilityNodeInfo): Boolean {
        if (node.isCheckable && node.isChecked) return true

        for (i in 0 until node.childCount) {
            if (node.getChild(i)?.let { isAlreadyChecked(it) } == true) {
                return true
            }
        }

        return false
    }

    private fun findClickableAncestor(
        node: AccessibilityNodeInfo
    ): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node

        repeat(5) {
            if (current?.isClickable == true) return current
            current = current?.parent
        }

        return null
    }
}
