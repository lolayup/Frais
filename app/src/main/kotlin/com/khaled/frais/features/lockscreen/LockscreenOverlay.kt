package com.khaled.frais.features.lockscreen

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.khaled.frais.app.FraisData
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.khaled.frais.ui.theme.NothingRed

@Composable
fun LockscreenOverlay(
    modifier: Modifier = Modifier,
    onUnlock: () -> Unit = {},
) {
    val isLocked by LockscreenState.isLocked.collectAsState()
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var isPromptShowing by remember { mutableStateOf(false) }

    val handleUnlock: () -> Unit = remember(activity, context, isLocked, isPromptShowing) {
        {
            if (isLocked && !isPromptShowing) {
                if ((activity != null) && BiometricHelper.canAuthenticate(activity)) {
                    isPromptShowing = true
                    BiometricHelper.promptBiometric(
                        activity = activity,
                        onSuccess = {
                            isPromptShowing = false
                            val keyguardManager = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                keyguardManager?.requestDismissKeyguard(activity, null)
                            }
                            LockscreenState.unlock()
                            onUnlock()
                        },
                        onError = {
                            isPromptShowing = false
                        }
                    )
                } else {
                    LockscreenState.unlock()
                    onUnlock()
                }
            }
        }
    }

    BackHandler(enabled = isLocked) {
        handleUnlock()
    }

    val touchLockscreenEnabled by me.zhanghai.compose.preference.rememberPreferenceState("touch_lockscreen_enabled", false)

    AnimatedVisibility(
        visible = isLocked,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (!touchLockscreenEnabled) {
                            handleUnlock()
                        }
                    }
                )
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        if (dragAmount < -20f) {
                            change.consume()
                            handleUnlock()
                        }
                    }
                }
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(Modifier.height(16.dp))

                LockscreenClock()

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LockscreenNotifications()
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    IconButton(
                        onClick = { handleUnlock() },
                        modifier = Modifier
                            .size(64.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), CircleShape)
                    ) {
                        Icon(
                            imageVector = if (BiometricHelper.canAuthenticate(context)) Icons.Default.Fingerprint else Icons.Default.Lock,
                            contentDescription = "Unlock",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "SWIPE OR TAP TO UNLOCK",
                        style = MaterialTheme.typography.labelSmall,
                        color = NothingRed,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        modifier = Modifier.clickable { handleUnlock() }
                    )
                }
            }
        }
    }
}


