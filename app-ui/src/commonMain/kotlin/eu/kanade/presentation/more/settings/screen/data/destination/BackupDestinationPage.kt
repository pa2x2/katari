package eu.kanade.presentation.more.settings.screen.data.destination

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What the backup settings show of one [eu.kanade.tachiyomi.data.backup.destination.BackupDestination] besides what
 * the destination says itself: where the person sets up or changes its place. Each destination contributes one into
 * a set, so the settings never branch on which destination a row is.
 */
interface BackupDestinationPage {
    val destinationId: String

    /** What the destination's page says about how it keeps backups; null when nothing needs saying. */
    val note: StringResource?

    /** What Restore says under the destination's backups; null when nothing needs saying. */
    val backupsNote: StringResource?

    /**
     * What Restore says of the destination while it was never set up on this device, where that helps the person find
     * their backups; null leaves it to why it isn't set up.
     */
    val setUpToRestoreHint: StringResource? get() = null

    /** The rows of the destination's page, under its last backup, that say where it keeps backups and change that. */
    @Composable
    fun placeItems(place: BackupDestinationPlace?): List<Preference.PreferenceItem<*, *>>

    /** Opens where the person sets up the destination's place, or sets it up again. */
    @Composable
    fun rememberOpenPlace(): () -> Unit
}

/**
 * A row titled [title] saying where [place] is, or why it isn't set up, which opens [onClick]: a page of its own where
 * [opensPage], such as the Sync page, or otherwise something such as a folder picker. Where the place has a link, a
 * button labelled [openLabel] opens it outside Katari. [onClick] is null where the place can't be changed.
 */
@Composable
fun placeItem(
    title: StringResource,
    place: BackupDestinationPlace?,
    openLabel: StringResource,
    opensPage: Boolean,
    onClick: (() -> Unit)?,
): Preference.PreferenceItem<*, *> {
    val titleText = stringResource(title)
    val subtitle = when (place) {
        is BackupDestinationPlace.Ready -> place.description
        is BackupDestinationPlace.NeedsSetup -> stringResource(place.reason)
        null -> null
    }
    val link = (place as? BackupDestinationPlace.Ready)?.link
    return Preference.PreferenceItem.CustomPreference(title = titleText) {
        TextPreferenceWidget(
            title = titleText,
            subtitle = subtitle,
            widget = link?.let { { OpenPlaceButton(openLabel, it) } },
            opensPage = opensPage,
            onPreferenceClick = onClick,
        )
    }
}

/** Opens [link], a destination's place outside Katari, such as its folder in the system's file manager. */
@Composable
fun OpenPlaceButton(label: StringResource, link: String) {
    val uriHandler = LocalUriHandler.current
    Button(
        label = stringResource(label),
        onClick = { uriHandler.openUri(link) },
        style = ButtonStyle.Tonal,
        size = ButtonSize.Small,
    )
}
