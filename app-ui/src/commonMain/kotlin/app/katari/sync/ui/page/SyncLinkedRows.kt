package app.katari.sync.ui.page

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Logout
import app.katari.icons.materialsymbols.automirroredrounded.OpenInNew
import app.katari.icons.materialsymbols.rounded.CloudSync
import app.katari.icons.materialsymbols.rounded.Devices
import app.katari.icons.materialsymbols.rounded.Dns
import app.katari.icons.materialsymbols.rounded.Extension
import app.katari.icons.materialsymbols.rounded.Person
import app.katari.icons.materialsymbols.rounded.SyncDisabled
import app.katari.icons.materialsymbols.rounded.SyncProblem
import app.katari.missingextensions.model.MissingExtension
import app.katari.missingextensions.ui.noticeText
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.list.RowAction
import app.katari.presentation.kit.list.RowActions
import app.katari.presentation.kit.theme.ContentTone
import app.katari.sync.client.connection.SyncStop
import app.katari.sync.client.part.ChoiceSet
import app.katari.sync.client.part.ProfileSync
import app.katari.sync.client.part.ProfileSyncState
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.server.shownAddress
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.client.trigger.LiveUpdatesState
import app.katari.sync.ui.arrival.ArrivedRow
import app.katari.sync.ui.arrival.fromName
import app.katari.sync.ui.arrival.settingCount
import app.katari.sync.ui.arrival.unseen
import app.katari.sync.ui.choice.whatSyncsSummary
import app.katari.sync.ui.guide.ServerFix
import app.katari.sync.ui.guide.SyncGuide
import app.katari.sync.ui.guide.rememberOpenSyncGuide
import app.katari.sync.ui.guide.serverFixLabel
import app.katari.sync.ui.instant.InstantSyncSetup
import app.katari.sync.ui.link.rememberLinkCodeEntry
import app.katari.sync.ui.status.SyncHeadline
import app.katari.sync.ui.status.icon
import app.katari.sync.ui.status.stopsSync
import app.katari.sync.ui.status.syncHeadlineText
import app.katari.ui.di.LocalAppUiGraph
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import okhttp3.HttpUrl
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * The page of a linked device (D050): the status card, what waits for the person, how many records are held aside
 * (D067) or wait for a device's clock, the account's devices with Link a device, what the server is used for (D017),
 * the options, and Disconnect.
 */
@Composable
internal fun linkedPreferences(
    link: SyncStatus.Link.Linked,
    status: SyncStatus,
    headline: SyncHeadline?,
    devices: SyncViewModel.DevicesState,
    preferences: SyncPreferences,
    choices: ChoiceSet,
    profilesNotSynced: List<ProfileSync>,
    missingExtensions: List<MissingExtension>,
    arrived: List<ArrivedRow>,
    use: ServerUse,
    actions: SyncPageActions,
): List<Preference> = buildList {
    add(statusCard(link, status, headline, actions))
    // In the status card, under the status they explain
    addAll(attentionRows(headline, link.server, link.accountName, actions))
    arrived.unseen().takeIf { it.isNotEmpty() }?.let { add(unseenArrivedRow(it, actions)) }
    if (status.live == LiveUpdatesState.NOT_WORKING) add(liveUpdatesNotWorkingRow())
    if (status.files.refusedAsTooLarge > 0 || status.files.missingOnServer > 0) add(filesNotOnServerRow())
    if (status.files.waitingForRoom > 0) {
        add(storageFullRow(link.server))
    }
    profilesNotSynced.filter { it.state == ProfileSyncState.ASKING }.forEach { add(arrivingProfileRow(it, actions)) }
    if (missingExtensions.isNotEmpty()) add(missingExtensionsRow(missingExtensions, actions))
    if (status.heldAside > 0) {
        val count = status.heldAside.toInt()
        add(Preference.PreferenceItem.InfoPreference(pluralStringResource(MR.plurals.sync_held_aside, count, count)))
    }
    if (status.heldAhead > 0) {
        val count = status.heldAhead.toInt()
        add(Preference.PreferenceItem.InfoPreference(pluralStringResource(MR.plurals.sync_held_ahead, count, count)))
    }
    // The server no longer knows this device's sign-in, so it has no devices to list or link until it signs in again
    if (link.stopped != SyncStop.SIGN_IN_AGAIN && link.stopped != SyncStop.SERVER_RESET) {
        val reachable = status.activity !is SyncStatus.Activity.Unreachable &&
            status.activity != SyncStatus.Activity.Offline
        add(devicesGroup(devices, canLink = reachable && link.stopped == null, actions))
    }
    add(serverUseGroup(use, actions))
    val linkedOptions = listOfNotNull(
        arrived.settingCount().takeIf { it > 0 }?.let { arrivedRow(it, actions) },
        whatSyncsRow(choices, profilesNotSynced.map { it.name }, actions),
        serverAddressRow(link.server, actions),
        accountPageRow(link.server),
    )
    add(syncOptionsGroup(preferences, linkedOptions))
    add(disconnectRow(actions))
}

