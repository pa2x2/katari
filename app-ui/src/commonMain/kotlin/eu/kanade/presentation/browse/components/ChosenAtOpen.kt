package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * What was [chosen] when a filter sheet opened, or first had its rows [loaded]. A sheet that lists the chosen rows
 * apart from the others orders them by it, so a pressed row stays in place and moves the next time the sheet opens.
 */
@Composable
internal fun rememberChosenAtOpen(chosen: Set<String>, loaded: Boolean): Set<String> {
    var atOpen by rememberSaveable { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(loaded) {
        if (atOpen == null && loaded) atOpen = chosen.toList()
    }
    return atOpen?.toSet() ?: chosen
}
