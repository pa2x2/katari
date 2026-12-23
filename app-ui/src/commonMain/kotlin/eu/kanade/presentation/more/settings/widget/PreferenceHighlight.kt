package eu.kanade.presentation.more.settings.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.surface.pulsingHighlight
import eu.kanade.presentation.more.settings.LocalPreferenceHighlight

/** Pulses the preference while it is the one to point out, such as the one a search result led to. */
@Composable
fun Modifier.preferenceHighlight(): Modifier = pulsingHighlight(LocalPreferenceHighlight.current)
