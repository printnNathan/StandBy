package com.standby.clock.engine

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat

/**
 * Official Android NotificationListenerService powering two flagship StandBy features:
 * 1. Live Now Playing widget (Spotify, YouTube Music, Apple Music, podcasts, etc.) via MediaSessionManager.
 * 2. Minimalist iOS-style Live Alerts over StandBy (with lockscreen privacy protection).
 */
class StandByNotificationListenerService : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindBestMediaController(controllers.orEmpty())
        }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishCurrentControllerState()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishCurrentControllerState()
        }

        override fun onSessionDestroyed() {
            refreshMediaSessions()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        StandByMediaAndAlertsHub.setListenerConnected(true)
        StandByMediaAndAlertsHub.attachMediaBridge(object : MediaControlBridge {
            override fun togglePlayPause() {
                val controller = activeController ?: return
                val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
                if (isPlaying) {
                    controller.transportControls.pause()
                } else {
                    controller.transportControls.play()
                }
            }

            override fun skipNext() {
                activeController?.transportControls?.skipToNext()
            }

            override fun skipPrevious() {
                activeController?.transportControls?.skipToPrevious()
            }
        })

        mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        val component = ComponentName(this, StandByNotificationListenerService::class.java)
        runCatching {
            mediaSessionManager?.addOnActiveSessionsChangedListener(sessionsChangedListener, component)
        }
        refreshMediaSessions()
    }

    override fun onListenerDisconnected() {
        detachCurrentController()
        runCatching {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        }
        StandByMediaAndAlertsHub.setListenerConnected(false)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        // Always refresh media state in case a player just started
        refreshMediaSessions()

        // Only surface clean user-facing alerts while StandBy is visible
        if (!StandBySessionTracker.isStandByVisible) return
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return

        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val appLabel = resolveAppLabel(sbn.packageName)
        val publicExtras = notification.publicVersion?.extras
        val publicTitle = publicExtras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()?.takeIf { it.isNotBlank() }
        val publicMessage = publicExtras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()?.takeIf { it.isNotBlank() }

        StandByMediaAndAlertsHub.postLiveAlert(
            LiveAlertItem(
                id = "${sbn.key}_${sbn.postTime}",
                appName = appLabel,
                title = title.ifBlank { appLabel },
                message = text,
                timestampMs = sbn.postTime,
                visibility = notification.visibility,
                publicTitle = publicTitle,
                publicMessage = publicMessage
            )
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshMediaSessions()
    }

    private fun refreshMediaSessions() {
        val component = ComponentName(this, StandByNotificationListenerService::class.java)
        val controllers = runCatching {
            mediaSessionManager?.getActiveSessions(component)
        }.getOrNull().orEmpty()
        bindBestMediaController(controllers)
    }

    private fun bindBestMediaController(controllers: List<MediaController>) {
        // Prefer an actively playing session; otherwise fall back to the most recent media session
        val best = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull {
            val st = it.playbackState?.state
            st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING
        } ?: controllers.firstOrNull()

        if (best?.sessionToken != activeController?.sessionToken) {
            detachCurrentController()
            activeController = best
            activeController?.registerCallback(controllerCallback)
        }
        publishCurrentControllerState()
    }

    private fun detachCurrentController() {
        activeController?.let {
            runCatching { it.unregisterCallback(controllerCallback) }
        }
        activeController = null
    }

    private fun publishCurrentControllerState() {
        val controller = activeController
        if (controller == null) {
            StandByMediaAndAlertsHub.updateNowPlaying(NowPlayingState())
            return
        }

        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val art = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING

        StandByMediaAndAlertsHub.updateNowPlaying(
            NowPlayingState(
                hasActiveSession = title.isNotBlank() || isPlaying,
                title = title.ifBlank { "Mídia em reprodução" },
                artist = artist,
                appName = resolveAppLabel(controller.packageName),
                isPlaying = isPlaying,
                albumArt = art
            )
        )
    }

    private fun resolveAppLabel(pkg: String): String {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(pkg, 0)
            }
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))
    }

    companion object {
        /**
         * BUG-12 fix: use NotificationManagerCompat.getEnabledListenerPackages() instead of
         * substring contains() so sibling packages with a matching prefix never false-positive.
         */
        fun isNotificationAccessEnabled(context: Context): Boolean {
            return NotificationManagerCompat
                .getEnabledListenerPackages(context)
                .contains(context.packageName)
        }
    }
}
