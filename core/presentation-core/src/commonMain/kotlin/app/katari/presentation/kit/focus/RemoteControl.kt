package app.katari.presentation.kit.focus

import androidx.compose.runtime.Composable

/**
 * Whether the device is worked with a remote, as a TV is: arrows, OK and Back, without the Tab and Menu keys a keyboard
 * has. What only those reach needs another way there.
 */
@Composable
expect fun workedByRemote(): Boolean
