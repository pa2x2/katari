package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import app.katari.presentation.kit.surface.currentFill

/** Colour of text and icons relative to where they sit. [Inherit] takes the colour of the enclosing container. */
enum class ContentTone {
    Inherit,
    Primary,

    /** Secondary text and icons: onSurfaceVariant. */
    Secondary,
    Error,
    Success,
    Warning,

    /** A filter or mode that is switched on. */
    Active,
    OnMedia,
    OnMediaVariant,
    Disabled,

    /** What is done with but still there to read, such as a read chapter: as quiet as text can be and stay readable. */
    Done,

    /** The image's own colours, for logos and artwork. Text treats it as [Inherit]. */
    Original,
}

/**
 * The colour of this tone on the fill around it: the role's own while it reads there, otherwise a tone of it that does,
 * such as a secondary line in a selected row. In a disabled row every tone dims ([LocalContentDimmed]).
 */
@Composable
@ReadOnlyComposable
internal fun ContentTone.color(fallback: Color = Color.Unspecified): Color {
    val colors = KatariTheme.colors
    val role = when (this) {
        ContentTone.Inherit -> return fallback
        ContentTone.Primary -> colors.primary
        ContentTone.Secondary -> colors.onSurfaceVariant
        ContentTone.Error -> colors.error
        ContentTone.Success -> colors.success
        ContentTone.Warning -> colors.warning
        ContentTone.Active -> colors.active
        ContentTone.OnMedia -> return colors.onMedia
        ContentTone.OnMediaVariant -> return colors.onMediaVariant
        ContentTone.Disabled -> return colors.disabledContent
        ContentTone.Done -> currentFill().let { fill ->
            // Over a see-through fill nothing is known of what the text must read on
            if (fill.alpha < 1f) colors.onSurfaceVariant else colors.disabledContent.compositeOver(fill)
        }
        ContentTone.Original -> return Color.Unspecified
    }
    return if (LocalContentDimmed.current) colors.disabledContent else role.readableOn(currentFill())
}

/** Whether what is composed here belongs to a disabled row, so content in a tone of its own dims as the rest does. */
internal val LocalContentDimmed = staticCompositionLocalOf { false }

/** Dims [content] while [dimmed], as what can't be used, whatever tones it is in. */
@Composable
internal fun DimmedContent(dimmed: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalContentDimmed provides (dimmed || LocalContentDimmed.current),
        LocalContentColor provides if (dimmed) KatariTheme.colors.disabledContent else LocalContentColor.current,
        content = content,
    )
}

/** Keeps [content] readable inside [DimmedContent], such as the reason a row is disabled. */
@Composable
internal fun UndimmedContent(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentDimmed provides false, content = content)
}

/** Colour that text and icons inherit; kit containers set it for their content. */
val LocalContentColor: ProvidableCompositionLocal<Color> = androidx.compose.material3.LocalContentColor
