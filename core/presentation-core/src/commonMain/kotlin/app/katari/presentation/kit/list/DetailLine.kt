package app.katari.presentation.kit.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.isTextLarge
import app.katari.presentation.kit.content.lineHeight
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/**
 * The line of details under a [CoverRow]'s title, such as the chapter of an update or of a history entry: [text]
 * between the marks [leading] it, such as the entry type's picture and the unread dot, and what follows it in
 * [trailing], such as where reading stopped. The text ends in "…" where it doesn't fit; at large text sizes, which leave
 * room for little more than its first word, it takes a second line first. The marks stay beside its first line. [state]
 * is the chapter's, which screen readers hear after the text; the [ChapterMarks] in [leading] show it. In
 * [TextRole.Body] the line is the row's title, such as in an expanded group, so an unread chapter's is heavier.
 */
@Composable
fun DetailLine(
    text: String?,
    modifier: Modifier = Modifier,
    role: TextRole = TextRole.Supporting,
    tone: ContentTone = ContentTone.Inherit,
    state: ChapterState? = null,
    trailing: @Composable RowScope.() -> Unit = {},
    leading: @Composable RowScope.() -> Unit,
) {
    val gap = KatariTheme.spacing.xs
    val firstLineCentre = with(LocalDensity.current) { role.lineHeight.roundToPx() } / 2
    Row(modifier = modifier) {
        Row(
            modifier = Modifier
                .alignBy { it.measuredHeight / 2 }
                .apartFromText(gap, textFollows = true),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
            content = leading,
        )
        if (text != null) {
            val said = if (state != null) Modifier.saysChapterState(text, state) else Modifier
            Text(
                text = if (role == TextRole.Body) chapterTitle(text, state?.read, role) else AnnotatedString(text),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .alignBy { firstLineCentre }
                    .then(said),
                role = role,
                tone = tone,
                maxLines = if (isTextLarge) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else if (state != null) {
            // Screen readers find what is said by the place it takes up
            Spacer(Modifier.size(1.dp).saysChapterState(name = null, state))
        }
        Row(
            modifier = Modifier
                .alignBy { it.measuredHeight / 2 }
                .apartFromText(gap, textFollows = false),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
            content = trailing,
        )
    }
}

/** Keeps marks a [gap] away from the text beside them, and takes no room at all where there are none to show. */
private fun Modifier.apartFromText(gap: Dp, textFollows: Boolean): Modifier = layout { measurable, constraints ->
    val gapPx = gap.roundToPx()
    val marks = measurable.measure(constraints.offset(horizontal = -gapPx))
    val width = if (marks.width == 0) 0 else marks.width + gapPx
    layout(width, marks.height) { marks.placeRelative(if (textFollows) 0 else width - marks.width, 0) }
}
