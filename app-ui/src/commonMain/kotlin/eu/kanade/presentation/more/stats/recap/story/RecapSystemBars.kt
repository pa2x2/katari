package eu.kanade.presentation.more.stats.recap.story

import androidx.compose.runtime.Composable

/** Keeps the system's own marks over a story, such as the time and battery, readable on a deep or a pale page. */
@Composable
internal expect fun RecapSystemBars(isDeep: Boolean)
