package app.katari.sync.ui.firstsync

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.ui.status.SyncHeadline
import app.katari.sync.ui.status.rememberSyncHeadline
import app.katari.sync.ui.status.rememberSyncStatus
import app.katari.sync.ui.status.syncHeadlineText
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A library with nothing in it yet because this device hasn't taken the account's: how far that got, and what to do
 * where it waits for the person.
 */
@Composable
fun LibraryComingScreen(preferences: SyncPreferences, onOpenSync: () -> Unit, modifier: Modifier = Modifier) {
    // Changes made here would lead the headline of a stopped sync, but the library is missing whether or not they go out
    val headline = rememberSyncHeadline(rememberSyncStatus()?.copy(unsent = 0)) ?: return
    EmptyScreen(message = syncHeadlineText(headline), modifier = modifier) {
        when (headline) {
            is SyncHeadline.Downloading, is SyncHeadline.CatchingUp, is SyncHeadline.Step, SyncHeadline.Syncing -> Unit
            SyncHeadline.FirstDownloadWaitsForWifi -> {
                Text(
                    text = stringResource(MR.strings.sync_first_download_metered_hint),
                    modifier = Modifier.padding(top = KatariTheme.spacing.s),
                    role = TextRole.Supporting,
                    textAlign = TextAlign.Center,
                )
                Button(
                    label = stringResource(platformPresentation.network.downloadOnMeteredAction),
                    onClick = { preferences.useMobileData.set(true) },
                    modifier = Modifier.padding(top = KatariTheme.spacing.xl),
                )
            }
            else -> Button(
                label = stringResource(MR.strings.action_open_named, stringResource(MR.strings.sync_title)),
                onClick = onOpenSync,
                modifier = Modifier.padding(top = KatariTheme.spacing.xl),
                style = ButtonStyle.Tonal,
            )
        }
    }
}
