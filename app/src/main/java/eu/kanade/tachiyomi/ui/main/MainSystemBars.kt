package eu.kanade.tachiyomi.ui.main

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.katari.presentation.kit.feedback.isLight
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.isLight
import eu.kanade.presentation.components.DownloadedOnlyBannerTone
import eu.kanade.presentation.components.IncognitoModeBannerTone
import eu.kanade.presentation.components.IndexingBannerTone

/**
 * Draws the main screen edge to edge behind see-through system bars. The status bar's icons turn dark over a light
 * fill, which is the topmost of [banners] or else the screen's; the navigation bar's follow the system's theme.
 */
@Composable
internal fun ComponentActivity.MainSystemBars(banners: AppStateBannerState) {
    val darkTheme = isSystemInDarkTheme()
    val topBanner = when {
        banners.indexing -> IndexingBannerTone
        banners.downloadedOnly -> DownloadedOnlyBannerTone
        banners.incognito -> IncognitoModeBannerTone
        else -> null
    }
    val lightStatusBar = topBanner?.isLight() ?: SurfaceContainer.Surface.isLight()
    LaunchedEffect(darkTheme, lightStatusBar) {
        val lightStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.BLACK)
        val darkStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(
            statusBarStyle = if (lightStatusBar) lightStyle else darkStyle,
            navigationBarStyle = if (darkTheme) darkStyle else lightStyle,
        )
    }
}
