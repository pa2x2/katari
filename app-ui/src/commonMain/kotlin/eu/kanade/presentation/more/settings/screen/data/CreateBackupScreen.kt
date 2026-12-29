package eu.kanade.presentation.more.settings.screen.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import app.katari.core.platform.currentPlatformContext
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Description
import app.katari.icons.materialsymbols.rounded.UnfoldMore
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.files.DocumentAccess
import app.katari.presentation.kit.files.DocumentPickerRequest
import app.katari.presentation.kit.files.rememberDocumentPicker
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.ScreenAction
import app.katari.presentation.kit.sheet.PickerChoice
import app.katari.presentation.kit.sheet.PickerPopover
import app.katari.presentation.kit.sheet.popoverAnchor
import app.katari.presentation.kit.sheet.rememberPopoverAnchor
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.presentation.kit.theme.ContentTone
import app.katari.profiles.core.ProfileManager
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.screen.data.contents.BackupProfile
import eu.kanade.presentation.more.settings.screen.data.contents.backupContentsItems
import eu.kanade.presentation.more.settings.screen.data.contents.backupProfiles
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationState
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationsViewModel
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPreferenceAsState

class CreateBackupScreen : Screen() {

    @Composable
    override fun Content() {
        val context = currentPlatformContext()
        val graph = LocalAppUiGraph.current
        val messages = rememberScreenMessages()
        val navigator = LocalNavigator.currentOrThrow
        val backupCreateSchedule = remember(graph) { graph.backupCreateSchedule }
        val backupFileNames = remember(graph) { graph.backupFileNames }
        val profileUnlock = remember(graph) { graph.profileUnlock }
        val backupSystemWarning = remember(graph) { graph.backupSystemWarning }
        val savedDestination = remember(graph) { graph.backupPreferences.manualDestination }
        val model = viewModel { CreateBackupViewModel(graph.profileManager, backupCreateSchedule) }
        val state by model.state.collectAsState()
        val destinations by metroViewModel<BackupDestinationsViewModel>().states.collectAsState()
        val savedId by savedDestination.collectPreferenceAsState()
        val scope = rememberCoroutineScope()

        val chooseBackupDir = rememberDocumentPicker(
            DocumentPickerRequest.CreateDocument("application/*", keepAccess = DocumentAccess.ReadWrite),
        ) {
            if (it != null) {
                model.createBackup(BackupTarget.Document(it.uri))
                navigator.pop()
            }
        }

        val ready = destinations.filter { it.isSetUp }
        // A destination that can't take backups any more leaves the person to choose a file, where there is a picker
        val destination = ready.firstOrNull { it.destination.id == savedId }
            ?: ready.firstOrNull().takeUnless { chooseBackupDir.isAvailable }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.pref_create_backup),
                    navigateUp = navigator::pop,
                )
            },
            actions = listOf(
                ScreenAction(
                    label = stringResource(MR.strings.action_create),
                    onClick = {
                        scope.launch {
                            if (!profileUnlock.unlock(context, state.lockedSelectedProfileNames)) return@launch
                            when {
                                backupCreateSchedule.isManualBackupRunning() ->
                                    messages.show(MR.strings.backup_in_progress)
                                destination != null -> {
                                    model.createBackup(BackupTarget.Destination(destination.destination.id))
                                    navigator.pop()
                                }
                                !chooseBackupDir.launch(backupFileNames.newFileName()) ->
                                    messages.show(MR.strings.file_picker_error)
                            }
                        }
                    },
                    enabled = (destination != null || chooseBackupDir.isAvailable) && state.options.canCreate() &&
                        (state.profiles.isEmpty() || state.selectedProfileIds.isNotEmpty()),
                ),
            ),
        ) { contentPadding ->
            RowList(contentPadding = contentPadding) {
                if (backupSystemWarning.applies) {
                    item {
                        NoticeCard(stringResource(MR.strings.restore_miui_warning), NoticeTone.Warning)
                    }
                }
                item {
                    BackupSection(
                        rows = listOf {
                            SaveToRow(
                                destination = destination,
                                destinations = destinations,
                                offersFile = chooseBackupDir.isAvailable,
                                onPick = { savedDestination.set(it?.destination?.id.orEmpty()) },
                            )
                        },
                    )
                }
                backupContentsItems(
                    profiles = state.profiles,
                    selectedProfileIds = state.selectedProfileIds,
                    options = state.options,
                    onProfileChange = model::toggleProfile,
                    onOptionChange = model::setOptions,
                    lockedLabel = { stringResource(platformPresentation.backupLockedProfileLabel) },
                )
            }
        }
    }
}

/**
 * Where the backup goes: a destination, or a file the person chooses (D018). It opens a picker of every destination,
 * which grows with them, and sets up one that isn't yet; [destination] is null for a file, or for nowhere yet where the
 * device can't choose one ([offersFile]).
 */
