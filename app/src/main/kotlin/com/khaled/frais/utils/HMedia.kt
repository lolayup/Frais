package com.khaled.frais.utils

import android.content.ComponentName
import android.content.pm.ApplicationInfo
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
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

    // Explicit exceptions for media players that do not declare
    // CATEGORY_AUDIO or CATEGORY_VIDEO.
    private val explicitlySupportedMediaPackages = setOf(
        "io.github.aedev.flow.nightly"
    )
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

    private fun isSupportedMediaApp(packageName: String): Boolean {
        if (packageName in explicitlySupportedMediaPackages) {
            return true
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return false
        }

        return runCatching {
            val info = app.packageManager.getApplicationInfo(packageName, 0)

            info.category == ApplicationInfo.CATEGORY_AUDIO ||
                info.category == ApplicationInfo.CATEGORY_VIDEO
        }.getOrDefault(false)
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
        val eligibleControllers = controllers.orEmpty().filter {
            isSupportedMediaApp(it.packageName)
        }

        val newController = eligibleControllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: eligibleControllers.firstOrNull()

        if (newController?.sessionToken != activeController?.sessionToken) {
            activeController?.unregisterCallback(controllerCallback)
            activeController = newController
            activeController?.registerCallback(controllerCallback)
        }

        if (newController == null) {
            sessionLossHandler.removeCallbacks(sessionLossRunnable)
            _mediaState.value = MediaState()
            return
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

        if (!isSupportedMediaApp(controller.packageName)) {
            sessionLossHandler.removeCallbacks(sessionLossRunnable)
            controller.unregisterCallback(controllerCallback)
            activeController = null
            _mediaState.value = MediaState()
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
