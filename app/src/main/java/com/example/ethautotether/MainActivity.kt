package com.example.ethautotether

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var serviceStatus: TextView
    private lateinit var ethernetStatus: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createScreen()
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::serviceStatus.isInitialized) refreshStatus()
    }

    private fun createScreen() {
        serviceStatus = TextView(this).apply {
            textSize = 19f
            gravity = Gravity.CENTER
        }
        ethernetStatus = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
        }
        startButton = Button(this).apply {
            text = "START AUTOMATIC TETHERING"
            setOnClickListener { requestStart() }
        }
        stopButton = Button(this).apply {
            text = "STOP AUTOMATIC TETHERING"
            setOnClickListener { stopMonitoring() }
        }
        val accessibilityButton = Button(this).apply {
            text = "Accessibility setup"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 28)
            addView(TextView(this@MainActivity).apply {
                text = "Galaxy Ethernet Auto-Tether"
                textSize = 23f
                gravity = Gravity.CENTER
            })
            addView(TextView(this@MainActivity).apply {
                text = "Galaxy A14 5G · Mobile data → Ethernet"
                textSize = 14f
                gravity = Gravity.CENTER
            })
            addView(serviceStatus)
            addView(ethernetStatus)
            addView(startButton)
            addView(stopButton)
            addView(accessibilityButton)
        }
        setContentView(screen)
    }

    private fun requestStart() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        } else {
            startMonitoring()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS &&
            grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startMonitoring()
        }
    }

    private fun startMonitoring() {
        getSharedPreferences(BootReceiver.PREFS, MODE_PRIVATE)
            .edit().putBoolean(BootReceiver.KEY_ENABLED, true).apply()
        val intent = Intent(this, EthernetMonitorService::class.java)
            .setAction(EthernetMonitorService.ACTION_START)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        refreshStatus()
    }

    private fun stopMonitoring() {
        getSharedPreferences(BootReceiver.PREFS, MODE_PRIVATE)
            .edit().putBoolean(BootReceiver.KEY_ENABLED, false).apply()
        val intent = Intent(this, EthernetMonitorService::class.java)
            .setAction(EthernetMonitorService.ACTION_STOP)
        startService(intent)
        refreshStatus()
    }

    private fun refreshStatus() {
        val enabled = getSharedPreferences(BootReceiver.PREFS, MODE_PRIVATE)
            .getBoolean(BootReceiver.KEY_ENABLED, false)
        val cm = getSystemService(ConnectivityManager::class.java)
        val ethernetConnected = cm.allNetworks.any { network ->
            cm.getNetworkCapabilities(network)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        }
        serviceStatus.text = if (enabled) "Automatic service: STARTED" else "Automatic service: STOPPED"
        ethernetStatus.text = "Ethernet adapter: ${if (ethernetConnected) "Connected" else "Not detected"}"
        startButton.isEnabled = !enabled
        stopButton.isEnabled = enabled
    }

    companion object {
        private const val REQUEST_NOTIFICATIONS = 44
    }
}
