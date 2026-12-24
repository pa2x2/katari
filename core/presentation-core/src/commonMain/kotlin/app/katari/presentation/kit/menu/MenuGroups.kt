package app.katari.presentation.kit.menu

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A menu's outline, with [GroupPadding] above its first item and below its last, as beside a [DropdownMenuDivider].
 * Material leaves [MaterialMenuPadding] there with no way to change it, so the shape starts further in.
 */
internal object MenuShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        with(density) {
            val inset = (MaterialMenuPadding - GroupPadding).toPx()
            Outline.Rounded(
                RoundRect(Rect(0f, inset, size.width, size.height - inset), CornerRadius(MenuCorner.toPx())),
            )
        }
}

/**
 * The break between groups of related items in one menu, such as a list of feeds and the actions that manage them: a
 * gap between two panels. It is painted over the menu's one fill, as a real gap would show scraps of the screen behind.
 */
@Composable
fun DropdownMenuDivider(modifier: Modifier = Modifier) {
    val gapColor = Color.Black.copy(alpha = GAP_SHADE).compositeOver(KatariTheme.colors.background)
    Spacer(
        modifier.fillMaxWidth().height(GroupPadding + GroupGap + GroupPadding).drawWithCache {
            val corner = CornerRadius(GroupCorner.toPx())
            val padding = GroupPadding.toPx()
            val gap = Path().apply {
                // Leaves out the ends of the two panels, which it covers twice
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                addRoundRect(
                    RoundRect(
                        Rect(0f, 0f, size.width, padding),
                        bottomLeft = corner,
                        bottomRight = corner,
                    ),
                )
                addRoundRect(
                    RoundRect(
                        Rect(0f, size.height - padding, size.width, size.height),
                        topLeft = corner,
                        topRight = corner,
                    ),
                )
            }
            onDrawBehind { drawPath(gap, gapColor) }
        },
    )
}

private val MaterialMenuPadding = 8.dp
private val GroupPadding = 4.dp
private val GroupGap = 2.dp
private val GroupCorner = 4.dp
private val MenuCorner = 14.dp

// The shadow the panels would cast into the gap, without which it hardly shows in a light theme
private const val GAP_SHADE = 0.08f
