package app.katari.presentation.kit.control

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.button.ContentButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/**
 * Where playback is, as a button beside a [MediaTimeline], such as a player's "6:12" at the start of its bar;
 * [onClick], announced as [onClickLabel], switches what it shows, such as to the time left. It keeps the width of
 * [widest], the longest [text] it can show, such as the duration, so the bar beside it doesn't shift as the time runs.
 */
@Composable
fun MediaPosition(
    text: String,
    widest: String,
    onClick: () -> Unit,
    onClickLabel: String,
    modifier: Modifier = Modifier,
) {
    ContentButton(
        onClick = onClick,
        // Outer semantics apply after the button's own click semantics, so this replaces its unlabelled action.
        modifier = modifier
            .heightIn(min = KatariTheme.sizes.touchTargetLarge)
            .semantics {
                onClick(label = onClickLabel) {
                    onClick()
                    true
                }
            },
    ) {
        Box(modifier = Modifier.padding(horizontal = KatariTheme.spacing.s), contentAlignment = Alignment.CenterEnd) {
            Text(text = text, role = TextRole.Label, tone = ContentTone.OnMedia, maxLines = 1)
            Text(
                text = widest,
                role = TextRole.Label,
                tone = ContentTone.OnMedia,
                maxLines = 1,
                modifier = Modifier.alpha(0f).clearAndSetSemantics { },
            )
        }
    }
}
