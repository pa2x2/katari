package app.katari.presentation.kit.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.heavyTitleStyle
import app.katari.presentation.kit.layout.RowListScope
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.color

/** The date of a day's rows in a list that [RowListScope.rowsOfDay] adds. */
@Immutable
data class DayDate(
    /** The day of the month, which is set large. */
    val number: String,
    /** What tells the day apart from others with its number, such as "Thu", "Nov" or "Today". */
    val name: String,
    /** Null in the current year. */
    val year: String?,
    /** What the day's rows add up to, such as the time read. */
    val total: String?,
    val isToday: Boolean,
    /** All of it as a screen reader says it. */
    val spoken: String,
)

/** [date] in the margin beside its rows, as wide as the room it is given. */
@Composable
internal fun DayDateBeside(date: DayDate, onClick: (() -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(onClick = onClick, shape = KatariTheme.shapes.small)
            .spokenAs(date)
            .padding(vertical = KatariTheme.spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DayNumber(date)
        DayLine(date.name, date.tone)
        date.year?.let { DayLine(it, date.tone) }
        date.total?.let { DayLine(it, ContentTone.Secondary) }
    }
}

/** [date] above its rows, where they need the whole width, such as at large text sizes. */
@Composable
internal fun DayDateAbove(date: DayDate, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val spacing = KatariTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
            .spokenAs(date)
            .padding(horizontal = rowGroupTextInset())
            .padding(top = spacing.l, bottom = spacing.s),
        horizontalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        DayNumber(date, Modifier.alignByBaseline())
        Text(
            text = listOfNotNull(date.name, date.year).joinToString(" "),
            modifier = Modifier.weight(1f).alignByBaseline(),
            role = TextRole.SectionTitle,
            tone = date.tone,
        )
        date.total?.let {
            Text(it, Modifier.alignByBaseline(), role = TextRole.Body, tone = ContentTone.Secondary)
        }
    }
}

@Composable
private fun DayNumber(date: DayDate, modifier: Modifier = Modifier) {
    androidx.compose.material3.Text(
        text = date.number,
        modifier = modifier,
        color = date.tone.color(),
        maxLines = 1,
        style = heavyTitleStyle(date.number).copy(fontSize = 26.sp),
    )
}

@Composable
private fun DayLine(text: String, tone: ContentTone) {
    Text(text, role = TextRole.Badge, tone = tone, textAlign = TextAlign.Center, maxLines = 2, wholeWords = true)
}

private val DayDate.tone: ContentTone
    get() = if (isToday) ContentTone.Primary else ContentTone.Inherit

private fun Modifier.spokenAs(date: DayDate): Modifier = semantics(mergeDescendants = true) {
    heading()
    contentDescription = date.spoken
}
