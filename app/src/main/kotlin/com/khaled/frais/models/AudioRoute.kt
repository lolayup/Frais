package com.khaled.frais.models

import android.telecom.CallAudioState

enum class AudioRoute(val route: Int) {
    EARPIECE(CallAudioState.ROUTE_EARPIECE),
    SPEAKER(CallAudioState.ROUTE_SPEAKER),
    BLUETOOTH(CallAudioState.ROUTE_BLUETOOTH),
    WIRED_HEADSET(CallAudioState.ROUTE_WIRED_HEADSET);

    companion object {
        fun fromRoute(route: Int): AudioRoute? {
            return entries.find { it.route == route }
        }
    }
}
