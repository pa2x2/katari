package eu.kanade.tachiyomi.ui.main.link

import app.katari.sync.ui.link.EnterCodeScreen
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.tachiyomi.ui.entry.EntryScreen

/**
 * Opens [link]'s screen from the home's root. Nothing is restored, added or joined from here: the restore screen, the
 * extension store's confirmation and joining with a code ask first.
 */
fun Navigator.openAppLink(link: AppLink) {
    popUntilRoot()
    push(
        when (link) {
            is AppLink.RestoreBackup -> RestoreBackupScreen(link.backup)
            is AppLink.Entry -> EntryScreen(link.entryId, fromSource = true)
            is AppLink.AddExtensionStore -> ExtensionStoresScreen(link.indexUrl)
            is AppLink.SyncCode -> EnterCodeScreen(givenAddress = link.server, givenCode = link.code)
        },
    )
}
