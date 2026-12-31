package app.katari.presentation.kit.focus

import androidx.compose.runtime.Composable

/**
 * Whether a screen reader such as TalkBack moves over the screen, whose user finds the controls one by one and takes a
 * while to: what hides or moves on by itself waits for them, such as the player's controls or a recap's pages. The
 * desktop app can't tell, so it is false there.
 */
@Composable
expect fun usesScreenReader(): Boolean