@Composable
private fun SaveToRow(
    destination: BackupDestinationState?,
    destinations: List<BackupDestinationState>,
    offersFile: Boolean,
    onPick: (BackupDestinationState?) -> Unit,
) {
    val anchor = rememberPopoverAnchor()
    var open by rememberSaveable { mutableStateOf(false) }
    val pages = LocalAppUiGraph.current.backupDestinationPages
    val setUps = pages.associate { it.destinationId to it.rememberOpenPlace() }
    // The one the person is setting up from here, which the backup then goes to
    var settingUp by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(destinations, settingUp) {
        destinations.firstOrNull { it.destination.id == settingUp && it.isSetUp }?.let {
            onPick(it)
            settingUp = null
        }
    }
    SettingsRow(
        title = stringResource(MR.strings.backup_save_to),
        subtitle =
        destination?.let { placeText(it) }
            ?: stringResource(
                if (offersFile) MR.strings.backup_to_file else MR.strings.backup_destination_not_set_up,
            ),
        icon = destination?.destination?.icon ?: MaterialSymbols.Rounded.Description,
        trailing = {
            Icon(MaterialSymbols.Rounded.UnfoldMore, contentDescription = null, tone = ContentTone.Secondary)
        },
        modifier = Modifier.popoverAnchor(anchor),
        onClick = { open = true },
    )
    if (open) {
        val pick = { picked: BackupDestinationState? ->
            onPick(picked)
            open = false
        }
        PickerPopover(
            anchor = anchor,
            title = stringResource(MR.strings.backup_save_to),
            choices = destinations.map { state ->
                val place = state.place
                val needsSetup = place as? BackupDestinationPlace.NeedsSetup
                val setUp = setUps[state.destination.id]
                PickerChoice(
                    key = state.destination.id,
                    title = stringResource(state.destination.name),
                    icon = state.destination.icon,
                    onClick = { pick(state) },
                    subtitle = when (place) {
                        is BackupDestinationPlace.Ready -> place.description
                        is BackupDestinationPlace.NeedsSetup -> stringResource(place.reason)
                        null -> null
                    },
                    subtitleTone = if (needsSetup?.isProblem == true) ContentTone.Error else ContentTone.Inherit,
                    enabled = place != null,
                    firstStep = if (needsSetup != null && setUp != null) {
                        PickerChoice.FirstStep(stringResource(needsSetup.action)) {
                            open = false
                            settingUp = state.destination.id
                            setUp()
                        }
                    } else {
                        null
                    },
                )
            } + listOfNotNull(
                PickerChoice(
                    key = FILE_KEY,
                    title = stringResource(MR.strings.backup_to_file),
                    icon = MaterialSymbols.Rounded.Description,
                    onClick = { pick(null) },
                    subtitle = stringResource(MR.strings.backup_to_file_summary),
                ).takeIf { offersFile },
            ),
            onDismissRequest = { open = false },
        )
    }
}

@Composable
private fun placeText(state: BackupDestinationState): String {
    val description = (state.place as? BackupDestinationPlace.Ready)?.description
    return listOfNotNull(stringResource(state.destination.name), description).joinToString(" · ")
}

private const val FILE_KEY = "file"

private class CreateBackupViewModel(
    profileManager: ProfileManager,
    private val backupCreateSchedule: BackupCreateSchedule,
) : ViewModel() {

    val state: StateFlow<CreateBackupViewModel.State>
        field = MutableStateFlow<CreateBackupViewModel.State>(State())

    init {
        val profiles = backupProfiles(profileManager)
        state.update {
            State(profiles = profiles, selectedProfileIds = profiles.mapTo(mutableSetOf(), BackupProfile::id))
        }
    }

    fun toggleProfile(id: Long, selected: Boolean) {
        state.update {
            it.copy(selectedProfileIds = if (selected) it.selectedProfileIds + id else it.selectedProfileIds - id)
        }
    }

    fun setOptions(options: BackupOptions) {
        state.update { it.copy(options = options) }
    }

    fun createBackup(target: BackupTarget) {
        val current = state.value
        backupCreateSchedule.startNow(
            target,
            current.options.copy(profileIds = current.selectedProfileIds.takeIf { current.profiles.isNotEmpty() }),
        )
    }

    @Immutable
    data class State(
        val options: BackupOptions = BackupOptions(),
        val profiles: List<BackupProfile> = emptyList(),
        val selectedProfileIds: Set<Long> = emptySet(),
    ) {
        val lockedSelectedProfileNames: List<String>
            get() = profiles.filter { it.isLocked && it.id in selectedProfileIds }.map(BackupProfile::name)
    }
}
