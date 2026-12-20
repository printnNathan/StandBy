package com.standby.clock.engine

import android.app.Notification
import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NowPlayingState(
    val hasActiveSession: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val appName: String = "",
    val isPlaying: Boolean = false,
    val albumArt: Bitmap? = null
)

data class LiveAlertItem(
    val id: String,
    val appName: String,
    val title: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val visibility: Int = Notification.VISIBILITY_PRIVATE,
    val publicTitle: String? = null,
    val publicMessage: String? = null
)

data class ResolvedLiveAlert(
    val id: String,
    val appName: String,
    val title: String,
    val message: String,
    val isRedacted: Boolean
)

interface MediaControlBridge {
    fun togglePlayPause()
    fun skipNext()
    fun skipPrevious()
}

/**
 * Shared in-process hub updated in real time by StandByNotificationListenerService
 * for both the Now Playing widget (Spotify, YouTube Music, etc.) and iOS-style Live Alerts.
 */
object StandByMediaAndAlertsHub {

    private val _nowPlaying = MutableStateFlow(NowPlayingState())
    val nowPlaying: StateFlow<NowPlayingState> = _nowPlaying.asStateFlow()

    private val _latestAlert = MutableStateFlow<LiveAlertItem?>(null)
    val latestAlert: StateFlow<LiveAlertItem?> = _latestAlert.asStateFlow()

    private val _isListenerConnected = MutableStateFlow(false)
    val isListenerConnected: StateFlow<Boolean> = _isListenerConnected.asStateFlow()

    @Volatile
    private var mediaBridge: MediaControlBridge? = null

    fun setListenerConnected(connected: Boolean) {
        _isListenerConnected.value = connected
        if (!connected) {
            mediaBridge = null
            _nowPlaying.value = NowPlayingState()
            // SEC-08 fix: clear any cached alert when listener disconnects
            _latestAlert.value = null
        }
    }

    /**
     * SEC-08 privacy resolver:
     * - While device is locked, VISIBILITY_SECRET notifications are completely suppressed (returns null).
     * - While device is locked, VISIBILITY_PRIVATE notifications (or any alert when
     *   hideAlertContentWhenLocked is true) never reveal the raw private title/message:
     *   they use publicVersion only if hideAlertContentWhenLocked is false, otherwise redacted text.
     */
    fun resolveDisplayAlert(
        alert: LiveAlertItem?,
        isDeviceLocked: Boolean,
        hideAlertContentWhenLocked: Boolean
    ): ResolvedLiveAlert? {
        if (alert == null) return null
        if (!isDeviceLocked) {
            return ResolvedLiveAlert(
                id = alert.id,
                appName = alert.appName,
                title = alert.title,
                message = alert.message,
                isRedacted = false
            )
        }

        if (alert.visibility == Notification.VISIBILITY_SECRET) {
            return null
        }

        val mustRedact = hideAlertContentWhenLocked || alert.visibility != Notification.VISIBILITY_PUBLIC
        if (mustRedact) {
            val canShowPublicVersion = !hideAlertContentWhenLocked &&
                alert.visibility == Notification.VISIBILITY_PRIVATE &&
                (!alert.publicTitle.isNullOrBlank() || !alert.publicMessage.isNullOrBlank())

            return if (canShowPublicVersion) {
                ResolvedLiveAlert(
                    id = alert.id,
                    appName = alert.appName,
                    title = alert.publicTitle.orEmpty().ifBlank { alert.appName },
                    message = alert.publicMessage.orEmpty(),
                    isRedacted = true
                )
            } else {
                ResolvedLiveAlert(
                    id = alert.id,
                    appName = alert.appName,
                    title = "Nova notificação",
                    message = "Desbloqueie para ver o conteúdo",
                    isRedacted = true
                )
            }
        }

        return ResolvedLiveAlert(
            id = alert.id,
            appName = alert.appName,
            title = alert.title,
            message = alert.message,
            isRedacted = false
        )
    }

    fun attachMediaBridge(bridge: MediaControlBridge?) {
        mediaBridge = bridge
    }

    fun updateNowPlaying(state: NowPlayingState) {
        _nowPlaying.value = state
    }

    fun postLiveAlert(alert: LiveAlertItem) {
        _latestAlert.value = alert
    }

    fun dismissCurrentAlert() {
        _latestAlert.value = null
    }

    fun togglePlayPause() = mediaBridge?.togglePlayPause()
    fun skipNext() = mediaBridge?.skipNext()
    fun skipPrevious() = mediaBridge?.skipPrevious()
}
