package com.khaled.frais.ui.motion

import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import kotlin.math.abs

/**
 * Predictive, gesture-driven pager transition modifier.
 * Completely hides side pages until swiped, while keeping the current page fully visible.
 */
fun Modifier.predictivePageTransition(
    pagerState: PagerState,
    page: Int
): Modifier {
    val isCurrent = page == pagerState.currentPage

    return this
        .zIndex(if (isCurrent) 1f else 0f)
        .graphicsLayer {
            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val absOffset = abs(pageOffset)

            // If it's not the current page and there is no swipe offset, hide side preview completely
            if (!isCurrent && absOffset == 0f) {
                alpha = 0f
                return@graphicsLayer
            }

            val scale = lerp(
                start = 0.92f,
                stop = 1.0f,
                fraction = (1f - absOffset).coerceIn(0f, 1f)
            )
            scaleX = scale
            scaleY = scale

            alpha = lerp(
                start = 0f,
                stop = 1.0f,
                fraction = (1f - absOffset).coerceIn(0f, 1f)
            )

            translationX = pageOffset * size.width * 0.2f
        }
}
