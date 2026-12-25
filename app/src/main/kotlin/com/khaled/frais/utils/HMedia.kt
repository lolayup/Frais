package com.khaled.frais.utils

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import com.khaled.frais.FraisApp.Companion.app
import com.khaled.frais.services.FraisNotificationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object HMedia {
    data class MediaState(
        val isPlaying: Boolean = false,
        val title: String? = null,
        val artist: String? = null,
        val packageName: String? = null,
        val position: Long = 0L,
        val duration: Long = 0L,
        val lastPositionUpdateTime: Long = 0L,
        val playbackSpeed: Float = 1.0f,
        val hasSession: Boolean = false,
        val artwork: Bitmap? = null,
    )

    private val _mediaState = MutableStateFlow(MediaState())
    val mediaState = _mediaState.asStateFlow()

    private var activeController: MediaController? = null
    private var isSessionListenerRegistered = false

    private val sessionManager by lazy {
        app.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            updateState(refreshArtwork = false)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            updateState(refreshArtwork = true)
        }

        override fun onSessionDestroyed() {
            activeController?.unregisterCallback(this)
            activeController = null
            findActiveSession()
        }
    }

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        updateActiveController(controllers)
    }

    fun init() {
        ensureListening()
        findActiveSession()
    }

    @Synchronized
    fun ensureListening() {
        if (isSessionListenerRegistered) return
        if (!isNotificationAccessGranted(app)) return

        runCatching {
            val listenerComponent = ComponentName(app, FraisNotificationListener::class.java)
            sessionManager?.addOnActiveSessionsChangedListener(
                activeSessionsListener,
                listenerComponent,
                Handler(Looper.getMainLooper())
            )
            isSessionListenerRegistered = true
        }
    }

    fun findActiveSession() {
        ensureListening()
        if (!isNotificationAccessGranted(app)) {
            _mediaState.value = MediaState(hasSession = false)
            return
        }

        runCatching {
            val listenerComponent = ComponentName(app, FraisNotificationListener::class.java)
            val controllers = sessionManager?.getActiveSessions(listenerComponent) ?: emptyList()
            updateActiveController(controllers)
        }.onFailure {
            _mediaState.value = MediaState(hasSession = false)
        }
    }

    @Synchronized
    private fun updateActiveController(controllers: List<MediaController>?) {
        val newController = controllers?.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers?.firstOrNull()

        if (newController?.sessionToken != activeController?.sessionToken) {
            activeController?.unregisterCallback(controllerCallback)
            activeController = newController
            activeController?.registerCallback(controllerCallback)
        }
        updateState(refreshArtwork = true)
    }

    private val sessionLossHandler = Handler(Looper.getMainLooper())
    private val sessionLossRunnable = Runnable {
        _mediaState.value = MediaState(hasSession = false)
    }

    fun updateState(refreshArtwork: Boolean = false) {
        val controller = activeController

        if (controller == null) {
            sessionLossHandler.removeCallbacks(sessionLossRunnable)
            sessionLossHandler.postDelayed(sessionLossRunnable, 800L)
            return
        }

        sessionLossHandler.removeCallbacks(sessionLossRunnable)

        val playbackState = controller.playbackState
        val metadata = controller.metadata
        val previousArtwork = _mediaState.value.artwork

        val artwork = if (refreshArtwork) {
            val newArtwork = metadata?.let {
                it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART)
                    ?: it.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            }

            when {
                newArtwork == null -> previousArtwork
                newArtwork === previousArtwork -> previousArtwork
                previousArtwork != null &&
                    !previousArtwork.isRecycled &&
                    !newArtwork.isRecycled &&
                    previousArtwork.sameAs(newArtwork) -> previousArtwork
                else -> newArtwork
            }
        } else {
            previousArtwork
        }

        _mediaState.value = MediaState(
            isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING,
            title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_AUTHOR),
            packageName = controller.packageName,
            position = playbackState?.position ?: 0L,
            duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            lastPositionUpdateTime = playbackState?.lastPositionUpdateTime ?: 0L,
            playbackSpeed = playbackState?.playbackSpeed ?: 1.0f,
            hasSession = true,
            artwork = artwork,
        )
    }

    fun getCurrentPosition(): Long {
        val state = _mediaState.value
        if (!state.isPlaying || (state.lastPositionUpdateTime <= 0)) {
            return state.position
        }
        val timeDiff = SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
        val current = state.position + (timeDiff * state.playbackSpeed).toLong()
        return if (state.duration > 0) current.coerceIn(0L, state.duration) else current.coerceAtLeast(0L)
    }

    fun togglePlayback() {
        val controller = activeController ?: return
        val playbackState = controller.playbackState?.state
        if (playbackState == PlaybackState.STATE_PLAYING) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    fun skipNext() {
        activeController?.transportControls?.skipToNext()
    }

    fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }

    fun seekTo(positionMs: Long) {
        activeController?.transportControls?.seekTo(positionMs)
        _mediaState.value = _mediaState.value.copy(
            position = positionMs,
            lastPositionUpdateTime = SystemClock.elapsedRealtime(),
        )
    }

    fun isNotificationAccessGranted(context: Context): Boolean {
        val enabledNotificationListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return enabledNotificationListeners.contains(context.packageName)
    }
}
