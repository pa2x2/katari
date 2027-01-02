package eu.kanade.tachiyomi.ui.reader.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings

/**
 * The reader's own brightness, or 0 while it is off: up to 100 it is how bright the screen is, and down to -75 how far
 * the pages are dimmed on a screen at its darkest.
 */
@Composable
internal fun MangaReaderSettingsBindings.brightness(): Int {
    val on = customBrightness.state.collectAsState().value.effectiveValue
    val value = customBrightnessValue.state.collectAsState().value.effectiveValue
    return if (on) value else 0
}
