package app.katari.platform.presentation

import androidx.compose.ui.graphics.vector.ImageVector
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource

/**
 * The wording and imagery that differ between the platforms the app runs on. Shared code reads them here instead of
 * naming a phrase or picture that fits one platform only: such strings exist only in that platform's string files and
 * such icons only in this module, so neither can be named from shared code.
 */
data class PlatformPresentation(
    val thisDeviceIcon: ImageVector,
    /** Marks this device as removed from its account. */
    val thisDeviceRemovedIcon: ImageVector,
    /** Pictures what the app is pointed at and pressed with: a finger or a mouse. */
    val pointerIcon: ImageVector,
    val emptyCategoriesLabel: StringResource,
    val downloadOptionsFailedLabel: StringResource,
    /** Takes the app's name. */
    val downloadQueueSizeWarning: StringResource,
    /** Stands in for a picture that didn't load, and says how to try again. */
    val imageUnavailableLabel: StringResource,
    val backupLockedProfileLabel: StringResource,
    /** Takes the pending and the failed counts. */
    val retryMergeMaintenanceSummary: StringResource,
    val openingCoversSummary: StringResource,
    val doubleTapZoomLabel: StringResource,
    val doubleTapAnimationSpeedLabel: StringResource,
    val translateEveryTextSummary: StringResource,
    /** Takes the seek step, and names what seeks by it. */
    val seekStepSummary: StringResource,
    val recapStartLabel: StringResource,
    /** Takes the month's active days. */
    val recapNotificationText: StringResource,
    /** Takes the year's total time. */
    val yearRecapNotificationText: StringResource,
    /** Says that answering a notification shows what went wrong: tapping it, or clicking it. */
    val showErrorsLabel: StringResource,
    /** Warns of a large library update, and says that answering it opens the choice of what updates check. */
    val largeLibraryUpdateWarning: StringResource,
    /** Warns of a large library update, and says that answering it explains more. */
    val largeLibraryUpdateHelpWarning: StringResource,
    val cloudflareHelpLabel: StringResource,
    /**
     * Names the network that work kept off costly connections waits for: Wi-Fi where the platform can tell it, and
     * otherwise a network the system doesn't call metered.
     */
    val downloadOnlyOnUnmeteredLabel: StringResource,
    val downloadOnlyOnUnmeteredSummary: StringResource?,
    /** Says why queued downloads wait on this connection. */
    val downloadsWaitForUnmeteredNote: StringResource,
    /** Lets the queued downloads go over this connection all the same. */
    val downloadOnMeteredAction: StringResource,
    val chapterWorkOnlyOnUnmeteredLabel: StringResource,
    val waitsForUnmeteredLabel: StringResource,
    val loadAheadOnlyOnUnmeteredLabel: StringResource,
    val loadAheadOnlyOnUnmeteredSummary: StringResource,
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
    /**
     * Names the background sync switch: on Android the periodic sync runs while the app is closed; a desktop app syncs
     * only while it runs, and there the switch adds the periodic sync to its live updates.
     */
    val syncInBackgroundLabel: StringResource,
    val syncInBackgroundSummary: StringResource,
    /** Names the action that hands over the crash logs: sharing them, or saving them to a file. */
    val dumpCrashLogsLabel: StringResource,
    val syncFailedHelp: StringResource,
    /** Names where the sync sign-in is kept: the Android Keystore, or the desktop's keyring, which can be locked. */
    val syncTokenUnreadableLabel: StringResource,
    val syncTokenUnreadableHelp: StringResource,
    /** Reads it again now, which on a desktop asks the person to unlock the keyring. */
    val syncTokenUnreadableAction: StringResource,
    /** Says once what the mark after a setting's title is, and how its sync choice opens: pressed, or right-clicked. */
    val syncMarkHint: StringResource,
    val securitySettingsSummary: StringResource,
    val monthlyRecapSummary: StringResource,
    /** Names the parts of a page that turn it or show the menu when pressed. */
    val pageZonesLabel: StringResource,
    val invertPageZonesLabel: StringResource,
    val showPageZonesOverlayLabel: StringResource,
    /** Null where a page can't be held: a held mouse button drags it, and the right button opens the actions. */
    val pageActionsOnLongPressLabel: StringResource?,
    /**
     * Names the chapter row action a swipe towards the start runs. A mouse has nothing to swipe with, so there the
     * two actions are named as the buttons the row shows under the pointer, in their order.
     */
    val chapterSwipeToStartLabel: StringResource,
    val chapterSwipeToEndLabel: StringResource,
    val browseLongPressPriorityLabel: StringResource,
    val longPressActionsLabel: StringResource,
    /** Takes the source's name. */
    val longPressActionsForSourceLabel: StringResource,
    val triStateChipHint: StringResource,
    /** Says how a destination is picked up in the navigation editor: pressed and held, or dragged. */
    val navigationEditorInstructions: StringResource,
    val viewerToolsArrangingInstructions: StringResource,
    /** Takes the destination's name. */
    val navigationDestinationMoveHint: StringResource,
    val autoScrollSummary: StringResource,
    /** Null where the platform asks no permission to install extensions. */
    val installPermissionWarning: StringResource?,
    /** Null where the player doesn't set the screen's brightness. */
    val rememberBrightnessSummary: StringResource?,
    /** Shown only where the network reader tells Wi-Fi apart. */
    val wifiOnlyLabel: StringResource,
    /** Pictures the reading mode that follows the reader's default. */
    val defaultReadingModeIcon: ImageVector,
    /** Pictures the network that work kept off costly connections waits for. */
    val unmeteredNetworkIcon: ImageVector,
    /**
     * The Settings entry of the app's own touchpad settings; null where the system hands the app touchpad swipes as
     * touches, as Android does, and the app has none.
     */
    val touchpadSettings: SettingsEntryPresentation?,
    /**
     * What becomes of the other app's extensions when its backup is brought over in the first-run guide; null where
     * apps keep their extensions apart, as on desktop.
     */
    val otherAppExtensionsNote: StringResource?,
    /**
     * Under a QR code that opens a sign-in page on a phone, for a computer to show beside its sign-in code; null where
     * the app runs on the phone itself, which opens the page there. Takes the page's address.
     */
    val signInPageQrNote: StringResource?,
    /** Under a sign-in to a subtitle service: where the password is kept so the app can sign in again each day. */
    val subtitleAccountPasswordNote: StringResource,
    /**
     * Why a subtitle service's account can't be signed in to: there is nowhere to keep its password. Null where the
     * platform always has a place, as Android's Keystore.
     */
    val subtitleAccountUnavailableNote: StringResource?,
    /**
     * Where the system's own translator takes a language, whose name this takes; null where the system has none.
     */
    val addTranslationLanguageHint: StringResource?,
)

/** How a Settings entry for a page of its own shows in the list of settings. */
data class SettingsEntryPresentation(val title: StringResource, val summary: StringResource, val icon: ImageVector)

expect val platformPresentation: PlatformPresentation
