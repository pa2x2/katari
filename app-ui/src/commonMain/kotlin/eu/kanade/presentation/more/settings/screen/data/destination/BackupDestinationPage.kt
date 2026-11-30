package eu.kanade.presentation.more.settings.screen.data.destination

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.StringResource

/**
 * What the backup settings show of one [eu.kanade.tachiyomi.data.backup.destination.BackupDestination] besides what
 * the destination says itself: where the person sets up or changes its place. Each destination contributes one into
 * a set, so the settings never branch on which destination a row is.
 */
interface BackupDestinationPage {
    val destinationId: String

    /** What the destination's page calls its place, such as Folder or Server. */
    val placeTitle: StringResource

    /** What the destination's page says about how it keeps backups; null when nothing needs saying. */
    val note: StringResource?

    /** Opens where the person sets up or changes the destination's place. */
    @Composable
    fun rememberOpenPlace(): () -> Unit
}
