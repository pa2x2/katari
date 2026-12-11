package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.navigation.viewerSidesPadding

@Composable
internal fun Modifier.videoPlayerSafeContentPadding(
    includeTop: Boolean = false,
    includeBottom: Boolean = false,
): Modifier {
    val vertical = when {
        includeTop && includeBottom -> WindowInsetsSides.Vertical
        includeTop -> WindowInsetsSides.Top
        includeBottom -> WindowInsetsSides.Bottom
        else -> null
    }
    val sides = viewerSidesPadding()
    return if (vertical == null) sides else sides.windowInsetsPadding(WindowInsets.safeDrawing.only(vertical))
}
