package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.sync.ui.choice.SettingsSyncViewAction
import app.katari.sync.ui.choice.SettingsSyncViewQuestion
import app.katari.sync.ui.choice.hasSettingsSyncView
import app.katari.sync.ui.choice.settingsSyncPreferences
import app.katari.sync.ui.choice.syncMarkHint
import app.katari.ui.di.AppUiGraph
import app.katari.ui.di.LocalAppUiGraph
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.LocalPageHighlights
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.PreferenceScaffold
import eu.kanade.presentation.more.settings.belongsToProfile
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.setting.settingsPageBack

abstract class SearchableSettings : Screen() {

    @Composable
    @ReadOnlyComposable
    abstract fun getTitleRes(): StringResource

    @Composable
    abstract fun getPreferences(): List<Preference>

    /** The rows settings search finds this screen by: all of them, unless some only repeat rows of other screens. */
    @Composable
    open fun getSearchedPreferences(): List<Preference> = getPreferences()

    /**
     * False where the platform offers nothing this screen sets, such as speech settings without speech; the settings
     * list and the settings search then leave the screen out.
     */
    open fun isOffered(graph: AppUiGraph): Boolean = true

    @Composable
    open fun RowScope.AppBarAction() {
    }

    @Composable
    override fun Content() {
        val handleBack = settingsPageBack()
        val items = getPreferences()
        val profileStore = LocalAppUiGraph.current.profileStore
        var syncViewOpen by rememberSaveable { mutableStateOf(false) }
        val hasSyncView = hasSettingsSyncView(items)
        // Unlinking this device takes the sync view away while it is open; back must then leave the screen
        val showsSync = syncViewOpen && hasSyncView
        val closeSyncView = { syncViewOpen = false }
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = showsSync,
            onBackCompleted = closeSyncView,
        )
        val highlight = LocalPageHighlights.current?.waiting
        LaunchedEffect(highlight) {
            // The sync view leaves out what doesn't sync, so the row asked for may not be on it
            if (highlight != null) syncViewOpen = false
        }
        val markHint = syncMarkHint(items)
        PreferenceScaffold(
            titleRes = getTitleRes(),
            isProfileSpecific = items.isNotEmpty() && items.all { it.belongsToProfile(profileStore) },
            onBackPressed = if (showsSync) closeSyncView else handleBack,
            actions = {
                if (hasSyncView) SettingsSyncViewAction(showing = showsSync, onShowingChange = { syncViewOpen = it })
                AppBarAction()
            },
            itemsProvider = {
                listOfNotNull(markHint) + if (showsSync) settingsSyncPreferences(items) else items
            },
        )
        if (showsSync) SettingsSyncViewQuestion()
    }
}
