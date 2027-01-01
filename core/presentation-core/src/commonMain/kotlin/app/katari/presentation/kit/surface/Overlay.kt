package app.katari.presentation.kit.surface

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import app.katari.presentation.kit.content.LocalTabularFigures
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalEInkScreen

/** What an overlay floats over, which sets its fill. */
enum class OverlayStyle {
    /** The app's own full-screen views, such as the reader or a cover viewer: on the chrome colour. */
    Chrome,

    /**
     * Video under the app's own controls, such as the player's panels: on the chrome colour, see-through, with a soft
     * rim of the opaque chrome colour around each control and line of text, so they stand out from the picture.
     */
    VideoChrome,

    /** Media such as a video or artwork: on a translucent shade, with media content colours. */
    Scrim,

    /** Anything, opaquely: on the surface colour, for a message that must read whatever the page shows. */
    Solid,

    /** Anything, raised on the high surface with a shadow, such as a handle beside a side panel. */
    Raised,
}

/**
 * A pill floating over a full-screen view or media, holding controls or a label, such as a cover viewer's actions, a
 * player's play button or a lock mark on an avatar. Clickable when [onClick] is set. One that only shows something for a
 * moment, such as that the video was paused, lets presses through to what it floats over without [takesPresses].
 */
@Composable
fun OverlayPill(
    modifier: Modifier = Modifier,
    style: OverlayStyle = OverlayStyle.Chrome,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    takesPresses: Boolean = true,
    content: @Composable () -> Unit,
) {
    Overlay(
        modifier = modifier,
        style = style,
        shape = KatariTheme.shapes.full,
        onClick = onClick,
        enabled = enabled,
        content = content,
        clipsContent = takesPresses,
        takesPresses = takesPresses,
    )
}

/**
 * A rounded panel floating over a full-screen view or media, holding a message, a preview or a row of tools, such as a
 * reader's text tools, a seek preview or a page that failed to load. Clickable when [onClick] is set.
 */
@Composable
fun OverlayPanel(
    modifier: Modifier = Modifier,
    style: OverlayStyle = OverlayStyle.Chrome,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Overlay(modifier, style, KatariTheme.shapes.large, onClick, enabled = true, content)
}

/**
 * A small panel of figures left up over media while it plays, such as the player's stats for nerds. Presses go through
 * it to what it floats over, all but those on a button it holds, and digits are as wide as each other, so changing
 * figures stay in place. A panel to press or read once is an [OverlayPanel].
 */
@Composable
fun OverlayReadout(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTabularFigures provides true) {
        Overlay(
            modifier = modifier,
            style = OverlayStyle.Scrim,
            shape = KatariTheme.shapes.large,
            onClick = null,
            enabled = true,
            content = content,
            clipsContent = false,
            takesPresses = false,
        )
    }
}

/**
 * An [OverlayPanel] whose content may float past its edge, for a viewer's panel whose timeline shows the seek preview
 * above the bar, over the picture.
 */
@Composable
internal fun UnclippedOverlayPanel(
    style: OverlayStyle,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Overlay(
        modifier = modifier,
        style = style,
        shape = KatariTheme.shapes.large,
        onClick = null,
        enabled = true,
        content = content,
        clipsContent = false,
    )
}

@Composable
private fun Overlay(
    modifier: Modifier,
    style: OverlayStyle,
    shape: Shape,
    onClick: (() -> Unit)?,
    enabled: Boolean,
    content: @Composable () -> Unit,
    clipsContent: Boolean = true,
    takesPresses: Boolean = true,
) {
    // An e-ink screen shows a translucent fill as a dithered grey and a shadow as a smudge
    val eInk = LocalEInkScreen.current
    val container = if (eInk) {
        SurfaceContainer.Surface
    } else {
        when (style) {
            OverlayStyle.Chrome -> SurfaceContainer.Chrome
            OverlayStyle.VideoChrome -> SurfaceContainer.VideoChrome
            OverlayStyle.Scrim -> SurfaceContainer.MediaScrim
            OverlayStyle.Solid -> SurfaceContainer.Surface
            OverlayStyle.Raised -> SurfaceContainer.High
        }
    }
    val rim = if (container == SurfaceContainer.VideoChrome) KatariTheme.colors.chrome else null
    val rimmed: @Composable () -> Unit = if (rim == null) {
        content
    } else {
        { Box(modifier = Modifier.contentRim(rim), propagateMinConstraints = true) { content() } }
    }
    val shadow = style == OverlayStyle.Raised && !eInk
    val edged = if (eInk) modifier.border(KatariTheme.sizes.border, KatariTheme.colors.onSurface, shape) else modifier
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = edged,
            container = container,
            shape = shape,
            shadow = shadow,
            enabled = enabled,
            content = rimmed,
        )
    } else if (clipsContent) {
        Surface(modifier = edged, container = container, shape = shape, shadow = shadow, content = rimmed)
    } else {
        UnclippedSurface(
            modifier = edged,
            container = container,
            shape = shape,
            takesPresses = takesPresses,
            content = rimmed,
        )
    }
}