@Composable
internal fun disconnectRow(actions: SyncPageActions): Preference.PreferenceItem<*, *> {
    val title = stringResource(MR.strings.sync_disconnect)
    return Preference.PreferenceItem.CustomPreference(title = title) {
        TextPreferenceWidget(
            title = title,
            icon = MaterialSymbols.AutoMirroredRounded.Logout,
            onPreferenceClick = actions.disconnect,
        )
    }
}

@Composable
private fun statusCard(
    link: SyncStatus.Link.Linked,
    status: SyncStatus,
    headline: SyncHeadline?,
    actions: SyncPageActions,
): Preference.PreferenceItem<*, *> {
    // A headline that names the server leaves the account alone under it
    val accountName = link.accountName
    val account = when {
        accountName == null -> link.server.host
        headline?.namesServer() == true -> accountName
        else -> joinToLine(accountName, link.server.host)
    }
    return Preference.PreferenceItem.CustomPreference(title = "status") {
        TextPreferenceWidget(
            title = headline?.let { syncHeadlineText(it) }.orEmpty(),
            // The headline says when it last synced; a resync that reads like a first download says why it runs
            subtitle = if (headline is SyncHeadline.CatchingUp) {
                stringResource(MR.strings.sync_catching_up_text)
            } else {
                account
            },
            subtitleState = if (status.live == LiveUpdatesState.OPEN) {
                TonedSpan(stringResource(MR.strings.sync_live), ContentTone.Success)
            } else {
                null
            },
            showsProgress = true,
            icon = headline?.icon(),
            iconAlert = headline?.stopsSync() == true,
            widget = {
                // A stop the server may end asks it again in place of a sync, which can't run until it does
                val checksAgain = link.stopped?.checksAgain == true
                Button(
                    label = stringResource(
                        if (checksAgain) MR.strings.sync_action_check_again else MR.strings.sync_action_sync_now,
                    ),
                    onClick = actions.syncNow,
                    style = ButtonStyle.Tonal,
                    size = ButtonSize.Small,
                    enabled = if (checksAgain) status.canCheckAgain else status.canSyncNow,
                )
            },
        )
    }
}

/** Whether the status card's headline names the server, as "Can't reach 127.0.0.1" does. */
private fun SyncHeadline.namesServer(): Boolean = when (this) {
    is SyncHeadline.Unreachable, is SyncHeadline.UnreachableLong, is SyncHeadline.ServerTooOld,
    is SyncHeadline.ServerIsBehind,
    -> true
    is SyncHeadline.AccountDisabled -> server != null
    is SyncHeadline.Unsent -> unreachableServer != null
    else -> false
}

/**
 * Changes from other devices come only with runs because the live channel keeps failing while the server answers,
 * opening the guide's section on what a proxy in front of the server has to pass on.
 */
@Composable
private fun liveUpdatesNotWorkingRow(): Preference.PreferenceItem<*, *> {
    val title = stringResource(MR.strings.sync_live_not_working)
    val openGuide = rememberOpenSyncGuide()
    return Preference.PreferenceItem.CustomPreference(title = title) {
        TextPreferenceWidget(
            title = title,
            subtitle = stringResource(MR.strings.sync_live_not_working_text),
            icon = MaterialSymbols.Rounded.SyncDisabled,
            onPreferenceClick = { openGuide(PROXY_GUIDE) },
        )
    }
}

/**
 * Covers or fonts that didn't reach the server: [title] and [text] say whether this device was refused them as too large
 * or another device's are missing there, which a refusal like that also leaves. It opens the guide's section on the
 * proxy, which names its upload limit.
 */
