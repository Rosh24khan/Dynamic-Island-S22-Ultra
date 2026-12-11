package com.roshankhan.dynamicisland

import android.content.ComponentName
import android.content.Intent
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class MediaSessionListener : NotificationListenerService() {
    private var controllerCallback: MediaController.Callback? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshController()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) { refreshController() }
    override fun onNotificationRemoved(sbn: StatusBarNotification?) { refreshController() }
    override fun onListenerDisconnected() { releaseController(); super.onListenerDisconnected() }

    private fun refreshController() {
        try {
            val controllers = activeSessions(ComponentName(this, MediaSessionListener::class.java))
            val selected = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: controllers.firstOrNull { it.metadata != null }
            if (selected?.sessionToken != activeController?.sessionToken) {
                releaseController()
                activeController = selected
                selected?.let { controller ->
                    controllerCallback = object : MediaController.Callback() {
                        override fun onMetadataChanged(metadata: android.media.MediaMetadata?) { publish(controller) }
                        override fun onPlaybackStateChanged(state: PlaybackState?) { publish(controller) }
                        override fun onSessionDestroyed() { refreshController() }
                    }
                    controller.registerCallback(controllerCallback!!)
                }
            }
            activeController?.let { publish(it) } ?: publish(null)
        } catch (_: SecurityException) { publish(null) }
    }

    private fun publish(controller: MediaController?) {
        trackTitle = controller?.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)
        trackArtist = controller?.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST)
            ?: controller?.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        isPlaying = controller?.playbackState?.state == PlaybackState.STATE_PLAYING
        sendBroadcast(Intent(ACTION_MEDIA_CHANGED).setPackage(packageName))
    }

    private fun releaseController() {
        try { if (controllerCallback != null) activeController?.unregisterCallback(controllerCallback!!) } catch (_: Exception) {}
        controllerCallback = null
        activeController = null
    }

    companion object {
        const val ACTION_MEDIA_CHANGED = "com.roshankhan.dynamicisland.MEDIA_CHANGED"
        @Volatile var activeController: MediaController? = null
            private set
        @Volatile var trackTitle: String? = null
            private set
        @Volatile var trackArtist: String? = null
            private set
        @Volatile var isPlaying: Boolean = false
            private set

        fun playPause() {
            val c = activeController ?: return
            val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
            if (playing) c.transportControls.pause() else c.transportControls.play()
        }
        fun skipNext() { activeController?.transportControls?.skipToNext() }
        fun skipPrevious() { activeController?.transportControls?.skipToPrevious() }
    }
}
