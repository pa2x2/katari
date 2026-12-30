package app.katari.sync.ui.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.missingextensions.ui.MissingExtensionsNoticeViewModel
import app.katari.missingextensions.ui.MissingExtensionsSheet
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.sync.client.backup.SyncServerDestination
import app.katari.sync.client.part.ProfileSync
import app.katari.sync.client.server.shownAddress
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.ui.address.ServerAddressDialog
import app.katari.sync.ui.arrival.ArrivedSettingsScreen
import app.katari.sync.ui.arrival.ArrivedSettingsViewModel
import app.katari.sync.ui.arrival.arrivedRows
import app.katari.sync.ui.choice.WhatSyncsScreen
import app.katari.sync.ui.choice.settingRows
import app.katari.sync.ui.firstsync.FirstSyncScreen
import app.katari.sync.ui.guide.SyncGuide
import app.katari.sync.ui.link.LinkDeviceDialog
import app.katari.sync.ui.link.rememberLinkCodeEntry
import app.katari.sync.ui.localsource.LocalSourceSyncScreen
import app.katari.sync.ui.localsource.LocalSourceSyncViewModel
import app.katari.sync.ui.question.SyncQuestionsScreen
import app.katari.sync.ui.serveruse.ServerUseChange
import app.katari.sync.ui.serveruse.ServerUseViewModel
import app.katari.sync.ui.signin.SyncJoinOrigin
import app.katari.sync.ui.signin.SyncSignInScreen
import app.katari.sync.ui.status.rememberSyncHeadline
import app.katari.sync.ui.status.rememberSyncStatus
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.GuideButton
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.PreferenceScaffold
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationScreen
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationsViewModel
import eu.kanade.tachiyomi.ui.setting.settingsPageBack
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The Sync page in Settings (D027, D028, D050), also opened from the Sync row in More and sync's status icon. Before
 * setup it explains what syncs and offers the ways in; once linked it shows the status, the account's devices, the
 * options and leaving; after the device was removed or its account disabled, it says so and offers to sign in again.
 */
class SyncScreen : SearchableSettings(), SyncJoinOrigin {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.sync_title

    /** What settings search finds here; the page itself shows more, which [Content] builds. */
    @Composable
    override fun getPreferences(): List<Preference> {
        val graph = LocalAppUiGraph.current
        // The page has its options only once this device is linked
        if (rememberSyncStatus()?.link !is SyncStatus.Link.Linked) return emptyList()
        return listOf(syncOptionsGroup(graph.syncPreferences))
    }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val backPress = settingsPageBack()
        val model = metroViewModel<SyncViewModel>()
        val status by model.status.collectAsState()
        val devices by model.devices.collectAsState()
        val canKeepSignIn by model.canKeepSignIn.collectAsState()
        val choices by model.choices.collectAsState()
        val profilesNotSynced by model.profilesNotSynced.collectAsState()
        val headline = rememberSyncHeadline()
        val messages = rememberScreenMessages()

        var dialog by rememberSaveable { mutableStateOf<SyncPageDialog?>(null) }
        val removeFailedMessage = stringResource(MR.strings.sync_remove_device_failed)
        val removeFailed by model.removeFailed.collectAsState()
        LaunchedEffect(removeFailed) { if (removeFailed > 0) messages.show(removeFailedMessage, long = true) }

        val useModel = metroViewModel<ServerUseViewModel>()
        val destinations = metroViewModel<BackupDestinationsViewModel>()
        val changingUse by useModel.changing.collectAsState()
        val changedUse by useModel.changed.collectAsState()
        val destinationStates by destinations.states.collectAsState()
        val serverBackups = destinationStates.firstOrNull { it.destination.id == SyncServerDestination.ID }
        val syncs = status?.link is SyncStatus.Link.Linked
        val localSourceModel = metroViewModel<LocalSourceSyncViewModel>()
        val localSource by localSourceModel.use.collectAsState()
        val use = ServerUse(
            syncs = syncs,
            backups = serverBackups,
            changing = changingUse,
            localSource = localSource.takeIf { syncs },
        )
        val useFailed = stringResource(MR.strings.sync_use_change_failed)
        LaunchedEffect(changedUse) {
            when (val changed = changedUse) {
                null -> return@LaunchedEffect
                is ServerUseChange.Syncing -> if (changed.choicesWaiting) navigator.push(FirstSyncScreen())
                ServerUseChange.BackupsOnly ->
                    if (serverBackups?.isAutomatic == false) dialog = SyncPageDialog.NothingUsesServer
                ServerUseChange.Failed -> messages.show(useFailed, long = true)
            }
            useModel.acted()
        }

