package eu.kanade.presentation.more.settings.screen.data.destination

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.Preference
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

    /** The rows of the destination's page, under its last backup, that say where it keeps backups and change that. */
    @Composable
    fun placeItems(place: BackupDestinationPlace?): List<Preference.PreferenceItem<*, *>>

    /** Opens where the person sets up the destination's place, or sets it up again. */
    @Composable
    fun rememberOpenPlace(): () -> Unit
}

/** A row titled [title] saying where [place] is, or why it isn't set up, which opens [onClick]. */
@Composable
fun placeItem(title: StringResource, place: BackupDestinationPlace?, onClick: () -> Unit) =
    Preference.PreferenceItem.TextPreference(
        title = stringResource(title),
        subtitle = when (place) {
            is BackupDestinationPlace.Ready -> place.description
            is BackupDestinationPlace.NeedsSetup -> stringResource(place.reason)
            null -> null
        },
        onClick = onClick,
    )
