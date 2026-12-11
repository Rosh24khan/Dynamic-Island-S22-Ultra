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
    private lateinit var wm: WindowManager
    private lateinit var camera: CameraManager
    private val handler = Handler(Looper.getMainLooper())
    private var island: LinearLayout? = null
    private var expanded = false
    private var torchOn = false
    private var cameraId: String? = null
    private var maxStrength = 1
    private var strength = 75
    private var header: TextView? = null
    private var torchSection: LinearLayout? = null
    private var mediaSection: LinearLayout? = null
    private var strengthText: TextView? = null
    private var seek: SeekBar? = null
    private var power: Button? = null
    private var track: TextView? = null
    private var play: Button? = null
    private var pendingStrength: Runnable? = null
    private var hideTask: Runnable? = null
    private var mediaReceiverRegistered = false

    private val mediaReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) { refreshState() }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, notification())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        camera = getSystemService(CAMERA_SERVICE) as CameraManager
        discoverFlash()
        val filter = android.content.IntentFilter(MediaSessionListener.ACTION_MEDIA_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(mediaReceiver, filter, RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(mediaReceiver, filter)
        mediaReceiverRegistered = true
        camera.registerTorchCallback(object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(id: String, enabled: Boolean) {
                if (id == cameraId) {
                    torchOn = enabled
                    refreshState()
                }
            }
        }, handler)
        refreshState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_TORCH_ON) toggleTorch(true)
        if (intent?.action == ACTION_TORCH_OFF) toggleTorch(false)
        return START_STICKY
    }

    private fun discoverFlash() {
        try {
            cameraId = camera.cameraIdList.firstOrNull { camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            if (Build.VERSION.SDK_INT >= 33 && cameraId != null) {
                maxStrength = (camera.getCameraCharacteristics(cameraId!!).get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1).coerceAtLeast(1)
            }
        } catch (_: Exception) { cameraId = null; maxStrength = 1 }
    }

    private fun refreshState() {
        val mediaActive = MediaSessionListener.isPlaying && !MediaSessionListener.trackTitle.isNullOrBlank()
        if (torchOn || mediaActive) {
            showIsland()
            updateSections(mediaActive)
            if (!expanded) updateCompactPill(mediaActive)
        } else {
            hideIsland()
        }
    }

    private fun showIsland() {
        if (island != null) return
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(7), dp(14), dp(9))
            background = rounded(Color.BLACK, dp(30).toFloat())
            elevation = dp(18).toFloat()
            alpha = 0f
            scaleX = 0.82f
            scaleY = 0.82f
        }
        header = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 12f; typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setPadding(dp(5), dp(3), dp(5), dp(3))
            setOnClickListener { setExpanded(!expanded) }
        }
        panel.addView(header, LinearLayout.LayoutParams(-1, dp(30)))
        torchSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(3))
        }
        power = Button(this).apply {
            isAllCaps = false; textSize = 14f
            setOnClickListener { toggleTorch(!torchOn) }
        }
        torchSection!!.addView(power, matchWidth())
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(controlButton("−") { setStrength(strength - 10) }, LinearLayout.LayoutParams(dp(42), dp(42)))
        seek = SeekBar(this).apply {
            max = 100; progress = strength
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    strength = value.coerceIn(1, 100)
                    strengthText?.text = "Torch strength  $strength%"
                    if (fromUser && torchOn) queueStrength()
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) { if (torchOn) applyStrength() }
            })
        }
        row.addView(seek, LinearLayout.LayoutParams(0, dp(42), 1f))
        row.addView(controlButton("+") { setStrength(strength + 10) }, LinearLayout.LayoutParams(dp(42), dp(42)))
        torchSection!!.addView(row)
        strengthText = TextView(this).apply {
            text = "Torch strength  $strength%"; setTextColor(0xFFBDBDBD.toInt()); textSize = 11f; gravity = Gravity.CENTER
        }
        torchSection!!.addView(strengthText, matchWidth())
        if (Build.VERSION.SDK_INT < 33 || maxStrength <= 1) strengthText?.text = "Torch on/off only on this device"
        panel.addView(torchSection)

        mediaSection = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(6), 0, 0) }
        track = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER
            maxLines = 2; setPadding(dp(4), dp(7), dp(4), dp(7))
        }
        mediaSection!!.addView(track, matchWidth())
        val mediaRow = LinearLayout(this).apply { gravity = Gravity.CENTER }
        mediaRow.addView(controlButton("|◀") { MediaSessionListener.skipPrevious() }, LinearLayout.LayoutParams(dp(64), dp(42)))
        play = controlButton("▶") { MediaSessionListener.playPause() }
        mediaRow.addView(play, LinearLayout.LayoutParams(dp(76), dp(42)))
        mediaRow.addView(controlButton("▶|") { MediaSessionListener.skipNext() }, LinearLayout.LayoutParams(dp(64), dp(42)))
        mediaSection!!.addView(mediaRow)
        panel.addView(mediaSection)
        val params = WindowManager.LayoutParams(
            dp(164), WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(6)
        }
        wm.addView(panel, params)
        island = panel
        updateSections(MediaSessionListener.isPlaying && !MediaSessionListener.trackTitle.isNullOrBlank())
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(android.view.animation.OvershootInterpolator(0.8f)).start()
        updateCompactPill(MediaSessionListener.isPlaying)
    }

    private fun updateSections(mediaActive: Boolean) {
        torchSection?.visibility = if (expanded && torchOn) View.VISIBLE else View.GONE
        mediaSection?.visibility = if (expanded && mediaActive) View.VISIBLE else View.GONE
        if (expanded && torchOn) power?.text = "Turn flashlight OFF"
        track?.text = listOfNotNull(MediaSessionListener.trackTitle, MediaSessionListener.trackArtist).joinToString("\n")
        play?.text = if (MediaSessionListener.isPlaying) "Ⅱ" else "▶"
    }

    private fun updateCompactPill(mediaActive: Boolean) {
        val bits = mutableListOf<String>()
        if (torchOn) bits.add("● FLASHLIGHT")
        if (mediaActive) bits.add("♪ MUSIC")
        header?.text = bits.joinToString("   ")
        val params = island?.layoutParams as? WindowManager.LayoutParams ?: return
        val wanted = if (expanded) dp(320) else dp(if (torchOn && mediaActive) 190 else 150)
        if (params.width != wanted) {
            params.width = wanted
            try { wm.updateViewLayout(island, params) } catch (_: Exception) {}
        }
    }

    private fun setExpanded(value: Boolean) {
        expanded = value
        val mediaActive = MediaSessionListener.isPlaying && !MediaSessionListener.trackTitle.isNullOrBlank()
        updateSections(mediaActive)
        updateCompactPill(mediaActive)
        val params = island?.layoutParams as? WindowManager.LayoutParams ?: return
        params.width = if (expanded) dp(320) else dp(if (torchOn && mediaActive) 190 else 150)
        params.y = if (expanded) dp(6) else dp(6)
        try { wm.updateViewLayout(island, params) } catch (_: Exception) {}
        island?.animate()?.scaleX(if (expanded) 1f else 0.98f)?.scaleY(if (expanded) 1f else 0.98f)
            ?.setDuration(220)?.setInterpolator(android.view.animation.AccelerateDecelerateInterpolator())?.start()
        if (expanded) {
            hideTask?.let { handler.removeCallbacks(it) }
        }
    }

    private fun hideIsland() {
        val view = island ?: return
        if (expanded) {
            expanded = false
            val task = Runnable { if (!torchOn && !MediaSessionListener.isPlaying) removeIsland() }
            hideTask = task
            handler.postDelayed(task, 1200)
        } else {
            removeIsland()
        }
    }

    private fun removeIsland() {
        val view = island ?: return
        island = null
        view.animate().alpha(0f).scaleX(0.82f).scaleY(0.82f).setDuration(180)
            .withEndAction { try { wm.removeView(view) } catch (_: Exception) {} }.start()
    }

    private fun toggleTorch(on: Boolean) {
        val id = cameraId ?: return
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return
        try {
            if (on) {
                if (Build.VERSION.SDK_INT >= 33 && maxStrength > 1) {
                    val level = (1 + ((strength - 1) * (maxStrength - 1) / 99)).coerceIn(1, maxStrength)
                    camera.turnOnTorchWithStrengthLevel(id, level)
                } else camera.setTorchMode(id, true)
            } else camera.setTorchMode(id, false)
            torchOn = on
            refreshState()
        } catch (_: Exception) {}
    }

    private fun setStrength(value: Int) {
        strength = value.coerceIn(1, 100)
        seek?.progress = strength
        strengthText?.text = "Torch strength  $strength%"
        if (torchOn) applyStrength()
    }

    private fun queueStrength() {
        pendingStrength?.let { handler.removeCallbacks(it) }
        val task = Runnable { applyStrength() }
        pendingStrength = task
        handler.postDelayed(task, 55L)
    }

    private fun applyStrength() {
        if (!torchOn || Build.VERSION.SDK_INT < 33 || maxStrength <= 1) return
        try {
            val level = (1 + ((strength - 1) * (maxStrength - 1) / 99)).coerceIn(1, maxStrength)
            camera.turnOnTorchWithStrengthLevel(cameraId ?: return, level)
        } catch (_: CameraAccessException) {}
        catch (_: SecurityException) {}
    }

    private fun controlButton(value: String, action: () -> Unit) = Button(this).apply {
        text = value; textSize = 17f; isAllCaps = false; setPadding(0, 0, 0, 0); setOnClickListener { action() }
    }
    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply { setColor(color); cornerRadius = radius }
    private fun matchWidth() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Dynamic Island", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }
    private fun notification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return builder.setContentTitle("Dynamic Island service").setContentText("Shows only during flashlight or music activity.")
            .setSmallIcon(android.R.drawable.ic_media_play).setOngoing(true).build()
    }

    override fun onDestroy() {
        pendingStrength?.let { handler.removeCallbacks(it) }
        hideTask?.let { handler.removeCallbacks(it) }
        if (mediaReceiverRegistered) try { unregisterReceiver(mediaReceiver) } catch (_: Exception) {}
        if (torchOn && cameraId != null) try { camera.setTorchMode(cameraId!!, false) } catch (_: Exception) {}
        island?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        island = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_TORCH_ON = "com.roshankhan.dynamicisland.TORCH_ON"
        const val ACTION_TORCH_OFF = "com.roshankhan.dynamicisland.TORCH_OFF"
        private const val CHANNEL_ID = "dynamic_island_service"
        private const val NOTIFICATION_ID = 1001
    }
}
