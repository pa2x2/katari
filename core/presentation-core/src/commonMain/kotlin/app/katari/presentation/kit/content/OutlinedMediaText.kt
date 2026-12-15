package app.katari.presentation.kit.content

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.style

/**
 * Text drawn straight over pages or video with no backing, outlined in the media background so it reads on any image,
 * such as a reader's page number.
 *
 * [icon] hangs before the text at the size of its letters, outlined the same way, and [twinkle] glints its separate
 * shapes in turn while the work it stands for runs, such as the upscaling sparkle beside a page's number while that
 * page upscales. It lies outside the text's bounds, so the text stays where it stands as the icon comes and goes. An
 * empty [text] leaves the icon alone.
 */
@Composable
fun OutlinedMediaText(
    text: String,
    modifier: Modifier = Modifier,
    role: TextRole = TextRole.Badge,
    icon: ImageVector? = null,
    iconDescription: String? = null,
    twinkle: Boolean = false,
) {
    if (icon == null) {
        OutlinedText(text, role, modifier)
        return
    }
    val side = with(LocalDensity.current) { role.style(MaterialTheme.typography).fontSize.toDp() }
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        OutlinedText(text, role, Modifier)
        OutlinedIcon(
            icon = icon,
            description = iconDescription,
            twinkle = twinkle,
            modifier = Modifier
                .offset(x = -(side + KatariTheme.spacing.xs))
                .size(side),
        )
    }
}

@Composable
private fun OutlinedText(text: String, role: TextRole, modifier: Modifier) {
    val fillColor = KatariTheme.colors.onMedia
    val outlineColor = KatariTheme.colors.media
    var textLayoutResult by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = text,
        role = role,
        tone = ContentTone.OnMedia,
        onTextLayout = { textLayoutResult = it },
        modifier = modifier.drawWithContent {
            val layoutResult = textLayoutResult
            if (layoutResult == null) {
                drawContent()
                return@drawWithContent
            }
            layoutResult.multiParagraph.paint(
                canvas = drawContext.canvas,
                color = outlineColor,
                drawStyle = Stroke(width = OUTLINE_WIDTH_PX),
            )
            layoutResult.multiParagraph.paint(canvas = drawContext.canvas, color = fillColor, drawStyle = Fill)
        },
    )
}

@Composable
private fun OutlinedIcon(icon: ImageVector, description: String?, twinkle: Boolean, modifier: Modifier) {
    val fill = KatariTheme.colors.onMedia
    val outline = KatariTheme.colors.media
    val shapes = remember(icon) { icon.shapes() }
    val glint = if (twinkle) rememberTwinkle() else null
    Box(
        modifier
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .drawBehind { drawShapes(shapes, fill, glint, outline, OUTLINE_WIDTH_PX) },
    )
}

private const val OUTLINE_WIDTH_PX = 4f