@Composable
private fun filesNotOnServerRow(): Preference.PreferenceItem<*, *> {
    val title = stringResource(MR.strings.sync_files_missing_title)
    val openGuide = rememberOpenSyncGuide()
    return Preference.PreferenceItem.CustomPreference(title = title) {
        TextPreferenceWidget(
            title = title,
            subtitle = stringResource(MR.strings.sync_files_not_on_server_text),
            icon = MaterialSymbols.Rounded.SyncProblem,
            onPreferenceClick = { openGuide(PROXY_GUIDE) },
        )
    }
}

/** Files that don't fit in what the account can store, opening its page, where backups can be deleted. */
@Composable
private fun storageFullRow(server: HttpUrl): Preference.PreferenceItem<*, *> {
    val title = stringResource(MR.strings.sync_files_no_room)
    val openAccountPage = rememberOpenAccountPage(server)
    return Preference.PreferenceItem.CustomPreference(title = title) {
        TextPreferenceWidget(
            title = title,
            subtitle = stringResource(MR.strings.sync_files_no_room_text),
            icon = MaterialSymbols.Rounded.SyncProblem,
            onPreferenceClick = openAccountPage,
        )
    }
}

/** Library titles whose extensions this device lacks, opening the sheet that installs them. */
@Composable
private fun missingExtensionsRow(
    extensions: List<MissingExtension>,
    actions: SyncPageActions,
): Preference.PreferenceItem<*, *> {
    val title = stringResource(MR.strings.missing_extensions_entry)
    return Preference.PreferenceItem.CustomPreference(title = title) {
        TextPreferenceWidget(
            title = title,
            subtitle = noticeText(extensions),
            icon = MaterialSymbols.Rounded.Extension,
            onPreferenceClick = actions.openMissingExtensions,
        )
    }
}

/** Rows for what waits for the person signed in to [accountName] on [server], each opening where it is settled. */
@Composable
internal fun attentionRows(
    headline: SyncHeadline?,
    server: HttpUrl,
    accountName: String?,
    actions: SyncPageActions,
): List<Preference.PreferenceItem<*, *>> {
    val signInAgain = { actions.signIn(server.shownAddress, accountName) }
    return when (headline) {
        SyncHeadline.ChoicesWaiting ->
            listOf(attentionRow(stringResource(MR.strings.sync_action_continue_choosing), actions.openChoices))
        is SyncHeadline.Questions ->
            listOf(attentionRow(stringResource(MR.strings.sync_action_answer_questions), actions.openQuestions))
        SyncHeadline.SignInAgain -> listOf(
            attentionRow(stringResource(MR.strings.sync_action_sign_in_again), signInAgain),
        )
        // Worded for whoever reads it, not only the person who runs the server: either signs in once an account
        // exists again, or takes an invite where codes go
        SyncHeadline.ServerReset -> listOf(
            Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.sync_server_reset_text)),
            attentionRow(stringResource(MR.strings.sync_action_sign_in_again), signInAgain),
            rememberLinkCodeEntry().let { entry ->
                val title = stringResource(entry.label)
                Preference.PreferenceItem.CustomPreference(title = title) {
                    TextPreferenceWidget(title = title, icon = entry.icon, onPreferenceClick = {
                        actions.enterCode(server.shownAddress)
                    })
                }
            },
        )
        is SyncHeadline.Failed -> listOf(
            Preference.PreferenceItem.InfoPreference(
                stringResource(
                    if (LocalAppUiGraph.current.deviceDiagnostics.savesLogsToPickedDocument) {
                        MR.strings.sync_failed_help_save_logs
                    } else {
                        MR.strings.sync_failed_help_share_logs
                    },
                ),
            ),
        )
        // Reads it again as Sync now does, which may ask to unlock a keyring the person turned down; runs in the
        // background never ask again
        SyncHeadline.TokenUnreadable -> listOf(
            attentionRow(stringResource(LocalAppUiGraph.current.secretStore.texts.readAgain), actions.syncNow),
            Preference.PreferenceItem.InfoPreference(
                stringResource(LocalAppUiGraph.current.secretStore.texts.syncSignInUnreadableHelp),
            ),
        )
        is SyncHeadline.ServerTooOld -> serverUpdateRows(MR.strings.sync_server_needs_update)
        is SyncHeadline.ServerIsBehind -> serverUpdateRows(MR.strings.sync_server_behind_text)
        SyncHeadline.AppTooOld -> listOfNotNull(
            LocalAppUiGraph.current.appUpdateSettings.checkRow()?.let { checkRow ->
                Preference.PreferenceItem.CustomPreference(title = "check-for-updates") { checkRow() }
            },
        )
        is SyncHeadline.AccountDisabled -> listOf(
            Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.sync_account_disabled_text)),
        )
        else -> emptyList()
    }
}

