package app.katari.presentation.kit.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import app.katari.presentation.kit.theme.rememberKatariThemeGraph

@Composable
actual fun rememberReducedMotion(): Boolean =
    rememberKatariThemeGraph().systemReducedMotion.prefersReducedMotion.collectAsState().value
