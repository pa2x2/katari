package eu.kanade.presentation.more.settings.screen.data.automatic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.theme.ContentTone
import app.katari.ui.di.LocalAppUiGraph
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationState
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationsViewModel
import eu.kanade.presentation.more.settings.screen.data.destination.backupDestinationSummary
import eu.kanade.presentation.more.settings.screen.data.destination.backupHeadline
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * How often automatic backups run and where they go, such as "Every 12 hours · to Storage location". A destination
 * that can't take them, such as a disconnected sync server, isn't named.
 */
@Composable
fun automaticBackupsSummary(interval: Int, states: List<BackupDestinationState>): String {
    val every = backupIntervalEntries()[interval] ?: interval.toString()
    // Until each has said where it is, one that works would first show as one that doesn't
    if (interval == 0 || states.any { it.place == null }) return every
    val names = states.filter { it.isAutomatic && it.isSetUp }.map { stringResource(it.destination.name) }
    return if (names.isEmpty()) {
        stringResource(MR.strings.automatic_backups_nowhere, every)
    } else {
        stringResource(MR.strings.automatic_backups_to, every, names.joinToNames())
    }
}

/**
 * How automatic backups stand, under their summary: a destination that failed or waits to back up, in its tone, or
 * else when the last backup was made. Null while automatic backups are off. A destination's state carries its name
 * where backups go to more than one, or where the summary doesn't name it as it stopped working.
 */
@Composable
fun automaticBackupsState(interval: Int, states: List<BackupDestinationState>): TonedSpan? {
    // One the person disconnected takes no backups and is no problem
    val automatic = states.filter {
        it.isAutomatic && (it.place as? BackupDestinationPlace.NeedsSetup)?.isProblem != false
    }
    if (interval == 0 || automatic.isEmpty()) return null
    val summaries = automatic.map { it to backupDestinationSummary(it) }
    val attention = summaries.firstOrNull { (_, summary) -> summary.isProblem }
        ?: summaries.firstOrNull { (_, summary) -> summary.tone != ContentTone.Inherit }
    if (attention != null) {
        val (state, summary) = attention
        val text = if (automatic.size > 1 || !state.isSetUp) {
            stringResource(
                MR.strings.name_value,
                stringResource(state.destination.name),
                summary.text,
            )
        } else {
            summary.text
        }
        return TonedSpan(text, summary.tone)
    }
    val latest = automatic.firstOrNull { it.isBackingUp } ?: automatic.maxBy { it.lastBackupAt }
    return TonedSpan(backupHeadline(latest))
}

/**
 * How automatic backups stand while that needs looking into (a destination that failed or waits to back up), for the
 * row leading to them, such as Settings' Data and storage; null while they are off, not offered or fine.
 */
@Composable
fun rememberAutomaticBackupsAttention(): TonedSpan? {
    val graph = LocalAppUiGraph.current
    if (!remember(graph) { graph.backupCreateSchedule }.isAutomaticBackupOffered) return null
    val interval by graph.backupPreferences.backupInterval.collectAsState()
    val states by metroViewModel<BackupDestinationsViewModel>().states.collectAsState()
    return automaticBackupsState(interval, states)?.takeIf { it.tone != ContentTone.Inherit }
}
