package app.katari.presentation.kit.focus

import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.node.traverseAncestors
import androidx.compose.ui.platform.InspectorInfo

/** What a control is to the keyboard beyond a stop of its own. */
internal enum class FocusPlaceKind {
    Control,

    /** One title or chapter of many, such as a cover or a chapter's row: Tab passes all of a list's in one press. */
    ListItem,

    /** The current one of a set Tab stops at once, such as the open page in the sidebar: Tab lands on it first. */
    Selected,

    /** What its page is for, such as a series page's Resume. */
    Main,

    /**
     * What an offer over the page is for, such as Start over in the player's note that an episode went on, or the way
     * past a problem in it.
     */
    Offer,

    /** A text field, which takes the keys that move through its text itself. */
    Field,
}

/** Whether it only marks the control after it, which is a place of its own. */
internal val FocusPlaceKind.marksControl: Boolean
    get() = this == FocusPlaceKind.Main || this == FocusPlaceKind.Offer

/** [focusPlace] for a control of Material's own, which can't be focused while it isn't [enabled]. */
internal fun Modifier.controlPlace(enabled: Boolean): Modifier =
    if (enabled) focusPlace(FocusPlaceKind.Control) else this

/** The place of one of a set, such as the sidebar's pages, which is the current one while [selected]. */
internal fun selectedPlace(selected: Boolean): FocusPlaceKind =
    if (selected) FocusPlaceKind.Selected else FocusPlaceKind.Control

/**
 * Marks the control after it as one the keyboard can be put on. Compose moves focus from control to control by itself;
 * these are what [FocusRoot] and [FocusAreaState] look through to put it somewhere on purpose, such as on the first
 * title in view.
 */
internal fun Modifier.focusPlace(kind: FocusPlaceKind): Modifier = this then FocusPlaceElement(kind)

/**
 * The control after it is what its page is for, such as a series page's Resume: the first key pressed on the page puts
 * the keyboard on it. Without one, that is the first title or row in view.
 */
fun Modifier.firstKeyLandsHere(): Modifier = focusPlace(FocusPlaceKind.Main)

/**
 * The control after it is what an offer over the page is for, such as Start over in the player's note that an episode
 * went on from its place, or it holds the way past a problem in the page, such as Retry on a chapter that failed to
 * load. The first key lands on it ahead of what the page is for ([firstKeyLandsHere]).
 */
fun Modifier.firstKeyTakesOffer(): Modifier = focusPlace(FocusPlaceKind.Offer)

private data class FocusPlaceElement(val kind: FocusPlaceKind) : ModifierNodeElement<FocusPlaceNode>() {
    override fun create() = FocusPlaceNode(kind)

    override fun update(node: FocusPlaceNode) {
        node.kind = kind
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "focusPlace"
        properties["kind"] = kind
    }
}

internal class FocusPlaceNode(var kind: FocusPlaceKind) :
    Modifier.Node(),
    TraversableNode,
    FocusRequesterModifierNode,
    FocusEventModifierNode,
    CompositionLocalConsumerModifierNode {
    override val traverseKey = FocusPlaceKey

    /** Whether the control or anything in it, such as a button of a row, is focused. */
    var hasFocus = false
        private set

    /** The area it is in directly, rather than one around that, such as a shelf in a list of them. */
    val area: FocusAreaState?
        get() = if (isAttached) (findNearestAncestor(FocusAreaKey) as? FocusAreaNode)?.area else null

    /** The row or tile this is a button of. */
    fun row(): FocusPlaceNode? {
        var row: FocusPlaceNode? = null
        traverseAncestors(FocusPlaceKey) {
            row = (it as? FocusPlaceNode)?.takeUnless { place -> place.kind.marksControl }
            row == null
        }
        return row
    }

    /** The whole list it is in, which may have shelves and sets of its own. */
    fun outerArea(): FocusAreaState? {
        var outer: FocusAreaState? = null
        traverseAncestors(FocusAreaKey) {
            outer = (it as? FocusAreaNode)?.area
            true
        }
        return outer
    }

    /** What of it is in view, in the window. */
    fun bounds(): Rect =
        requireLayoutCoordinates().takeIf { it.isAttached }?.boundsInWindow() ?: Rect.Zero

    override fun onFocusEvent(focusState: FocusState) {
        hasFocus = focusState.hasFocus
        if (focusState.isFocused) currentValueOf(LocalFocusRoot)?.onFocused(this)
    }

    override fun onAttach() {
        currentValueOf(LocalFocusRoot)?.placeAttached(this)
    }

    // A lazy list reuses the node for another of its items, which the keyboard was never on
    override fun onReset() = forget()

    override fun onDetach() = forget()

    private fun forget() {
        hasFocus = false
        currentValueOf(LocalFocusRoot)?.placeDetached(this)
    }
}

internal object FocusPlaceKey
