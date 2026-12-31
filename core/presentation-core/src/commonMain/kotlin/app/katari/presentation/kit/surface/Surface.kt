package app.katari.presentation.kit.surface

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.focus.FocusPlaceKind
import app.katari.presentation.kit.theme.KatariColors
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.LocalContentDimmed
import app.katari.presentation.kit.theme.LocalKatariColors
import app.katari.presentation.kit.material.Surface as ForkedSurface

/** What a surface is filled with; each container sets the matching content colour for what it holds. */
enum class SurfaceContainer {
    Background,
    Surface,
    Lowest,
    Low,
    Default,
    High,
    Highest,
    Primary,
    Secondary,
    Tertiary,
    PrimaryContainer,
    SecondaryContainer,
    TertiaryContainer,
    ErrorContainer,
    SuccessContainer,
    WarningContainer,

    /** Behind what can't be used, such as an engine whose server is gone. */
    UnavailableContainer,

    /** Behind what is switched off or can't be used right now, with disabled content. */
    Disabled,
    Inverse,
    Selected,

    /** The shade over video and pages, with media content colours. */
    MediaScrim,

    /** The darkest media shade, for a full-screen layer whose text must read over whatever the video shows. */
    MediaShade,

    /** Behind full-screen media, such as a video or a page, with media content colours. */
    Media,

    /** The shade behind a modal surface, such as a drawer, dimming what it covers. */
    Scrim,
    Chrome,

    /** A viewer's panels over video: the chrome colour, see-through. */
    VideoChrome,

    /** No fill; content keeps the inherited colour. */
    None,
}

/** A plain fill with no shape, such as a full-screen background. A container with a shape is a component of its own. */
@Composable
fun Surface(
    modifier: Modifier = Modifier,
    container: SurfaceContainer = SurfaceContainer.Surface,
    content: @Composable () -> Unit,
) {
    Surface(modifier, container, KatariTheme.shapes.none, content = content)
}

/** A container with a fill, a [shape] from KatariTheme.shapes and an optional outline, for the kit's components. */
@Composable
internal fun Surface(
    modifier: Modifier = Modifier,
    container: SurfaceContainer = SurfaceContainer.Surface,
    shape: Shape,
    outlined: Boolean = false,
    shadow: Boolean = false,
    content: @Composable () -> Unit,
) {
    val resolved = container.on(LocalSurfaceContainer.current)
    val colors = resolved.contentColors()
    val (fill, contentColor) = resolved.colors(colors)
    androidx.compose.material3.Surface(
        modifier = modifier,
        shape = shape,
        color = fill,
        contentColor = contentColor,
        shadowElevation = if (shadow) KatariTheme.sizes.shadow else KatariTheme.sizes.none,
        border = if (outlined) BorderStroke(KatariTheme.sizes.border, KatariTheme.colors.outlineVariant) else null,
    ) {
        ProvideSurfaceContainer(resolved, colors, content)
    }
}

/** A [Surface] with a shape that can be pressed. */
@Composable
internal fun Surface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: SurfaceContainer = SurfaceContainer.Surface,
    shape: Shape = KatariTheme.shapes.none,
    outlined: Boolean = false,
    shadow: Boolean = false,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    focusPlace: FocusPlaceKind = FocusPlaceKind.Control,
    content: @Composable () -> Unit,
) {
    val resolved = container.on(LocalSurfaceContainer.current)
    val colors = resolved.contentColors()
    val (fill, contentColor) = resolved.colors(colors)
    ForkedSurface(
        onClick = onClick,
        modifier = modifier,
        onLongClick = onLongClick,
        enabled = enabled,
        shape = shape,
        color = fill,
        contentColor = contentColor,
        shadowElevation = if (shadow) KatariTheme.sizes.shadow else KatariTheme.sizes.none,
        border = if (outlined) BorderStroke(KatariTheme.sizes.border, KatariTheme.colors.outlineVariant) else null,
        onClickLabel = onClickLabel,
        focusPlace = focusPlace,
    ) {
        ProvideSurfaceContainer(resolved, colors, content)
    }
}

/**
 * A [Surface] that lets its content draw past its shape, for a panel holding something that floats out of it, such as a
 * viewer panel's timeline with the seek preview above the bar. Without [takesPresses], what it floats over gets the
 * presses on its fill.
 */