        val linkCodeEntry = rememberLinkCodeEntry()
        val actions = SyncPageActions(
            signIn = { server, account -> navigator.push(SyncSignInScreen(server, account)) },
            enterCode = { address -> navigator.push(linkCodeEntry.screen(address)) },
            syncNow = model::syncNow,
            openChoices = { navigator.push(FirstSyncScreen()) },
            openQuestions = { navigator.push(SyncQuestionsScreen()) },
            linkDevice = { dialog = SyncPageDialog.LinkDevice },
            renameDevice = { dialog = SyncPageDialog.RenameDevice },
            removeDevice = { dialog = SyncPageDialog.RemoveDevice(it.id.value, it.device.description.name) },
            sendTestMessage = if (model.sendsTestMessages) model::sendTestMessage else null,
            disconnect = { dialog = SyncPageDialog.Disconnect },
            changeServer = { dialog = SyncPageDialog.ServerAddress },
            dismissEnded = model::dismissEnded,
            openMissingExtensions = { dialog = SyncPageDialog.MissingExtensions },
            openWhatSyncs = { navigator.push(WhatSyncsScreen()) },
            openArrived = { navigator.push(ArrivedSettingsScreen()) },
            answerArrivingProfile = model::answerArrivingProfile,
            setSyncing = { syncs -> if (syncs) useModel.setSyncing(true) else dialog = SyncPageDialog.StopSyncing },
            setBackups = { on ->
                destinations.setAutomatic(SyncServerDestination.ID, on)
                if (!on && !use.syncs) dialog = SyncPageDialog.NothingUsesServer
            },
            openBackups = { navigator.push(BackupDestinationScreen(SyncServerDestination.ID)) },
            setLocalSource = { on ->
                // What goes to the server is chosen on its page before anything is sent
                if (on) navigator.push(LocalSourceSyncScreen()) else localSourceModel.setSyncing(false)
            },
            openLocalSource = { navigator.push(LocalSourceSyncScreen()) },
        )
        val missingExtensions by metroViewModel<MissingExtensionsNoticeViewModel>().installable.collectAsState()
        val arrived by metroViewModel<ArrivedSettingsViewModel>().changes.collectAsState()

        PreferenceScaffold(
            titleRes = getTitleRes(),
            actions = { GuideButton(page = SyncGuide.SYNC) },
            onBackPressed = backPress,
            itemsProvider = {
                // Nothing until the status and the kept device list are read, so the page doesn't move as they come
                val listed = devices
                when (val link = status?.link) {
                    null -> emptyList()
                    is SyncStatus.Link.NotSetUp ->
                        setUpPreferences(canKeepSignIn != false, link.lastServer?.shownAddress, actions)
                    is SyncStatus.Link.Ended -> endedPreferences(link, actions)
                    is SyncStatus.Link.NotSyncing ->
                        notSyncingPreferences(link, headline, checkNotNull(status).canCheckAgain, use, actions)
                    is SyncStatus.Link.Linked -> if (listed == null) {
                        emptyList()
                    } else {
                        linkedPreferences(
                            link = link,
                            status = checkNotNull(status),
                            headline = headline,
                            devices = listed,
                            preferences = model.preferences,
                            choices = choices,
                            profilesNotSynced = profilesNotSynced,
                            missingExtensions = missingExtensions,
                            // As Changed on other devices lists them, without the ones that read as before
                            arrived = arrivedRows(
                                arrived.orEmpty(),
                                settingRows(),
                                LocalAppUiGraph.current.changeLookups,
                            ),
                            use = use,
                            actions = actions,
                        )
                    }
                }
            },
        )

