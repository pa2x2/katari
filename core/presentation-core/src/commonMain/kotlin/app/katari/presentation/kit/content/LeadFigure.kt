package app.katari.presentation.kit.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/**
 * The figure a dashboard section or a sheet leads with, such as the time spent in the chosen period on Statistics,
 * larger than every figure around it. [facts] are short figures read at its end, each value before its label, such as
 * the period's session count. [detail] is a line under it that puts the figure in context, such as the change from the
 * period before.
 */
@Composable
fun LeadFigure(
    value: String,
    modifier: Modifier = Modifier,
    facts: List<Figure> = emptyList(),
    detail: (@Composable () -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        FigureWithFacts(
            figure = {
                Text(text = value, role = TextRole.LeadMetric, shrinkTo = TextRole.SectionTitle)
            },
            facts = {
                if (facts.isNotEmpty()) FactColumn(facts)
            },
        )
        detail?.invoke()
    }
}

@Composable
private fun FactColumn(facts: List<Figure>) {
    Column(modifier = Modifier.padding(bottom = KatariTheme.spacing.xs), horizontalAlignment = Alignment.End) {
        facts.forEach { fact ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = fact.value, role = TextRole.Label, maxLines = 1)
                Text(text = fact.label, role = TextRole.Supporting, maxLines = 1)
            }
        }
    }
}

/**
 * The [facts] at the end of the [figure]'s line. The figure is what the section is for, so it stays whole: where both
 * don't fit, as at large text sizes, the facts move under it.
 */
@Composable
private fun FigureWithFacts(figure: @Composable () -> Unit, facts: @Composable () -> Unit) {
    val gap = KatariTheme.spacing.l
    Layout(contents = listOf(figure, facts), modifier = Modifier.fillMaxWidth()) { (figures, factsSlot), constraints ->
        val loose = constraints.copy(minWidth = 0)
        val beside = factsSlot.firstOrNull()?.measure(loose)
        val besideWidth = beside?.let { it.width + gap.roundToPx() } ?: 0
        val fits = figures.single().maxIntrinsicWidth(Constraints.Infinity) + besideWidth <= constraints.maxWidth
        val lead = figures.single().measure(loose)
        val factsHeight = beside?.height ?: 0
        val height = if (fits) maxOf(lead.height, factsHeight) else lead.height + factsHeight
        layout(constraints.maxWidth, height) {
            lead.placeRelative(0, if (fits) height - lead.height else 0)
            beside?.placeRelative(constraints.maxWidth - beside.width, height - beside.height)
        }
    }
}
