package com.roshankhan.dynamicisland

import android.content.ComponentName
import android.content.Intent
import android.media.session.MediaController
import android.media.session.MediaSessionManager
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
    override fun onListenerDisconnected() {
        releaseController()
        super.onListenerDisconnected()
    }

    private fun refreshController() {
        try {
            // Active sessions are exposed by MediaSessionManager, not NotificationListenerService.
            val sessionManager = getSystemService(MediaSessionManager::class.java)
            val controllers: List<MediaController> =
                sessionManager.getActiveSessions(ComponentName(this, MediaSessionListener::class.java))
            val selected: MediaController? =
                controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                    ?: controllers.firstOrNull { it.metadata != null }

            if (selected?.sessionToken != activeController?.sessionToken) {
                releaseController()
                activeController = selected
                if (selected != null) {
                    val callback = object : MediaController.Callback() {
                        override fun onMetadataChanged(metadata: android.media.MediaMetadata?) {
                            publish(selected)
                        }
                        override fun onPlaybackStateChanged(state: PlaybackState?) {
                            publish(selected)
                        }
                        override fun onSessionDestroyed() {
                            refreshController()
                        }
                    }
                    controllerCallback = callback
                    selected.registerCallback(callback)
                }
            }
            val current = activeController
            if (current != null) publish(current) else publish(null)
        } catch (_: SecurityException) {
            publish(null)
        } catch (_: IllegalStateException) {
            publish(null)
        }
    }

    private fun publish(controller: MediaController?) {
        trackTitle = controller?.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)
        trackArtist = controller?.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST)
            ?: controller?.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        isPlaying = controller?.playbackState?.state == PlaybackState.STATE_PLAYING
        sendBroadcast(Intent(ACTION_MEDIA_CHANGED).setPackage(packageName))
    }

    private fun releaseController() {
        val callback = controllerCallback
        val controller = activeController
        if (callback != null && controller != null) {
            try { controller.unregisterCallback(callback) } catch (_: Exception) {}
        }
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
            val controller = activeController ?: return
            if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        }
        fun skipNext() { activeController?.transportControls?.skipToNext() }
        fun skipPrevious() { activeController?.transportControls?.skipToPrevious() }
    }
}
