package com.roshankhan.dynamicisland

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.text.TextUtils
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
    override fun onResume() { super.onResume(); if (::status.isInitialized) status.text = permissionSummary() }
    private fun render() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(28, 56, 28, 28) }
        root.addView(TextView(this).apply { text = "Dynamic Island"; textSize = 28f; gravity = Gravity.CENTER; setTextColor(0xFF111111.toInt()) }, matchWidth())
        root.addView(TextView(this).apply { text = "A compact notification and status island for your Galaxy S22 Ultra."; textSize = 15f; gravity = Gravity.CENTER; setPadding(0, 16, 0, 24) }, matchWidth())
        status = TextView(this).apply { textSize = 14f; setPadding(16, 16, 16, 16); setBackgroundColor(0xFFEFEFEF.toInt()) }
        root.addView(status, matchWidth())
        root.addView(actionButton("1. Grant display-over-other-apps access") {
            if (!Settings.canDrawOverlays(this)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName)))
        })
        root.addView(actionButton("2. Enable notification access") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) })
        root.addView(actionButton("Start Dynamic Island") {
            if (!Settings.canDrawOverlays(this)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName)))
            else { val intent = Intent(this, IslandService::class.java); if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent) }
        })
        root.addView(actionButton("Stop Dynamic Island") { stopService(Intent(this, IslandService::class.java)) })
        root.addView(TextView(this).apply { text = "Notification access is optional. Overlay permission is required to show the island above other apps."; textSize = 12f; setPadding(0, 24, 0, 0) }, matchWidth())
        setContentView(root); status.text = permissionSummary()
    }
    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply { text = label; isAllCaps = false; setOnClickListener { action() } }
    private fun matchWidth() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 12 }
    private fun permissionSummary(): String {
        val overlay = if (Settings.canDrawOverlays(this)) "Granted" else "Not granted"
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        val component = android.content.ComponentName(this, NotificationAccessService::class.java)
        val notification = if (!TextUtils.isEmpty(enabled) && enabled!!.contains(component.flattenToString())) "Enabled" else "Not enabled"
        return "Overlay permission: " + overlay + "\nNotification access: " + notification
    }
}
