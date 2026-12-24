package app.katari.presentation.kit.list

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.roundedfilled.Bookmark
import app.katari.icons.materialsymbols.roundedfilled.Circle
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.lineHeight
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * How far a chapter or episode has come, as a row shows it with [ChapterMarks] and says it to screen readers after the
 * name. [read] is null for one without a read state, such as a table of contents' heading or a locked chapter, which
 * says neither.
 */
@Immutable
data class ChapterState(
    val read: Boolean?,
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
 * The marks that lead a chapter's title: a dot while it is unread and a bookmark when it is bookmarked. Place them in a
 * row before the text they lead; [role] is that text's role, which the bookmark matches in height. Screen readers hear
 * the state after the title instead, from the [ChapterRow] or the [DetailLine] given the same [state].
 */
@Composable
fun ChapterMarks(state: ChapterState, role: TextRole = TextRole.Body) {
    if (state.read == false) {
        Icon(
            imageVector = MaterialSymbols.RoundedFilled.Circle,
            contentDescription = null,
            modifier = Modifier.size(UnreadMarkSize),
            tone = ContentTone.Primary,
        )
    }
    if (state.bookmark) {
        Icon(
            imageVector = MaterialSymbols.RoundedFilled.Bookmark,
            contentDescription = null,
            modifier = Modifier.size(role.lineHeight - KatariTheme.spacing.xxs),
            tone = ContentTone.Primary,
        )
    }
}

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

private val UnreadMarkSize = 8.dp