@Composable
private fun serverUpdateRows(text: StringResource): List<Preference.PreferenceItem<*, *>> {
    val openGuide = rememberOpenSyncGuide()
    return listOf(
        Preference.PreferenceItem.InfoPreference(stringResource(text)),
        attentionRow(serverFixLabel(ServerFix.UPDATE)) { openGuide(ServerFix.UPDATE.page) },
    )
}

@Composable
private fun attentionRow(title: String, onClick: () -> Unit): Preference.PreferenceItem<*, *> =
    Preference.PreferenceItem.CustomPreference(title = title) {
        TextPreferenceWidget(
            title = title,
            icon = MaterialSymbols.Rounded.SyncProblem,
            onPreferenceClick = onClick,
        )
    }

/** A profile made on another device, asking whether it comes to this one. */
@Composable
private fun arrivingProfileRow(profile: ProfileSync, actions: SyncPageActions): Preference.PreferenceItem<*, *> {
    val title = stringResource(MR.strings.sync_profile_arriving, profile.name)
    return Preference.PreferenceItem.CustomPreference(title = title) {
        Column {
            TextPreferenceWidget(
                title = title,
                icon = MaterialSymbols.Rounded.Person,
            )
            RowActions(
                listOf(
                    RowAction(
                        label = stringResource(MR.strings.sync_profile_not_here),
                        onClick = { actions.answerArrivingProfile(profile, false) },
                    ),
                    RowAction(
                        label = stringResource(MR.strings.sync_profile_add_here),
                        onClick = { actions.answerArrivingProfile(profile, true) },
                    ),
                ),
            )
        }
    }
}

/** How many settings other devices changed here that the person hasn't seen, and from where, opening their list. */
@Composable
private fun unseenArrivedRow(unseen: List<ArrivedRow>, actions: SyncPageActions): Preference.PreferenceItem<*, *> {
    val count = unseen.settingCount()
    val title = pluralStringResource(MR.plurals.sync_arrived_unseen, count, count)
    val from = unseen.fromName()
    return Preference.PreferenceItem.CustomPreference(title = title) {
        TextPreferenceWidget(
            title = title,
            subtitle = stringResource(MR.strings.sync_arrived_from, from),
            icon = MaterialSymbols.Rounded.Devices,
            onPreferenceClick = actions.openArrived,
        )
    }
}

/** How many settings other devices changed here lately, opening their list with Keep mine. */
@Composable
private fun arrivedRow(arrived: Int, actions: SyncPageActions): Preference.PreferenceItem<out Any, out Any> {
    val title = stringResource(MR.strings.sync_arrived_title)
    return Preference.PreferenceItem.CustomPreference(title = title) {
        TextPreferenceWidget(
            title = title,
            subtitle = pluralStringResource(MR.plurals.sync_arrived_summary, arrived, arrived),
            icon = MaterialSymbols.Rounded.Devices,
            opensPage = true,
            onPreferenceClick = actions.openArrived,
        )
    }
}

/** What this device syncs, summed up, opening the page that chooses it. */
@Composable
private fun whatSyncsRow(
    choices: ChoiceSet,
    profilesNotSynced: List<String>,
    actions: SyncPageActions,
): Preference.PreferenceItem<out Any, out Any> {
    val title = stringResource(MR.strings.sync_choices_title)
    return Preference.PreferenceItem.CustomPreference(title = title) {
        TextPreferenceWidget(
            title = title,
            subtitle = whatSyncsSummary(choices, profilesNotSynced),
            icon = MaterialSymbols.Rounded.CloudSync,
            opensPage = true,
            onPreferenceClick = actions.openWhatSyncs,
        )
    }
}

/** The account's page on the server's web page, where its password, devices and synced data are managed. */
@Composable
internal fun accountPageRow(server: HttpUrl): Preference.PreferenceItem<out Any, out Any> {
    val title = stringResource(MR.strings.sync_account_page)
    val openAccountPage = rememberOpenAccountPage(server)
    return Preference.PreferenceItem.CustomPreference(title = title) {
        TextPreferenceWidget(
            title = title,
            subtitle = stringResource(MR.strings.sync_account_page_summary),
            icon = MaterialSymbols.AutoMirroredRounded.OpenInNew,
            onPreferenceClick = openAccountPage,
        )
    }
}

