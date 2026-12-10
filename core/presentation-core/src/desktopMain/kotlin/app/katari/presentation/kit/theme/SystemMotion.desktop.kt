package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState

@Composable
internal actual fun rememberSystemReducedMotion(): Boolean =
    rememberKatariThemeGraph().systemReducedMotion.prefersReducedMotion.collectAsState().value