        when (val shown = dialog) {
            null -> Unit
            SyncPageDialog.LinkDevice -> LinkDeviceDialog(onDismissRequest = { dialog = null })
            SyncPageDialog.RenameDevice -> RenameDeviceDialog(
                name = model.naming.name(),
                platformName = model.naming.platformName(),
                onRename = {
                    model.renameThisDevice(it)
                    dialog = null
                },
                onDismissRequest = { dialog = null },
            )
            is SyncPageDialog.RemoveDevice -> {
                val device = (devices as? SyncViewModel.DevicesState.Listed)?.devices
                    ?.firstOrNull { it.id.value == shown.id }
                RemoveDeviceDialog(
                    name = shown.name,
                    device = device,
                    onRemove = {
                        device?.let(model::removeDevice)
                        dialog = null
                    },
                    onDismissRequest = { dialog = null },
                )
            }
            SyncPageDialog.MissingExtensions -> MissingExtensionsSheet(
                onDismissRequest = { dialog = null },
                onOpenStores = {
                    dialog = null
                    navigator.push(ExtensionStoresScreen())
                },
            )
            SyncPageDialog.ServerAddress -> (status?.link as? SyncStatus.Link.Linked)?.let { link ->
                ServerAddressDialog(current = link.server, onDismissRequest = { dialog = null })
            }
            SyncPageDialog.StopSyncing -> StopSyncingDialog(
                onStop = {
                    useModel.setSyncing(false)
                    dialog = null
                },
                onDismissRequest = { dialog = null },
            )
            SyncPageDialog.NothingUsesServer -> NothingUsesServerDialog(
                server = (status?.link as? SyncStatus.Link.NotSyncing)?.server?.host.orEmpty(),
                onDisconnect = {
                    model.disconnect()
                    dialog = null
                },
                onDismissRequest = { dialog = null },
            )
            SyncPageDialog.Disconnect -> DisconnectDialog(
                status = status,
                onSyncNow = model::syncNow,
                onDisconnect = {
                    model.disconnect()
                    dialog = null
                },
                onDismissRequest = { dialog = null },
            )
        }
    }
}

/** What the page's rows do. */
internal class SyncPageActions(
    /** Opens sign-in, with the server address and account name to sign in to again, if any. */
    val signIn: (server: String?, account: String?) -> Unit,
    /** Opens taking a code, with the server [address] it is likely for filled in. */
    val enterCode: (address: String?) -> Unit,
    val syncNow: () -> Unit,
    val openChoices: () -> Unit,
    val openQuestions: () -> Unit,
    val linkDevice: () -> Unit,
    val renameDevice: () -> Unit,
    val removeDevice: (app.katari.sync.client.account.AccountDevice) -> Unit,
    /** Null where the build sends no test messages. */
    val sendTestMessage: ((app.katari.sync.client.account.AccountDevice) -> Unit)?,
    val disconnect: () -> Unit,
    val changeServer: () -> Unit,
    val dismissEnded: () -> Unit,
    val openMissingExtensions: () -> Unit,
    val openWhatSyncs: () -> Unit,
    /** Opens the settings other devices changed here. */
    val openArrived: () -> Unit,
    /** Says whether a profile made on another device comes to this one. */
    val answerArrivingProfile: (ProfileSync, comesHere: Boolean) -> Unit,
    /** Turns syncing on, or asks before turning it off (D017). */
    val setSyncing: (Boolean) -> Unit,
    /** Picks the server for automatic backups, or leaves it out. */
    val setBackups: (Boolean) -> Unit,
    /** Opens the server's page as a backup destination. */
    val openBackups: () -> Unit,
    /** Stops syncing the local source, or opens its page, where it is turned on. */
    val setLocalSource: (Boolean) -> Unit,
    val openLocalSource: () -> Unit,
)
