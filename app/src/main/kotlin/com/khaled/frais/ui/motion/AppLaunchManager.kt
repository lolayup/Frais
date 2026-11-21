package com.khaled.frais.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

object AppLaunchManager {
    val launchingPackage = MutableStateFlow<String?>(null)
}

fun Modifier.appLaunchPhysics(packageName: String): Modifier = composed {
    val launchingPkg by AppLaunchManager.launchingPackage.collectAsState()
    val isLaunching = launchingPkg == packageName

    val scaleAnim = remember { Animatable(1f) }
    val alphaAnim = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(isLaunching) {
        if (isLaunching) {
            scope.launch {
                scaleAnim.animateTo(
                    targetValue = 2.2f,
                    animationSpec = spring(stiffness = 400f, dampingRatio = 0.8f)
                )
            }
            scope.launch {
                alphaAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(280)
                )
            }
        } else {
            scaleAnim.snapTo(1f)
            alphaAnim.snapTo(1f)
        }
    }

    this.graphicsLayer {
        scaleX = scaleAnim.value
        scaleY = scaleAnim.value
        alpha = alphaAnim.value
        transformOrigin = TransformOrigin.Center
    }
}
