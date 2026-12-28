package eu.kanade.presentation.more.stats.recap.story

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat

@Composable
internal actual fun RecapSystemBars(isDeep: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val controller = remember(window) { WindowCompat.getInsetsController(window, window.decorView) }
    DisposableEffect(controller) {
        val lightStatusBar = controller.isAppearanceLightStatusBars
        val lightNavigationBar = controller.isAppearanceLightNavigationBars
        onDispose {
            controller.isAppearanceLightStatusBars = lightStatusBar
            controller.isAppearanceLightNavigationBars = lightNavigationBar
        }
    }
    SideEffect {
        controller.isAppearanceLightStatusBars = !isDeep
        controller.isAppearanceLightNavigationBars = !isDeep
    }
}
