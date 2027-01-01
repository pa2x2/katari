package app.katari.presentation.kit.surface

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.alignedInLayout
import app.katari.presentation.kit.content.breaksWord
import app.katari.presentation.kit.content.heavyTitleStyle
import app.katari.presentation.kit.progress.LinearProgressIndicator
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.inTitleFonts

/** What an [OpeningCover] shows inside: what comes next in the title and how far the person is in it. */
@Immutable
data class CoverInside(
    /** What the page says largest, such as "Ch. 14". */
    val lead: String,
    /** The small line above [lead], such as "48 unread". */
    val note: String?,
    /** How much of the title is behind the person, from 0 to 1. */
    val progress: Float,
    val binding: CoverBinding,
)

/** How a cover is held to what is inside, and so which way it opens. */
enum class CoverBinding {
    Left,

    /** Of a title read from right to left. */
    Right,

    /** A film has no spine, so its poster slides up. */
    None,
}

@Composable
internal fun CoverInsideText(inside: CoverInside, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs)) {
        inside.note?.let {
            Text(it, role = TextRole.Caption, maxLines = 2, overflow = TextOverflow.Ellipsis, wholeWords = true)
        }
        androidx.compose.material3.Text(
            text = inTitleFonts(inside.lead),
            maxLines = MAX_LEAD_LINES,
            overflow = TextOverflow.Ellipsis,
            autoSize = LeadSizes,
            style = heavyTitleStyle(inside.lead).alignedInLayout(),
        )
        LinearProgressIndicator(
            modifier = Modifier.padding(top = KatariTheme.spacing.xs),
            progress = { inside.progress },
            onContainer = true,
        )
    }
}

/**
 * Sizes in shares of the page's width, as a cover is never the same size in two windows: the largest that keeps the
 * text on one line, such as a chapter's number, else the largest that keeps the words of a chapter's name whole.
 */
private data object LeadSizes : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val sizes = SHARES.map { minOf(constraints.maxWidth * it, LargestLead.toPx()).toSp() }
        return sizes.firstOrNull { performLayout(constraints, text, it).lineCount == 1 }
            ?: sizes.drop(1).firstOrNull {
                val layout = performLayout(constraints, text, it)
                layout.lineCount <= LEAD_LINES_WANTED && !layout.breaksWord()
            }
            ?: sizes.last()
    }

    private val SHARES = listOf(0.3f, 0.25f, 0.21f, 0.17f)
}

private val LargestLead = 28.dp
private const val LEAD_LINES_WANTED = 3
private const val MAX_LEAD_LINES = 4
