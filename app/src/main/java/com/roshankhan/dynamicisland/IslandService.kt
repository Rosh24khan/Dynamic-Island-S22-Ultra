package com.roshankhan.dynamicisland

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class IslandService : Service() {
    private lateinit var windowManager: WindowManager
    private var islandView: LinearLayout? = null
    private var expanded = false
    private lateinit var label: TextView
    override fun onCreate() {
        super.onCreate(); instance = this; createChannel(); startForeground(NOTIFICATION_ID, foregroundNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager; showIsland()
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    private fun showIsland() {
        if (islandView != null) return
        label = TextView(this).apply { text = currentLabel(); setTextColor(Color.WHITE); textSize = 12f; gravity = Gravity.CENTER; setPadding(dp(22), dp(9), dp(22), dp(9)) }
        val container = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = dp(28).toFloat() }
            addView(label)
            setOnClickListener {
                expanded = !expanded
                label.text = if (expanded) "Dynamic Island  •  Battery " + batteryPercent() + "%\n" + NotificationAccessService.latestText.ifBlank { "No recent notification" } else currentLabel()
                label.setPadding(dp(22), dp(if (expanded) 14 else 9), dp(22), dp(if (expanded) 14 else 9))
            }
        }
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(8) }
        windowManager.addView(container, params); islandView = container
    }
    private fun currentLabel(): String {
        val note = NotificationAccessService.latestText
        return if (note.isNotBlank()) "●  " + note.take(34) else "●  Dynamic Island  •  " + batteryPercent() + "%"
    }
    private fun batteryPercent(): Int {
        val battery = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra("level", -1) ?: -1
        val scale = battery?.getIntExtra("scale", 100) ?: 100
        return if (level >= 0 && scale > 0) level * 100 / scale else 0
    }
    fun refreshNotification(text: String) { if (islandView != null && !expanded) label.text = if (text.isBlank()) currentLabel() else "●  " + text.take(34) }
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Dynamic Island service", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
    private fun foregroundNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return builder.setContentTitle("Dynamic Island is active").setContentText("Tap the island to expand notification details.")
            .setSmallIcon(android.R.drawable.ic_dialog_info).setOngoing(true).build()
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    override fun onDestroy() { islandView?.let { windowManager.removeView(it) }; islandView = null; instance = null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
    companion object {
        private const val CHANNEL_ID = "dynamic_island_service"
        private const val NOTIFICATION_ID = 1001
        @Volatile private var instance: IslandService? = null
        fun updateNotification(text: String) { instance?.refreshNotification(text) }
    }
}
