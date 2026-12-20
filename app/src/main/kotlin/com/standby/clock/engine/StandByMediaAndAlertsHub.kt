package com.standby.clock.engine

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
    val timestampMs: Long = System.currentTimeMillis()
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
        }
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