/** Where this device's server is, opening the dialog that follows it to a new address. */
@Composable
internal fun serverAddressRow(
    server: HttpUrl,
    actions: SyncPageActions,
): Preference.PreferenceItem<out Any, out Any> {
    val title = stringResource(MR.strings.sync_server_address)
    return Preference.PreferenceItem.CustomPreference(title = title) {
        TextPreferenceWidget(
            title = title,
            subtitle = server.shownAddress,
            icon = MaterialSymbols.Rounded.Dns,
            onPreferenceClick = actions.changeServer,
        )
    }
}

/**
 * The device's own sync options, which every device sets for itself (D022, D050), led by [leading] rows once linked:
 * what syncs and the server's address. Where the platform can't tell Wi-Fi, the mobile data switches hold files and
 * changes back on networks the system marks metered, and say so.
 *
 * In the background the device syncs in one mode: every so often, or, where the platform offers it, instantly
 * ([InstantSyncSetup]), which picking it sets up first. Instant sync keeps the interval for the periodic sync that
 * goes on under it.
 */
@Composable
internal fun syncOptionsGroup(
    preferences: SyncPreferences,
    leading: List<Preference.PreferenceItem<out Any, out Any>> = emptyList(),
): Preference.PreferenceGroup {
    val inBackground by preferences.syncInBackground.collectAsState()
    val instant by preferences.instant.collectAsState()
    val interval by preferences.backgroundInterval.collectAsState()
    val instantSetup = LocalAppUiGraph.current.instantSyncSetup
    // There the periodic sync only adds to the live updates, which never stop while the app runs
    val runsOnWhenLeft = LocalAppUiGraph.current.syncBackgroundAccess == null
    var settingUpInstant by rememberSaveable { mutableStateOf(false) }
    // A dialog over the page, whichever row of it is on screen
    if (settingUpInstant) {
        instantSetup?.Setup(onTurnOn = { preferences.instant.set(true) }, onClose = { settingUpInstant = false })
    }
    val modes = buildMap {
        if (instantSetup != null) put(INSTANT_MODE, stringResource(MR.strings.sync_mode_instant))
        SyncPreferences.BACKGROUND_INTERVALS.forEach { put(it.toString(), stringResource(intervalName(it))) }
    }
    return Preference.PreferenceGroup(
        title = stringResource(MR.strings.sync_options),
        preferenceItems = leading + listOf(
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.paused,
                title = stringResource(MR.strings.sync_pause),
                subtitle = stringResource(MR.strings.sync_pause_summary),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.useMobileData,
                title = stringResource(platformPresentation.network.syncFilesOnMeteredLabel),
                subtitle = platformPresentation.network.syncFilesOnMeteredSummary?.let { stringResource(it) },
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.changesOnMobileData,
                title = stringResource(platformPresentation.network.syncChangesOnMeteredLabel),
                subtitle = stringResource(platformPresentation.network.syncChangesOnMeteredSummary),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.syncInBackground,
                title = stringResource(
                    if (runsOnWhenLeft) MR.strings.sync_on_schedule else MR.strings.sync_in_background,
                ),
                subtitle = stringResource(
                    if (runsOnWhenLeft) MR.strings.sync_on_schedule_summary else MR.strings.sync_in_background_summary,
                ),
            ),
            Preference.PreferenceItem.BasicListPreference(
                value = if (instant && instantSetup != null) INSTANT_MODE else interval.toString(),
                entries = modes,
                title = stringResource(MR.strings.sync_mode),
                visible = inBackground,
                onValueChanged = { mode ->
                    if (mode == INSTANT_MODE) {
                        settingUpInstant = true
                    } else {
                        preferences.instant.set(false)
                        preferences.backgroundInterval.set(mode.toInt())
                    }
                },
            ),
        ),
    )
}

private const val INSTANT_MODE = "instant"

private fun intervalName(minutes: Int): StringResource = when (minutes) {
    15 -> MR.strings.update_15min
    30 -> MR.strings.update_30min
    60 -> MR.strings.update_1hour
    180 -> MR.strings.update_3hour
    360 -> MR.strings.update_6hour
    720 -> MR.strings.update_12hour
    1440 -> MR.strings.update_24hour
    else -> error("No name for syncing every $minutes minutes")
}

/**
 * The server guide's section on running it behind a proxy, which says what a proxy must pass on for live updates and
 * how large an upload it must let through.
 */
private const val PROXY_GUIDE = "${SyncGuide.SERVER}#https"
