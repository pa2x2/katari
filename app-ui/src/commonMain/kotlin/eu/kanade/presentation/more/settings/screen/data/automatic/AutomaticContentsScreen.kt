package eu.kanade.presentation.more.settings.screen.data.automatic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.screen.data.contents.backupContentsItems
import eu.kanade.presentation.more.settings.screen.data.contents.backupProfiles
import eu.kanade.presentation.more.settings.screen.data.contents.holdsAnything
import eu.kanade.presentation.util.Screen
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * What automatic backups hold, as Create backup's checklist. Profiles are kept as the ones left out, so a profile
 * added later is backed up until it is unchecked here (D010).
 */
class AutomaticContentsScreen : Screen() {

    @Composable
    override fun Content() {
        val graph = LocalAppUiGraph.current
        val navigator = LocalNavigator.currentOrThrow
        val preference = remember(graph) { graph.backupPreferences.automaticContents }
        val contents by preference.collectAsState()
        val profiles = remember(graph) { backupProfiles(graph.profileManager) }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.backup_whats_included),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
        ) { contentPadding ->
            RowList(contentPadding = contentPadding) {
                if (!contents.holdsAnything(profiles)) {
                    item { NoticeCard(stringResource(MR.strings.backup_contents_empty), NoticeTone.Warning) }
                }
                backupContentsItems(
                    profiles = profiles,
                    selectedProfileIds = profiles.map { it.id }.toSet() - contents.excludedProfileIds,
                    options = contents.options,
                    onProfileChange = { id, selected ->
                        val excluded = contents.excludedProfileIds
                        preference.set(
                            contents.copy(excludedProfileIds = if (selected) excluded - id else excluded + id),
                        )
                    },
                    onOptionChange = { preference.set(contents.copy(options = it)) },
                )
            }
        }
    }
}