@Composable
internal fun UnclippedSurface(
    modifier: Modifier,
    container: SurfaceContainer,
    shape: Shape,
    takesPresses: Boolean = true,
    content: @Composable () -> Unit,
) {
    val resolved = container.on(LocalSurfaceContainer.current)
    val colors = resolved.contentColors()
    val (fill, contentColor) = resolved.colors(colors)
    Box(
        modifier = modifier
            .background(fill, shape)
            .semantics { isTraversalGroup = true }
            // As on a Surface, a press on the fill never reaches what the panel floats over
            .then(if (takesPresses) Modifier.pointerInput(Unit) {} else Modifier),
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            ProvideSurfaceContainer(resolved, colors, content)
        }
    }
}

/** The container the content around here sits on, so a tonal element inside it can keep its contrast. */
private val LocalSurfaceContainer = staticCompositionLocalOf { SurfaceContainer.Background }

/** The container the content composed here sits on. */
@Composable
internal fun currentSurfaceContainer(): SurfaceContainer = LocalSurfaceContainer.current

/** One step above this surface, for what sits on it and stands out, such as an unselected tab or a filled card. */
internal fun SurfaceContainer.raised(): SurfaceContainer = when (this) {
    SurfaceContainer.High, SurfaceContainer.Highest -> SurfaceContainer.Highest
    else -> SurfaceContainer.High
}

/** The fill behind the content composed here, which content with a colour of its own must read on. */
@Composable
@ReadOnlyComposable
internal fun currentFill(): Color = LocalSurfaceContainer.current.colors(KatariTheme.colors).first

/**
 * Whether this container holds content in the media colours, which stay the same in either theme because what is
 * behind them, video, pages or a dimmed screen, does too. The theme's accents don't read there.
 */
internal val SurfaceContainer.holdsMediaContent: Boolean
    get() = this == SurfaceContainer.MediaScrim ||
        this == SurfaceContainer.MediaShade ||
        this == SurfaceContainer.Media ||
        this == SurfaceContainer.Scrim

/**
 * The colours for what this container holds. One holding media content has the picture's shade behind it even inside a
 * viewer's own surface, such as a seek preview over the video from inside the player's bottom panel, so the media
 * content colours there are the picture's again rather than the panel's.
 */
@Composable
private fun SurfaceContainer.contentColors(): KatariColors {
    val colors = KatariTheme.colors
    return if (holdsMediaContent) remember(colors) { colors.overMedia() } else colors
}

@Composable
private fun ProvideSurfaceContainer(
    container: SurfaceContainer,
    colors: KatariColors,
    content: @Composable () -> Unit,
) {
    val filled = container != SurfaceContainer.None
    // Provided even without a fill, so content keeps its state when a fill comes and goes, such as a selected row's
    CompositionLocalProvider(
        LocalSurfaceContainer provides if (filled) container else LocalSurfaceContainer.current,
        LocalKatariColors provides colors,
        // A fill sets its content's colour anew, so a menu opened from a disabled row isn't dimmed with it
        LocalContentDimmed provides (LocalContentDimmed.current && !filled),
        content = content,
    )
}

/**
 * A secondary container on a fill of the same colour, such as a pill in a selected row, would vanish into it; it
 * takes the stronger secondary fill there instead. A surface on the inverse fill, such as a key cap in a tooltip, would
 * be a patch of the other theme's colours; it takes the inverse fill, which stands for the surface there.
 */
private fun SurfaceContainer.on(parent: SurfaceContainer): SurfaceContainer {
    val sameFill = parent == SurfaceContainer.Selected || parent == SurfaceContainer.SecondaryContainer
    return when {
        this == SurfaceContainer.SecondaryContainer && sameFill -> SurfaceContainer.Secondary
        parent == SurfaceContainer.Inverse && isSurfaceTone -> SurfaceContainer.Inverse
        else -> this
    }
}

private val SurfaceContainer.isSurfaceTone: Boolean
    get() = this == SurfaceContainer.Background ||
        this == SurfaceContainer.Surface ||
        this == SurfaceContainer.Lowest ||
        this == SurfaceContainer.Low ||
        this == SurfaceContainer.Default ||
        this == SurfaceContainer.High ||
        this == SurfaceContainer.Highest

