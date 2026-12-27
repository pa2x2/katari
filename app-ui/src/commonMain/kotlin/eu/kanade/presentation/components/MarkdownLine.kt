package eu.kanade.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import app.katari.presentation.kit.content.markdownStyle
import com.mikepenz.markdown.annotator.DefaultAnnotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.model.markdownAnnotator

/**
 * One line of [markdown] as text, such as a change in release notes, with its emphasis, code and links. Unlike
 * [MarkdownRender], which parses whole documents in the background and shows nothing until then, it is there at once.
 */
@Composable
internal fun rememberMarkdownLine(markdown: String): AnnotatedString {
    val style = markdownStyle()
    return remember(markdown, style.link, style.codeBackground) {
        markdown.buildMarkdownAnnotatedString(
            // The Text that shows it brings the style
            style = TextStyle.Default,
            annotatorSettings = DefaultAnnotatorSettings(
                linkTextSpanStyle = TextLinkStyles(style = style.link),
                codeSpanStyle = SpanStyle(fontFamily = style.code.fontFamily, background = style.codeBackground),
                annotator = markdownAnnotator(),
                highlightSpanStyle = SpanStyle(color = style.highlightText, background = style.highlightBackground),
            ),
        )
    }
}
