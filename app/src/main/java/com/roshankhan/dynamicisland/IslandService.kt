package com.roshankhan.dynamicisland

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class IslandService : Service() {
    private lateinit var windowManager: WindowManager
    private lateinit var cameraManager: CameraManager
    private val handler = Handler(Looper.getMainLooper())
    private var islandView: LinearLayout? = null
    private var expanded = false
    private var torchOn = false
    private var cameraId: String? = null
    private var maxStrength = 1
    private var strengthPercent = 100
    private var label: TextView? = null
    private var strengthLabel: TextView? = null
    private var seekBar: SeekBar? = null
    private var powerButton: Button? = null
    private var trackLabel: TextView? = null
    private var playButton: Button? = null
    private var pendingStrength: Runnable? = null
    private val mediaReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) { refreshMedia() }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, foregroundNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        cameraManager = getSystemService(CAMERA_SERVICE) as CameraManager
        discoverFlash()
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(mediaReceiver, android.content.IntentFilter(MediaSessionListener.ACTION_MEDIA_CHANGED), RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(mediaReceiver, android.content.IntentFilter(MediaSessionListener.ACTION_MEDIA_CHANGED))
        showIsland()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    private fun discoverFlash() {
        try {
            cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (Build.VERSION.SDK_INT >= 33 && cameraId != null) {
                val maximum = cameraManager.getCameraCharacteristics(cameraId!!).get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL)
                maxStrength = (maximum ?: 1).coerceAtLeast(1)
            }
        } catch (_: Exception) { cameraId = null; maxStrength = 1 }
    }

    private fun showIsland() {
        if (islandView != null) return
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(9), dp(15), dp(11))
            background = rounded(Color.BLACK, dp(27).toFloat())
            elevation = dp(12).toFloat()
        }
        label = TextView(this).apply {
            text = headerText()
            setTextColor(Color.WHITE); textSize = 12f; typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setPadding(dp(8), dp(5), dp(8), dp(5))
            setOnClickListener { setExpanded(!expanded) }
        }
        panel.addView(label)
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(0, dp(8), 0, 0)
        }
        powerButton = Button(this).apply {
            text = "Turn flashlight ON"; isAllCaps = false; setOnClickListener { toggleTorch() }
        }
        controls.addView(powerButton, matchWidth())
        val valueRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
        val minus = controlButton("−") { changeStrength(-10) }
        val plus = controlButton("+") { changeStrength(10) }
        seekBar = SeekBar(this).apply {
            max = 100; progress = strengthPercent
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    strengthPercent = progress.coerceIn(1, 100)
                    strengthLabel?.text = "Torch strength  $strengthPercent%"
                    label?.text = headerText()
                    if (fromUser && torchOn) queueStrengthUpdate()
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) { if (torchOn) applyStrength() }
            })
        }
        valueRow.addView(minus, LinearLayout.LayoutParams(dp(42), dp(44)))
        valueRow.addView(seekBar, LinearLayout.LayoutParams(0, dp(44), 1f))
        valueRow.addView(plus, LinearLayout.LayoutParams(dp(42), dp(44)))
        controls.addView(valueRow)
        strengthLabel = TextView(this).apply {
            text = "Torch strength  $strengthPercent%"; setTextColor(0xFFBDBDBD.toInt()); textSize = 11f; gravity = Gravity.CENTER
        }
        controls.addView(strengthLabel, matchWidth())
        if (Build.VERSION.SDK_INT < 33 || maxStrength <= 1) strengthLabel?.text = "This device supports torch on/off only"

        val separator = TextView(this).apply { text = "MUSIC"; setTextColor(0xFF8F8F98.toInt()); textSize = 10f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(12), 0, dp(4)) }
        controls.addView(separator, matchWidth())
        trackLabel = TextView(this).apply {
            text = "No music playing"; setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER
            maxLines = 2; setPadding(dp(4), dp(4), dp(4), dp(6))
        }
        controls.addView(trackLabel, matchWidth())
        val mediaRow = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        mediaRow.addView(controlButton("|◀") { MediaSessionListener.skipPrevious() }, LinearLayout.LayoutParams(dp(64), dp(44)))
        playButton = controlButton("▶") { MediaSessionListener.playPause() }
        mediaRow.addView(playButton, LinearLayout.LayoutParams(dp(76), dp(44)))
        mediaRow.addView(controlButton("▶|") { MediaSessionListener.skipNext() }, LinearLayout.LayoutParams(dp(64), dp(44)))
        controls.addView(mediaRow)
        panel.addView(controls)
        panel.tag = controls
        val params = WindowManager.LayoutParams(
            dp(310), WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(8) }
        windowManager.addView(panel, params)
        islandView = panel
        setExpanded(false)
        refreshMedia()
    }

    private fun refreshMedia() {
        val title = MediaSessionListener.trackTitle
        val artist = MediaSessionListener.trackArtist
        trackLabel?.text = if (title.isNullOrBlank()) "No music playing • Start YouTube Music" else if (artist.isNullOrBlank()) title else "$title\n$artist"
        playButton?.text = if (MediaSessionListener.isPlaying) "Ⅱ" else "▶"
    }

    private fun setExpanded(value: Boolean) {
        expanded = value
        val controls = islandView?.tag as? View ?: return
        controls.visibility = if (expanded) View.VISIBLE else View.GONE
        label?.text = headerText()
        val params = islandView?.layoutParams as? WindowManager.LayoutParams
        if (params != null) try { windowManager.updateViewLayout(islandView, params) } catch (_: Exception) {}
    }

    private fun headerText(): String = if (torchOn) "●  FLASHLIGHT ON     $strengthPercent%" else "◉  FLASHLIGHT OFF     $strengthPercent%"

    private fun toggleTorch() {
        if (cameraId == null) { strengthLabel?.text = "No rear flash was detected"; return }
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            strengthLabel?.text = "Grant camera permission in the app first"; return
        }
        try {
            if (torchOn) { cameraManager.setTorchMode(cameraId!!, false); torchOn = false }
            else turnTorchOn()
            powerButton?.text = if (torchOn) "Turn flashlight OFF" else "Turn flashlight ON"
            label?.text = headerText()
        } catch (error: Exception) { strengthLabel?.text = "Flashlight unavailable: ${error.javaClass.simpleName}" }
    }

    private fun turnTorchOn() {
        val id = cameraId ?: return
        if (Build.VERSION.SDK_INT >= 33 && maxStrength > 1) {
            val level = (1 + ((strengthPercent - 1) * (maxStrength - 1) / 99)).coerceIn(1, maxStrength)
            cameraManager.turnOnTorchWithStrengthLevel(id, level)
        } else cameraManager.setTorchMode(id, true)
        torchOn = true
    }

    private fun changeStrength(delta: Int) {
        strengthPercent = (strengthPercent + delta).coerceIn(1, 100)
        seekBar?.progress = strengthPercent
        strengthLabel?.text = "Torch strength  $strengthPercent%"
        label?.text = headerText()
        if (torchOn) applyStrength()
    }

    private fun queueStrengthUpdate() {
        pendingStrength?.let { handler.removeCallbacks(it) }
        val update = Runnable { applyStrength() }
        pendingStrength = update
        handler.postDelayed(update, 45L)
    }

    private fun applyStrength() {
        if (!torchOn) return
        val id = cameraId ?: return
        try {
            if (Build.VERSION.SDK_INT >= 33 && maxStrength > 1) {
                val level = (1 + ((strengthPercent - 1) * (maxStrength - 1) / 99)).coerceIn(1, maxStrength)
                cameraManager.turnOnTorchWithStrengthLevel(id, level)
            }
        } catch (_: CameraAccessException) { strengthLabel?.text = "Could not change torch strength" }
        catch (_: SecurityException) { strengthLabel?.text = "Camera permission is required" }
    }

    private fun controlButton(textValue: String, action: () -> Unit) = Button(this).apply {
        text = textValue; textSize = 18f; isAllCaps = false; setPadding(0, 0, 0, 0); setOnClickListener { action() }
    }
    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply { setColor(color); cornerRadius = radius }
    private fun matchWidth() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Dynamic Island", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
    private fun foregroundNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return builder.setContentTitle("Dynamic Island is active").setContentText("Flashlight and music controls are ready.")
            .setSmallIcon(android.R.drawable.ic_media_play).setOngoing(true).build()
    }

    override fun onDestroy() {
        pendingStrength?.let { handler.removeCallbacks(it) }
        try { unregisterReceiver(mediaReceiver) } catch (_: Exception) {}
        if (torchOn && cameraId != null) try { cameraManager.setTorchMode(cameraId!!, false) } catch (_: Exception) {}
        islandView?.let { try { windowManager.removeView(it) } catch (_: Exception) {} }
        islandView = null; super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "dynamic_island_service"
        private const val NOTIFICATION_ID = 1001
    }
}
