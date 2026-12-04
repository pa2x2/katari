package app.katari.presentation.kit.window

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How wide the kit's floating surfaces are in a window: the one place their widths are set, so a surface that gains
 * room in a bigger window gains it by the window's class, as every kit layout does. A surface given less room than
 * this, such as a narrow window or one half of a half-open fold, takes that room instead.
 */
@Immutable
internal class SurfaceWidths(
    /** A side panel over a viewer, such as the player's settings: wider from an expanded window on. */
    val sidePanel: Dp,
    val sideSheet: SideSheetSize,
    /** A bottom sheet's cap, in a window narrow enough to open sheets from the bottom. */
    val bottomSheet: Dp,
    /** A dialog's cap; a narrower window keeps a margin on each side instead. */
    val dialog: Dp,
    val popover: Dp,
    /** A floating panel's cap, so short content, such as a translation, doesn't stretch across a tablet. */
    val floatingPanel: Dp,
)

/** A side sheet's width and the columns of rows it holds at that width. */
@Immutable
internal class SideSheetSize(val width: Dp, val columns: Int) {
    companion object {
        val OneColumn = SideSheetSize(400.dp, 1)

        // Two columns of rows, each nearly as wide as a one-column sheet's
        val TwoColumns = SideSheetSize(760.dp, 2)
    }
}

/** The widths of floating surfaces in this window. */
internal val WindowLayout.surfaceWidths: SurfaceWidths
    get() = SurfaceWidths(
        sidePanel = when {
            // A short window is a phone held sideways, whose panel grows only to fit its tabs and buttons on one line:
            // the room beside it shows what the panel adjusts
            isShort || width <= WindowWidth.Medium -> 340.dp
            width == WindowWidth.Expanded -> 380.dp
            width == WindowWidth.Large -> 420.dp
            else -> 460.dp
        },
        sideSheet = if (width >= WindowWidth.Large) SideSheetSize.TwoColumns else SideSheetSize.OneColumn,
        bottomSheet = 460.dp,
        // Material's maximum: wider, a message runs to one long line
        dialog = 560.dp,
        popover = 360.dp,
        floatingPanel = 360.dp,
    )
