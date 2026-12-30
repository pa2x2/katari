package app.katari.presentation.kit.list

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.roundedfilled.Bookmark
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.lineHeight
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.color
import app.katari.presentation.kit.theme.style
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * How far a chapter or episode has come, as a row shows it with [ChapterMarks] and says it to screen readers after the
 * name. [read] is null for one without a read state, such as a table of contents' heading or a locked chapter, which
 * says neither. An unread one that is [started] was left part way; the row's details say where.
 */
@Immutable
data class ChapterState(
    val read: Boolean?,
    val started: Boolean,
    val bookmark: Boolean,
    val labels: ChapterStateLabels,
)

/** What a [ChapterState] is called for its kind of title, such as Read and Unread, or Watched and Unwatched. */
@Immutable
data class ChapterStateLabels(val read: String, val unread: String) {
    companion object {
        /** For what is read. */
        val reading: ChapterStateLabels
            @Composable get() = ChapterStateLabels(
                read = stringResource(MR.strings.state_read),
                unread = stringResource(MR.strings.unread),
            )
    }
}

/**
 * The marks that lead a chapter's title: a dot while it is unread, half full once it is started, and a bookmark when it
 * is bookmarked. Place them in a row before the text they lead; [role] is that text's role, which the bookmark matches in height. Screen readers hear
 * the state after the title instead, from the [ChapterRow] or the [DetailLine] given the same [state].
 */
@Composable
fun ChapterMarks(state: ChapterState, role: TextRole = TextRole.Body) {
    if (state.read == false) UnreadMark(started = state.started)
    if (state.bookmark) {
        Icon(
            imageVector = MaterialSymbols.RoundedFilled.Bookmark,
            contentDescription = null,
            modifier = Modifier.size(role.lineHeight - KatariTheme.spacing.xxs),
            tone = ContentTone.Primary,
        )
    }
}

@Composable
private fun UnreadMark(started: Boolean) {
    val color = ContentTone.Primary.color()
    Canvas(Modifier.size(UnreadMarkSize)) {
        if (!started) {
            drawCircle(color)
            return@Canvas
        }
        drawArc(
            color = color,
            startAngle = if (layoutDirection == LayoutDirection.Ltr) 90f else -90f,
            sweepAngle = 180f,
            useCenter = true,
        )
        val stroke = StartedMarkStroke.toPx()
        drawCircle(color, radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
    }
}

/**
 * [title] as the row of a chapter or episode shows it in [role]: heavier while it is unread, so new ones stand out of a
 * list without the read ones having to turn too pale to read.
 */
@Composable
fun chapterTitle(title: String, read: Boolean?, role: TextRole): AnnotatedString {
    if (read != false) return AnnotatedString(title)
    val weight = role.style(MaterialTheme.typography).fontWeight ?: FontWeight.Normal
    return AnnotatedString(title, SpanStyle(fontWeight = FontWeight(weight.weight + UNREAD_WEIGHT_STEP)))
}

/** The fade of a picture that belongs to a [done] row, such as the still of an episode already watched. */
internal fun Modifier.donePicture(done: Boolean): Modifier = if (done) alpha(DONE_PICTURE_ALPHA) else this

/**
 * Has screen readers say the state after [name], the text this is on; a null [name] says the state alone. A mark of its
 * own over the text would hide the text from them, as Android leaves out what something else covers.
 */
@Composable
internal fun Modifier.saysChapterState(name: String?, state: ChapterState): Modifier {
    val words = listOfNotNull(
        name,
        state.read?.let { if (it) state.labels.read else state.labels.unread },
        stringResource(MR.strings.action_filter_bookmarked).takeIf { state.bookmark },
    )
    val description = words.reduceOrNull { said, word -> stringResource(MR.strings.list_pair, said, word) }
    return if (description == null) this else semantics { contentDescription = description }
}

private val UnreadMarkSize = 7.dp
private val StartedMarkStroke = 1.25.dp
private const val UNREAD_WEIGHT_STEP = 200
private const val DONE_PICTURE_ALPHA = 0.45f
