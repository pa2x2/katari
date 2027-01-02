package app.katari.platform.presentation

import androidx.compose.ui.graphics.vector.ImageVector
import dev.icerock.moko.resources.StringResource

/**
 * How the texts name pointing and pressing, which differs with what the app is used with: [TouchWording] for a finger
 * and [MouseWording] for a mouse.
 */
class PointerWording(
    /** Pictures what the app is pointed at and pressed with. */
    val icon: ImageVector,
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
)
