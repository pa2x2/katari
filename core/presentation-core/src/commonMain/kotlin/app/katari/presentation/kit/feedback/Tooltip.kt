package app.katari.presentation.kit.feedback

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipScope
import androidx.compose.material3.TooltipState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.LocalFocusRoot
import app.katari.presentation.kit.pointer.LocalWindowHasMouse
import app.katari.presentation.kit.shortcut.KeyboardShortcut
import app.katari.presentation.kit.shortcut.LocalKeyboardShortcuts
import app.katari.presentation.kit.shortcut.ShortcutKeyCaps
import app.katari.presentation.kit.shortcut.ShortcutKeys
import app.katari.presentation.kit.surface.OnContainerFill
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.colors
import app.katari.presentation.kit.theme.KatariTheme

/**
 * Shows [text] above [content] on long press or hover; it never takes focus, so it cannot trap keyboard navigation. In
 * a window with keyboard shortcuts it also shows the keys of [shortcut], the action's shortcut.
 */
@Composable
fun Tooltip(
    text: String,
    modifier: Modifier = Modifier,
    shortcut: KeyboardShortcut? = null,
    content: @Composable () -> Unit,
) {
    val state = rememberTooltipState()
    val escapable = remember(state) { EscapableTooltipState(state) }
    val covered = LocalFocusRoot.current?.isCovered == true
    LaunchedEffect(covered) {
        // What the button opened may be over its tooltip, which stays for as long as the button has focus
        if (covered) state.dismiss()
    }
    val keys = shortcut?.keys?.take(1)?.takeIf { LocalKeyboardShortcuts.current != null }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            TooltipFill {
                if (keys.isNullOrEmpty()) {
                    Text(text)
                } else {
                    TextWithKeys(text, keys)
                }
            }
        },
        state = escapable,
        modifier = modifier.onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) escapable.leaveAtOnce()
            false
        },
        focusable = false,
    ) {
        CompositionLocalProvider(LocalInTooltip provides true, content = content)
    }
}

/**
 * Names [keys], which do [text] to what [content] is, above it while [shown], such as those that move the focused row
 * of a list to put in order. Unlike a [Tooltip] it shows for as long as it is told to, and never for a pointer.
 */
@Composable
internal fun KeysTip(text: String, keys: List<ShortcutKeys>, shown: Boolean, content: @Composable () -> Unit) {
    // Of its own, or the tooltip of the button the keyboard came from would take its place as it shows late
    val turns = remember { MutatorMutex() }
    val state = rememberTooltipState(isPersistent = true, mutatorMutex = turns)
    LaunchedEffect(state, shown) {
        if (shown) state.show()
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { TooltipFill { TextWithKeys(text, keys) } },
        state = state,
        focusable = false,
        enableUserInput = false,
        content = content,
    )
}

/**
 * In a window worked with a mouse, shows [text] above [content] on hover, with the keys of [shortcut] as [Tooltip]
 * does; elsewhere, and inside another tooltip's anchor or for null [text], it shows [content] alone.
 */
@Composable
fun HoverTooltip(text: String?, shortcut: KeyboardShortcut? = null, content: @Composable () -> Unit) {
    if (text != null && LocalWindowHasMouse.current && !LocalInTooltip.current) {
        Tooltip(text, shortcut = shortcut, content = content)
    } else {
        content()
    }
}

/**
 * Shows [text] under [position], where the pointer is in the box this is placed in, for content that names its own
 * tooltips as the pointer moves over it, such as a web page; null shows none. It goes over the box's content, after it.
 */
@Composable
fun BoxScope.PointerTooltip(text: String?, position: Offset) {
    if (text == null) return
    key(text) {
        val state = rememberTooltipState(isPersistent = true)
        LaunchedEffect(state) { state.show() }
        Box(modifier = Modifier.matchParentSize()) {
            // Around the tooltip box, which places the tooltip by its own bounds rather than by its anchor's
            Box(modifier = Modifier.offset { position.round() }) {
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                    tooltip = { TooltipFill { Text(text) } },
                    state = state,
                    focusable = false,
                    enableUserInput = false,
                ) {
                    Spacer(modifier = Modifier.size(PointerHeight))
                }
            }
        }
    }
}

/**
 * Material's tooltip box takes the Escape press that hides the tooltip of a focused control, so a panel or a search
 * needed a second one to close. Once told to [leaveAtOnce], this counts as hidden right away, before the fade-out ends,
 * and the box lets the press through.
 */
private class EscapableTooltipState(private val state: TooltipState) : TooltipState by state {
    private var left by mutableStateOf(false)

    override val isVisible: Boolean get() = state.isVisible && !left

    override suspend fun show(mutatePriority: MutatePriority) {
        left = false
        state.show(mutatePriority)
    }

    fun leaveAtOnce() {
        if (!isVisible) return
        left = true
        state.dismiss()
    }
}

/** A tooltip's frame, on the inverse fill, so kit components inside, such as key caps, take its colours. */
@Composable
private fun TooltipScope.TooltipFill(content: @Composable () -> Unit) {
    val (fill, contentColor) = SurfaceContainer.Inverse.colors(KatariTheme.colors)
    PlainTooltip(containerColor = fill, contentColor = contentColor) {
        OnContainerFill(SurfaceContainer.Inverse, content)
    }
}

@Composable
private fun TextWithKeys(text: String, keys: List<ShortcutKeys>) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text)
        ShortcutKeyCaps(keys)
    }
}

// The tooltip goes under the pointer's arrow rather than over it
private val PointerHeight = 20.dp

/** True inside a [Tooltip]'s anchor, so an icon button there doesn't add a tooltip of its own. */
internal val LocalInTooltip = staticCompositionLocalOf { false }
