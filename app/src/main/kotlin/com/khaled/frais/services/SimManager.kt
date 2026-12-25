package com.khaled.frais.services

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager

data class SimInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String,
    val phoneAccountHandle: PhoneAccountHandle?
)

object SimManager {

    @SuppressLint("MissingPermission")
    fun getActiveSims(context: Context): List<SimInfo> {
        return runCatching {
            val subscriptionManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
                ?: return emptyList()
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager

            val subs: List<SubscriptionInfo> = subscriptionManager.activeSubscriptionInfoList ?: emptyList()
            val phoneAccounts = runCatching { telecomManager?.callCapablePhoneAccounts }.getOrNull() ?: emptyList()

            subs.map { subInfo ->
                val matchingAccount = phoneAccounts.firstOrNull { handle ->
                    handle.id == subInfo.subscriptionId.toString() ||
                    handle.id == subInfo.iccId ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && handle.id.contains(subInfo.subscriptionId.toString()))
                } ?: phoneAccounts.getOrNull(subInfo.simSlotIndex)

                SimInfo(
                    subscriptionId = subInfo.subscriptionId,
                    slotIndex = subInfo.simSlotIndex,
                    displayName = (subInfo.displayName ?: "SIM ${subInfo.simSlotIndex + 1}").toString(),
                    carrierName = (subInfo.carrierName ?: "SIM ${subInfo.simSlotIndex + 1}").toString(),
                    phoneAccountHandle = matchingAccount
                )
            }
        }.getOrElse { emptyList() }
    }
}
