package app.katari.presentation.kit.motion

import androidx.compose.runtime.Composable

/**
 * Whether the system asks for less motion, followed as it changes: Android's Remove animations (an animator duration
 * scale of 0), and the desktop's reduced-motion setting.
 */
@Composable
expect fun rememberReducedMotion(): Boolean
