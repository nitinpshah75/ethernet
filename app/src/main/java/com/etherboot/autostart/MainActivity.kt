package com.etherboot.autostart

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusView: TextView
    private lateinit var adapterView: TextView
    private lateinit var permView: TextView
    private lateinit var lastEventView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        if (Prefs.isAutoEnabled(this)) {
            TetherMonitorService.start(this, reason = "keepalive")
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F8FAFC"))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
        }

        val title = TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
        }
        val subtitle = TextView(this).apply {
            text = "Accessibility Mode (Auto on Boot) · Android 15"
            textSize = 13f
            setTextColor(Color.parseColor("#475569"))
            setPadding(0, dp(4), 0, dp(18))
        }
        root.addView(title)
        root.addView(subtitle)

        val autoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val autoLabel = TextView(this).apply {
            text = "Auto-enable on boot & plug-in"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val autoSwitch = Switch(this).apply {
            isChecked = Prefs.isAutoEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, isChecked ->
                Prefs.setAutoEnabled(this@MainActivity, isChecked)
                if (isChecked) {
                    TetherMonitorService.start(this@MainActivity, reason = "keepalive")
                }
                refreshStatus()
            }
        }
        autoRow.addView(autoLabel)
        autoRow.addView(autoSwitch)
        root.addView(autoRow, marginBottom(12))

        statusView = infoCard(root)
        adapterView = infoCard(root)
        permView = infoCard(root)
        lastEventView = infoCard(root)

        root.addView(primaryButton("Test Enable Ethernet Tethering Now") {
            TetherMonitorService.start(this, reason = "manual_test", delayMs = 200L, force = true)
            window.decorView.postDelayed({ refreshStatus() }, 800L)
        }, marginBottom(10))

        root.addView(secondaryButton("1. Open Accessibility Settings") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }, marginBottom(8))

        root.addView(secondaryButton("2. Set Battery to Unrestricted") {
            requestBatteryExemption()
        }, marginBottom(8))

        root.addView(secondaryButton("3. Allow Notifications (Keep Alive)") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    2001
                )
            }
        }, marginBottom(8))

        root.addView(secondaryButton("4. Open App Info (Restricted Settings)") {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", packageName, null)
                }
            )
        }, marginBottom(8))

        root.addView(secondaryButton("5. Open Tethering Settings") {
            startActivity(Intent(Settings.ACTION_TETHERING_SETTINGS))
        }, marginBottom(16))

        val tip = TextView(this).apply {
            text = "Samsung One UI 7 tip: Open App Info -> tap the 3-dot menu (top right) -> Allow restricted settings before turning on Accessibility."
            textSize = 12.5f
            setTextColor(Color.parseColor("#475569"))
            setPadding(dp(4), 0, dp(4), 0)
        }
        root.addView(tip)

        scroll.addView(root)
        setContentView(scroll)
    }

    private fun infoCard(parent: LinearLayout): TextView {
        val tv = TextView(this).apply {
            setBackgroundColor(Color.WHITE)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            textSize = 13.5f
            setTextColor(Color.parseColor("#1E293B"))
        }
        parent.addView(tv, marginBottom(10))
        return tv
    }

    private fun primaryButton(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setBackgroundColor(Color.parseColor("#1D4ED8"))
            setTextColor(Color.WHITE)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setOnClickListener { onClick() }
        }

    private fun secondaryButton(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setBackgroundColor(Color.parseColor("#E2E8F0"))
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(dp(14), dp(11), dp(14), dp(11))
            setOnClickListener { onClick() }
        }

    private fun marginBottom(dpVal: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(dpVal)
        }

    @SuppressLint("BatteryLife")
    private fun requestBatteryExemption() {
        val pm = getSystemService(PowerManager::class.java)
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
            )
        } else {
            Prefs.recordStatus(this, "Battery optimization already unrestricted")
            refreshStatus()
        }
    }

    private fun refreshStatus() {
        val pm = getSystemService(PowerManager::class.java)
        val batteryOk = pm.isIgnoringBatteryOptimizations(packageName)
        val notifOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
        val interfaces = InterfaceDetector.getMatchingInterfaces()

        val serviceOk = TetherAccessibilityService.isConnected()
        statusView.text = "Accessibility Service: ${if (serviceOk) "READY" else "OFF (enable in step 1)"}"
        adapterView.text = "Detected Ethernet Interfaces: ${if (interfaces.isEmpty()) "None visible right now" else interfaces.joinToString(", ")}"
        permView.text = "Battery Unrestricted: ${if (batteryOk) "YES" else "NO"}  |  Notifications: ${if (notifOk) "YES" else "NO"}"
        lastEventView.text = "Last Event: ${Prefs.getLastStatus(this)}\nTime: ${Prefs.getLastTime(this)}"
    }
}
