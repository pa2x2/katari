package eu.kanade.presentation.more.settings.screen.data.destination

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.ui.di.LocalAppUiGraph
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.more.settings.screen.SettingsDataScreen
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.i18n.*

/** The storage location's automatic backup folder, which moves with the storage location the person picks. */
@Inject
@ContributesIntoSet(AppScope::class)
class StorageLocationPage : BackupDestinationPage {
    override val destinationId: String = BackupPreferences.STORAGE_LOCATION
    override val placeTitle = MR.strings.backup_place_folder
    override val note = null

    @Composable
    override fun rememberOpenPlace(): () -> Unit {
        val graph = LocalAppUiGraph.current
        val messages = rememberScreenMessages()
        val picker = SettingsDataScreen.storageLocationPicker(graph.storagePreferences.baseStorageDirectory)
        return {
            if (!picker.launch()) messages.show(MR.strings.file_picker_error)
        }
    }
}
