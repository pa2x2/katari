package app.katari.entry.ui.grid

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.katari.presentation.kit.button.ResumeButtonSize
import app.katari.presentation.kit.theme.KatariTheme

internal object EntryGridMetrics {
    private val subtitleLine = 16.sp

    /** The room at the foot of a drawn cover that its title leaves to what the cell puts there. */
    @Composable
    fun drawnTitleFoot(resumeButton: ResumeButtonSize?, hasSubtitle: Boolean): Dp {
        val spacing = KatariTheme.spacing
        val button = resumeButton?.let { it.button + spacing.s } ?: 0.dp
        val subtitle = if (hasSubtitle) {
            with(LocalDensity.current) {
                subtitleLine.toDp()
            } + spacing.s * 2
        } else {
            0.dp
        }
        return maxOf(button, subtitle)
    }
}
