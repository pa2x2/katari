package app.katari.presentation.kit.content

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.sp
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.style

/**
 * A number at the foot of a [app.katari.presentation.kit.surface.BookSpine], such as how many chapters are unread or
 * the number of a new one, as wide as the spine. One with many digits is set smaller. [contentDescription] is what a
 * screen reader says for it, such as "6 unread". On a cover, use a [Badge].
 */
@Composable
fun SpineBadge(
    text: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.Primary,
) {
    val (fill, content) = tone.colors()
    val style = TextRole.Badge.style(MaterialTheme.typography)
    Box(
        modifier = modifier
            .clearAndSetSemantics { this.contentDescription = contentDescription }
            .padding(horizontal = KatariTheme.spacing.xs)
            .fillMaxWidth()
            .background(fill, KatariTheme.shapes.full)
            .padding(KatariTheme.spacing.xxs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = content,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = SMALLEST, maxFontSize = style.fontSize),
            style = style.inDirectionOf(text),
        )
    }
}

private val SMALLEST = 6.sp
