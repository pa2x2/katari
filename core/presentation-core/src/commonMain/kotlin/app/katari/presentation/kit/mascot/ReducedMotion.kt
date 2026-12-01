package app.katari.presentation.kit.mascot

import androidx.compose.runtime.Composable

/**
 * Whether the system asks for less motion, followed as it changes: Android's Remove animations (an animator duration
 * scale of 0), and the desktop's reduced-motion setting.
 */
@Composable
internal expect fun rememberReducedMotion(): Boolean
