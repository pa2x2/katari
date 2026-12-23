package app.katari.presentation.kit.layout

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.BoxWithConstraints as FoundationBoxWithConstraints

/**
 * A box whose content is composed with the room it has, for layouts that depend on their own width or height, such as
 * how many tiles fit on a line. It stands in for Compose's own, which keeps the sizes of the density before when the
 * density changes while the window doesn't, as with the desktop's interface size: it reads them before it is measured
 * again, then takes the unchanged pixels for unchanged sizes. A whole screen's layout follows `currentWindowLayout()`
 * instead.
 */
@Composable
fun BoxWithConstraints(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    propagateMinConstraints: Boolean = false,
    content: @Composable BoxWithConstraintsScope.() -> Unit,
) {
    FoundationBoxWithConstraints(modifier, contentAlignment, propagateMinConstraints) {
        val density = LocalDensity.current
        val scope = remember(this, density) { ConstraintsInDensity(this, constraints, density) }
        scope.content()
    }
}

private class ConstraintsInDensity(
    boxScope: BoxScope,
    override val constraints: Constraints,
    density: Density,
) : BoxWithConstraintsScope, BoxScope by boxScope {
    override val minWidth: Dp = with(density) { constraints.minWidth.toDp() }
    override val maxWidth: Dp =
        with(density) { if (constraints.hasBoundedWidth) constraints.maxWidth.toDp() else Dp.Infinity }
    override val minHeight: Dp = with(density) { constraints.minHeight.toDp() }
    override val maxHeight: Dp =
        with(density) { if (constraints.hasBoundedHeight) constraints.maxHeight.toDp() else Dp.Infinity }
}
