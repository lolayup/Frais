package com.khaled.frais.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object HVolume {
    data class VolumeState(
        val currentVolume: Int = 0,
        val maxVolume: Int = 15,
        val minVolume: Int = 0,
        val isMuted: Boolean = false,
    )

    private val _volumeState = MutableStateFlow(VolumeState())
    val volumeState = _volumeState.asStateFlow()

    private var isReceiverRegistered = false

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "android.media.VOLUME_CHANGED_ACTION") {
                val streamType = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
                if ((streamType == AudioManager.STREAM_MUSIC) || (streamType == -1)) {
                    context?.let { updateVolumeState(it) }
                }
            }
        }
    }

    fun init(context: Context) {
        updateVolumeState(context)
        registerReceiver(context)
    }

    @Synchronized
    fun registerReceiver(context: Context) {
        if (isReceiverRegistered) return
        runCatching {
            val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
            val appContext = context.applicationContext
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(
                    volumeReceiver,
                    filter,
                    Context.RECEIVER_NOT_EXPORTED
                )
            } else {
                appContext.registerReceiver(volumeReceiver, filter)
            }
            isReceiverRegistered = true
        }
    }

    fun updateVolumeState(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            audioManager.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        } else 0
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val isMuted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC)

        _volumeState.value = VolumeState(
            currentVolume = current,
            maxVolume = max,
            minVolume = min,
            isMuted = isMuted,
        )
    }

    fun setVolume(context: Context, volume: Int) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            audioManager.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        } else 0
        val target = volume.coerceIn(min, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        updateVolumeState(context)
    }

    fun toggleMute(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val isMuted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC)
        val direction = if (isMuted) AudioManager.ADJUST_UNMUTE else AudioManager.ADJUST_MUTE
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0)
        updateVolumeState(context)
    }
}
