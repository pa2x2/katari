package app.katari.presentation.kit.mascot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What Pon says in a bubble on [PonOnRows] or over a [app.katari.presentation.kit.navigation.Sidebar]'s foot, such as
 * asking for a star on GitHub: [text], and under it [action] with its [icon], which a press anywhere on the bubble does.
 * [onClose] is its close button.
 */
@Immutable
class PonSpeech(
    val text: String,
    val action: String,
    val icon: ImageVector,
    val onAction: () -> Unit,
    val onClose: () -> Unit,
)

/** Where Pon stands from its bubble, which the bubble's tail points to. */
internal enum class PonSide { Start, Below }

@Composable
internal fun PonBubble(speech: PonSpeech, pon: PonSide, modifier: Modifier = Modifier) {
    val spacing = KatariTheme.spacing
    val body = KatariTheme.shapes.large
    Surface(
        onClick = speech.onAction,
        modifier = modifier,
        container = SurfaceContainer.High,
        shape = remember(body, pon) { BubbleShape(body, pon) },
    ) {
        Row(
            modifier = Modifier.padding(
                when (pon) {
                    PonSide.Start -> PaddingValues(start = TailLength)
                    PonSide.Below -> PaddingValues(bottom = TailLength)
                },
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(start = spacing.m, top = spacing.s, bottom = spacing.s),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                Text(text = speech.text, role = TextRole.Body)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = speech.icon,
                        contentDescription = null,
                        modifier = Modifier.size(KatariTheme.sizes.iconSmall),
                        tone = ContentTone.Primary,
                    )
                    Text(text = speech.action, role = TextRole.Label, tone = ContentTone.Primary)
                }
            }
            IconButton(
                icon = MaterialSymbols.Rounded.Close,
                contentDescription = stringResource(MR.strings.action_close),
                onClick = speech.onClose,
                tone = ContentTone.Secondary,
            )
        }
    }
}

/**
 * [body] with a tail towards Pon. One outline of both, in the layout's direction, so the press ripple fills the tail
 * and it points at Pon from either side.
 */
private class BubbleShape(private val body: Shape, private val pon: PonSide) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val length = with(density) { TailLength.toPx() }
        val halfWidth = with(density) { TailWidth.toPx() } / 2
        val leftToRight = layoutDirection == LayoutDirection.Ltr
        val tail = Path()
        val bubble = Path()
        when (pon) {
            PonSide.Start -> {
                val bodySize = Size(size.width - length, size.height)
                bubble.addOutline(body.createOutline(bodySize, layoutDirection, density))
                if (leftToRight) bubble.translate(Offset(length, 0f))
                val tip = if (leftToRight) 0f else size.width
                // Starts inside the body, so no gap shows between the two
                val root = if (leftToRight) length + 1f else size.width - length - 1f
                val y = size.height - with(density) { TailFromBottom.toPx() }
                tail.triangle(Offset(root, y - halfWidth), Offset(tip, y), Offset(root, y + halfWidth))
            }
            PonSide.Below -> {
                val bodySize = Size(size.width, size.height - length)
                bubble.addOutline(body.createOutline(bodySize, layoutDirection, density))
                val fromStart = with(density) { TailFromStart.toPx() }
                val x = if (leftToRight) fromStart else size.width - fromStart
                val root = bodySize.height - 1f
                tail.triangle(Offset(x - halfWidth, root), Offset(x, size.height), Offset(x + halfWidth, root))
            }
        }
        return Outline.Generic(Path.combine(PathOperation.Union, bubble, tail))
    }
}

private fun Path.triangle(first: Offset, tip: Offset, last: Offset) {
    moveTo(first.x, first.y)
    lineTo(tip.x, tip.y)
    lineTo(last.x, last.y)
    close()
}

private val TailLength: Dp = 10.dp
private val TailWidth: Dp = 16.dp

// Level with Pon's face beside the bubble, and over the middle of it below
private val TailFromBottom: Dp = 28.dp
private val TailFromStart: Dp = 36.dp
