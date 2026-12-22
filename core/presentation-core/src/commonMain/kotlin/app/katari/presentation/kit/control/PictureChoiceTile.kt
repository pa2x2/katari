package app.katari.presentation.kit.control

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.color

/**
 * One choice of a setting shown as a [picture] of it over its [label], in a
 * [app.katari.presentation.kit.list.ChoiceTileGrid]: a screen of covers' display modes drawn as small layouts, a
 * reader's tap-zone layouts or page colours drawn on small pages ([ChoicePage]), a reading mode's icon
 * ([ChoiceIconPicture]). [tag] marks it with a short word under the label, such as "default" on the value a setting
 * falls back to; [onLongClick] offers more for it, such as editing saved colours. [applies] false dims a choice that is
 * kept but doesn't apply right now, such as a reading mode vertical text turns another way; it can still be picked.
 * The label names it to accessibility services, so the picture is not read out.
 */
@Composable
fun PictureChoiceTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String? = null,
    onLongClick: (() -> Unit)? = null,
    applies: Boolean = true,
    picture: @Composable () -> Unit,
) {
    ChoiceTile(selected = selected, onClick = onClick, modifier = modifier, onLongClick = onLongClick) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(KatariTheme.spacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
        ) {
            val content = if (applies) LocalContentColor.current else ContentTone.Disabled.color()
            CompositionLocalProvider(LocalContentColor provides content) {
                Box(modifier = Modifier.clearAndSetSemantics {}) { picture() }
                Text(
                    text = label,
                    role = TextRole.Badge,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    wholeWords = true,
                )
            }
            tag?.let { Badge(text = it, tone = BadgeTone.Muted) }
        }
    }
}

/**
 * A small page for a [PictureChoiceTile] to draw a choice on, such as where taps turn pages or the colour behind
 * them. Pages of one grid are the same size, so their choices compare at a glance.
 */
@Composable
fun ChoicePage(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val shape = KatariTheme.shapes.small
    Box(
        modifier = modifier
            .height(ChoicePageHeight)
            .aspectRatio(PAGE_ASPECT_RATIO)
            .clip(shape)
            .border(KatariTheme.sizes.border, KatariTheme.colors.outlineVariant, shape),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/** [icon] as the picture of a [PictureChoiceTile], such as a reader's reading mode. */
@Composable
fun ChoiceIconPicture(icon: ImageVector) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(KatariTheme.sizes.iconLarge))
}

private val ChoicePageHeight = 72.dp

// A paperback's proportions
private const val PAGE_ASPECT_RATIO = 2f / 3f