/**
 * Gives [content] what a [Surface] of [container] gives what it holds, for a fill drawn by a component that isn't the
 * kit's, such as Material's tooltip.
 */
@Composable
internal fun OnContainerFill(container: SurfaceContainer, content: @Composable () -> Unit) {
    ProvideSurfaceContainer(container, container.contentColors(), content)
}

@Composable
@ReadOnlyComposable
internal fun SurfaceContainer.colors(colors: KatariColors): Pair<Color, Color> = when (this) {
    SurfaceContainer.Background -> colors.background to colors.onBackground
    SurfaceContainer.Surface -> colors.surface to colors.onSurface
    SurfaceContainer.Lowest -> colors.surfaceContainerLowest to colors.onSurface
    SurfaceContainer.Low -> colors.surfaceContainerLow to colors.onSurface
    SurfaceContainer.Default -> colors.surfaceContainer to colors.onSurface
    SurfaceContainer.High -> colors.surfaceContainerHigh to colors.onSurface
    SurfaceContainer.Highest -> colors.surfaceContainerHighest to colors.onSurface
    SurfaceContainer.Primary -> colors.primary to colors.onPrimary
    SurfaceContainer.Secondary -> colors.secondary to colors.onSecondary
    SurfaceContainer.Tertiary -> colors.tertiary to colors.onTertiary
    SurfaceContainer.PrimaryContainer -> colors.primaryContainer to colors.onPrimaryContainer
    SurfaceContainer.SecondaryContainer -> colors.secondaryContainer to colors.onSecondaryContainer
    SurfaceContainer.TertiaryContainer -> colors.tertiaryContainer to colors.onTertiaryContainer
    SurfaceContainer.ErrorContainer -> colors.errorContainer to colors.onErrorContainer
    SurfaceContainer.SuccessContainer -> colors.successContainer to colors.onSuccessContainer
    SurfaceContainer.WarningContainer -> colors.warningContainer to colors.onWarningContainer
    SurfaceContainer.UnavailableContainer -> colors.unavailableContainer to colors.onUnavailableContainer
    SurfaceContainer.Disabled -> colors.disabledContainer to colors.disabledContent
    SurfaceContainer.Inverse -> colors.inverseSurface to colors.inverseOnSurface
    SurfaceContainer.Selected -> colors.selected to colors.onSecondaryContainer
    SurfaceContainer.MediaScrim -> colors.mediaScrim to colors.onMedia
    SurfaceContainer.MediaShade -> colors.mediaScrimEdge to colors.onMedia
    SurfaceContainer.Media -> colors.media to colors.onMedia
    SurfaceContainer.Scrim -> colors.scrim to colors.onMedia
    SurfaceContainer.Chrome -> colors.chrome to colors.onSurface
    SurfaceContainer.VideoChrome -> colors.videoChrome to colors.onSurface
    SurfaceContainer.None -> Color.Transparent to LocalContentColor.current
}

/**
 * Fills this element with [container]'s colour, for a plain area such as the scrim behind the navigation bar. Its
 * content keeps the inherited content colour; use [Surface] for content that should take the container's.
 */
@Composable
fun Modifier.background(container: SurfaceContainer): Modifier = background(container.colors(KatariTheme.colors).first)

/** This container's fill as an Android colour, for a platform view standing in for it, such as a video's shutter. */
@Composable
@ReadOnlyComposable
fun SurfaceContainer.fillArgb(): Int = colors(KatariTheme.colors).first.toArgb()

/** Whether this container's fill is light, so what the system draws over it, such as status bar icons, must be dark. */
@Composable
@ReadOnlyComposable
fun SurfaceContainer.isLight(): Boolean = colors(KatariTheme.colors).first.luminance() > LIGHT_LUMINANCE

private const val LIGHT_LUMINANCE = 0.5f

/**
 * Gives [content] the content colour of [container] without drawing its fill, for content over something that stands
 * in for it, such as a window's root over its background or a header over the artwork behind it.
 */
@Composable
fun ContentOn(container: SurfaceContainer, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides container.colors(KatariTheme.colors).second, content = content)
}
