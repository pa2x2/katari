package eu.kanade.presentation.util

import androidx.compose.animation.ContentTransform
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import soup.compose.material.motion.animation.materialSharedAxisX
import soup.compose.material.motion.animation.rememberSlideDistance

/** How one page takes another's place: one further on comes from the end of the line, one before it from the start. */
@Composable
internal fun rememberPageSlide(): (onward: Boolean) -> ContentTransform {
    val distance = rememberSlideDistance()
    val isRightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    return remember(distance, isRightToLeft) {
        { onward -> materialSharedAxisX(forward = onward != isRightToLeft, slideDistance = distance) }
    }
}
