package com.roshankhan.dynamicisland

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private var torchRequested = false
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
    override fun onResume() { super.onResume(); if (::status.isInitialized) status.text = permissionSummary() }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 56, 28, 28)
            setBackgroundColor(0xFFF5F5F7.toInt())
        }
        root.addView(TextView(this).apply {
            text = "Dynamic Island"; textSize = 27f; setTextColor(0xFF111111.toInt()); gravity = Gravity.CENTER
        }, matchWidth())
        root.addView(TextView(this).apply {
            text = "A compact island that appears only while the flashlight or music is active."
            textSize = 15f; setTextColor(0xFF555555.toInt()); gravity = Gravity.CENTER; setPadding(0, 16, 0, 24)
        }, matchWidth())
        status = TextView(this).apply {
            textSize = 14f; setTextColor(0xFF222222.toInt()); setPadding(16, 16, 16, 16); setBackgroundColor(0xFFE5E5EA.toInt())
        }
        root.addView(status, matchWidth())
        root.addView(actionButton("Grant display-over-other-apps access") {
            if (!Settings.canDrawOverlays(this)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        root.addView(actionButton("Grant music notification access") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) })
        root.addView(actionButton("Turn flashlight ON") { torchRequested = true; requestAndStart() })
        root.addView(actionButton("Start music island service") { torchRequested = false; requestAndStart() })
        root.addView(actionButton("Turn flashlight OFF / Stop service") {
            stopService(Intent(this, IslandService::class.java))
        })
        root.addView(TextView(this).apply {
            text = "For music, enable Dynamic Island under Notification access and play audio in YouTube Music. The island appears while playback is active. Flashlight intensity depends on hardware support."
            textSize = 12f; setTextColor(0xFF666666.toInt()); setPadding(0, 24, 0, 0)
        }, matchWidth())
        setContentView(root)
        status.text = permissionSummary()
    }

    private fun requestAndStart() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (torchRequested && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION_REQUEST)
            return
        }
        startIslandService(torchRequested)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_REQUEST && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startIslandService(true)
        else if (requestCode == CAMERA_PERMISSION_REQUEST) status.text = "Camera permission is required to control the flashlight."
    }

    private fun startIslandService(turnTorchOn: Boolean) {
        val intent = Intent(this, IslandService::class.java)
        if (turnTorchOn) intent.action = IslandService.ACTION_TORCH_ON
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
    }
    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply { text = label; isAllCaps = false; setOnClickListener { action() } }
    private fun matchWidth() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 12 }
    private fun permissionSummary(): String {
        val overlay = if (Settings.canDrawOverlays(this)) "Granted" else "Not granted"
        val camera = if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) "Granted" else "Not granted"
        val listener = if (Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(packageName) == true) "Granted" else "Not granted"
        return "Overlay permission: $overlay\nCamera permission: $camera\nMusic notification access: $listener"
    }
    companion object { private const val CAMERA_PERMISSION_REQUEST = 410 }
}
