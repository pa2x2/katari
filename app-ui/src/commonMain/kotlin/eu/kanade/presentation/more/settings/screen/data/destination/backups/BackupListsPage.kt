package eu.kanade.presentation.more.settings.screen.data.destination.backups

import androidx.compose.runtime.Composable
import cafe.adriel.voyager.core.screen.Screen
import eu.kanade.tachiyomi.ui.base.viewmodel.rememberPageViewModel

/**
 * A page that tells how many backups destinations hold and opens their lists, such as Restore backup or a destination's
 * own page. The list it opens shares the page's [StoredBackupsViewModel], so a backup deleted there is gone from the
 * page too.
 */
interface BackupListsPage : Screen

@Composable
fun Screen.rememberStoredBackupsViewModel(): StoredBackupsViewModel =
    rememberPageViewModel<BackupListsPage, StoredBackupsViewModel>()
