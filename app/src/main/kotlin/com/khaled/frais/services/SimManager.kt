package com.khaled.frais.services

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

data class SimInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String,
    val phoneAccountHandle: PhoneAccountHandle?
)

object SimManager {

    @SuppressLint("MissingPermission")
    fun getOwnPhoneNumbers(context: Context): List<String> {
        val hasPhoneStatePermission =
            context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
                PackageManager.PERMISSION_GRANTED

        val hasPhoneNumberPermission =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                context.checkSelfPermission(Manifest.permission.READ_PHONE_NUMBERS) ==
                    PackageManager.PERMISSION_GRANTED

        if (!hasPhoneStatePermission || !hasPhoneNumberPermission) {
            return emptyList()
        }

        val subscriptionManager =
            context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE)
                    as? SubscriptionManager ?: return emptyList()

        val telephonyManager =
            context.getSystemService(Context.TELEPHONY_SERVICE)
                    as? TelephonyManager ?: return emptyList()

        return runCatching {
            val subscriptions =
                subscriptionManager.activeSubscriptionInfoList.orEmpty()

            subscriptions.mapNotNull { subscription ->
                val scopedManager =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        telephonyManager.createForSubscriptionId(
                            subscription.subscriptionId
                        )
                    } else {
                        telephonyManager
                    }

                val systemNumber =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        runCatching {
                            subscriptionManager.getPhoneNumber(
                                subscription.subscriptionId
                            )
                        }.getOrNull()
                    } else {
                        null
                    }

                val number = systemNumber?.takeIf { it.isNotBlank() }
                    ?: runCatching { scopedManager.line1Number }.getOrNull()

                number?.trim()?.takeIf { it.isNotBlank() }
            }.distinct()
        }.getOrElse {
            emptyList()
        }
    }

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
