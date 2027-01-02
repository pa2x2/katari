package app.katari.platform.presentation

import androidx.compose.ui.graphics.vector.ImageVector
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource

/**
 * How the texts name the network that work kept off costly connections waits for: [WifiWording] where the platform
 * tells Wi-Fi from mobile data, and [UnmeteredWording] where it only knows which networks the system calls metered.
 */
class NetworkWording(
    /** Pictures the network the work waits for. */
    val unmeteredIcon: ImageVector,
    val downloadOnlyOnUnmeteredLabel: StringResource,
    val downloadOnlyOnUnmeteredSummary: StringResource?,
    /** Says why queued downloads wait on this connection. */
    val downloadsWaitForUnmeteredNote: StringResource,
    /** Lets the queued downloads go over this connection all the same. */
    val downloadOnMeteredAction: StringResource,
    val chapterWorkOnlyOnUnmeteredLabel: StringResource,
    val waitsForUnmeteredLabel: StringResource,
    val loadAheadOnlyOnUnmeteredLabel: StringResource,
    val syncFilesOnMeteredLabel: StringResource,
    val syncFilesOnMeteredSummary: StringResource?,
    val syncChangesOnMeteredLabel: StringResource,
    val syncChangesOnMeteredSummary: StringResource,
    val syncFirstDownloadWaitsLabel: StringResource,
    val syncChangesWaitLabel: StringResource,
    /** Follows a count of unsent changes. */
    val syncUnsentWaitingNote: StringResource,
    val syncFilesWaitingPlural: PluralsResource,
    /** Says how to send changes that wait for Wi-Fi, before disconnecting drops them. */
    val syncDisconnectWaitingNote: StringResource,
)
