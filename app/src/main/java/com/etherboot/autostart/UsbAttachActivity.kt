package com.etherboot.autostart

import android.app.Activity
import android.os.Bundle

class UsbAttachActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Prefs.isAutoEnabled(this)) {
            Prefs.recordStatus(this, "USB adapter attached — triggering check")
            TetherMonitorService.start(this, reason = "usb_attach", delayMs = 2000L)
        }
        finish()
    }
}
