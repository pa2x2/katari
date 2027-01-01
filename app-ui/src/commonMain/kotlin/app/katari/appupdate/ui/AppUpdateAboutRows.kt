package app.katari.appupdate.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.appupdate.AppUpdateController
import app.katari.appupdate.AppUpdatePreferences
import app.katari.appupdate.AppUpdateStatus
import app.katari.appupdate.check.AppUpdateChannel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.screen.data.CreateBackupScreen
import eu.kanade.presentation.more.settings.widget.ListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * About's update rows: the check with the update's state, and the two settings that shape it. [automaticSummary] says
 * what checking automatically does in this build. The question asked before Nightly is the page's, not its row's: a row
 * scrolled out of a short window isn't composed, so turning the phone on the backup page would lose the question.
 */
@Composable
fun appUpdateAboutRows(
    controller: AppUpdateController,
    preferences: AppUpdatePreferences,
    automaticSummary: StringResource = MR.strings.app_update_check_automatically_summary,
): List<@Composable () -> Unit> {
    val navigator = LocalNavigator.currentOrThrow
    var askingForNightly by rememberSaveable { mutableStateOf(false) }
    val switchTo = { channel: AppUpdateChannel ->
        preferences.channel.set(channel)
        controller.checkNow()
    }
    // Makes way for the backup page and is there again after it. The channel changes only after the backup, which holds
    // it: restored on Stable, it would otherwise switch to Nightly.
    if (askingForNightly && navigator.lastItem !is CreateBackupScreen) {
        SwitchToNightlyDialog(
            onDismissRequest = { askingForNightly = false },
            onBackUp = { navigator.push(CreateBackupScreen()) },
            onSwitch = {
                askingForNightly = false
                switchTo(AppUpdateChannel.PRERELEASE)
            },
        )
    }
    return listOf(
        { AppUpdateCheckRow(controller, preferences) },
        { CheckAutomaticallyItem(preferences, automaticSummary) },
        {
            UpdateChannelItem(
                preferences,
                onPick = {
                    when (it) {
                        AppUpdateChannel.STABLE -> switchTo(it)
                        AppUpdateChannel.PRERELEASE -> askingForNightly = true
                    }
                },
            )
        },
    )
}

/** Check for updates with what the last check found, opening the update once one is known. */
@Composable
fun AppUpdateCheckRow(controller: AppUpdateController, preferences: AppUpdatePreferences) {
    val state by controller.state.collectAsState()
    val lastCheckedAt by preferences.lastCheckedAt.collectAsState()
    val checking = state.status == AppUpdateStatus.Checking

    CheckForUpdatesRow(
        subtitle = state.status.subtitle(state.update, lastCheckedAt),
        checking = checking,
        onClick = {
            when {
                checking -> Unit
                state.update != null && state.status != AppUpdateStatus.UpToDate -> controller.openSheet()
                else -> controller.checkNow()
            }
        },
    )
}

@Composable
private fun CheckAutomaticallyItem(preferences: AppUpdatePreferences, summary: StringResource) {
    val checksAutomatically by preferences.checksAutomatically.collectAsState()
    SwitchPreferenceWidget(
        title = stringResource(MR.strings.app_update_check_automatically),
        subtitle = stringResource(summary),
        checked = checksAutomatically,
        onCheckedChanged = preferences.checksAutomatically::set,
    )
}

@Composable
private fun UpdateChannelItem(preferences: AppUpdatePreferences, onPick: (AppUpdateChannel) -> Unit) {
    val channel by preferences.channel.collectAsState()
    val entries = mapOf(
        AppUpdateChannel.STABLE to stringResource(MR.strings.app_update_channel_stable),
        AppUpdateChannel.PRERELEASE to stringResource(MR.strings.app_update_channel_nightly),
    )
    ListPreferenceWidget(
        value = channel,
        title = stringResource(MR.strings.app_update_channel),
        subtitle = entries.getValue(channel),
        icon = null,
        isProfileSpecific = false,
        entries = entries,
        onValueChange = { if (it != channel) onPick(it) },
    )
}
