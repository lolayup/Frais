package com.khaled.frais.models

import android.telecom.Call

sealed class PhoneState {
    data object NoCall : PhoneState()
    data class SingleCall(val call: Call) : PhoneState()
    data class TwoCalls(val active: Call, val onHold: Call) : PhoneState()
}
