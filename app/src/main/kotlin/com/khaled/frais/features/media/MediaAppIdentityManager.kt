package com.khaled.frais.features.media

import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.khaled.frais.app.FraisData
import com.khaled.frais.utils.HLog
import com.khaled.frais.utils.HMedia
import com.khaled.frais.utils.HShizuku
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import rikka.shizuku.Shizuku

object MediaAppIdentityManager {
    private val _dominantColor = MutableStateFlow<Color?>(null)
    val dominantColor: StateFlow<Color?> = _dominantColor.asStateFlow()

    private val _mediaPalette = MutableStateFlow<MediaThemePalette?>(null)
    val mediaPalette: StateFlow<MediaThemePalette?> = _mediaPalette.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    init {
        val pendingHex = FraisData.pendingSystemDynamicColor
        if (!pendingHex.isNullOrBlank()) {
            applySystemColorViaShizuku(pendingHex)
        }

        scope.launch {
            HMedia.mediaState.collect { state ->
                handleMediaState(state)
            }
        }
    }

    private var lastArtworkProcessedTime = 0L
    private var lastPackageName: String? = null

    private fun handleMediaState(state: HMedia.MediaState) {
        val pkg = state.packageName
        val artwork = state.artwork

        if (pkg.isNullOrBlank() || artwork == null) {
            return
        }

        val now = System.currentTimeMillis()
        val isDifferentPackage = lastPackageName != pkg

        if (isDifferentPackage || (now - lastArtworkProcessedTime >= 3000L)) {
            lastPackageName = pkg
            lastArtworkProcessedTime = now

            val palette = MediaThemePalette.fromBitmap(artwork)
            _dominantColor.value = palette.dominant
            _mediaPalette.value = palette

            val hex = String.format("#%06X", (0xFFFFFF and palette.dominant.toArgb()))
            FraisData.pendingSystemDynamicColor = hex
            applySystemColorViaShizuku(hex)
        }
    }

    private fun applySystemColorViaShizuku(hex: String) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                if (com.khaled.frais.utils.ShizukuHelper.isShizukuGranted()) {
                    val success = HShizuku.setSystemDynamicColor(hex)
                    if (success) {
                        HLog.i("Frais", "Successfully applied pending system dynamic color $hex via Shizuku/Root on restart")
                    } else {
                        HLog.i("Frais", "Failed to apply pending system dynamic color via Shizuku/Root")
                    }
                }
            }.onFailure {
                HLog.e(it)
            }
        }
    }
}
