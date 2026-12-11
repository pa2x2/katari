package app.katari.entry.viewer.chrome.ui.window

import androidx.compose.runtime.Composable

// The system honours keeping the screen on only while the activity's window is visible, so it counts as shown here.
@Composable
internal actual fun windowShown(): Boolean? = true
