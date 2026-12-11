package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle

/** The button at the end of a row of the player's settings pages, such as Change, Retry or Sign in. */
@Composable
internal fun VideoPlayerRowButton(label: String, onClick: () -> Unit) {
    Button(label = label, onClick = onClick, style = ButtonStyle.Text, size = ButtonSize.Small)
}
