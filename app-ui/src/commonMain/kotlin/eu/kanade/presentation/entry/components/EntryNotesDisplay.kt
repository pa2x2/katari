package eu.kanade.presentation.entry.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import app.katari.presentation.kit.content.RichText
import app.katari.presentation.kit.theme.KatariTheme
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.model.rememberRichTextState

private val FADE_TIME = tween<Float>(500)

@Composable
@OptIn(ExperimentalRichTextApi::class)
fun EntryNotesDisplay(
    content: String,
    modifier: Modifier,
) {
    val alpha = remember { Animatable(1f) }
    var contentUpdatedOnce by remember { mutableStateOf(false) }

    val richTextState = rememberRichTextState()
    LaunchedEffect(content) {
        richTextState.setMarkdown(content)

        if (!contentUpdatedOnce) {
            contentUpdatedOnce = true
            return@LaunchedEffect
        }

        alpha.snapTo(targetValue = 0f)
        alpha.animateTo(targetValue = 1f, animationSpec = FADE_TIME)
    }
    LaunchedEffect(Unit) {
        richTextState.config.unorderedListIndent = 4
        richTextState.config.orderedListIndent = 20
    }

    SelectionContainer {
        RichText(
            modifier = modifier
                // Only animate size if the notes changes
                .then(if (contentUpdatedOnce) Modifier.animateContentSize(KatariTheme.motion.move()) else Modifier)
                .alpha(alpha.value),
            state = richTextState,
        )
    }
}
