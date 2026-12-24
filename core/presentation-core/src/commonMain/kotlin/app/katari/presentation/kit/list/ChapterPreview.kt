package app.katari.presentation.kit.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.surface.currentSurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A chapter's or episode's still at [modifier]'s width or height, with a placeholder behind it while it loads or when it
 * fails, such as at the start of a [ChapterRow] or in a [ChapterSheet][app.katari.presentation.kit.sheet.ChapterSheet].
 *
 * [aspectRatio] is the still's shape, its width divided by its height, as its source says. It sits in a frame of
 * [frameAspectRatio], 16:9 without one: a still of another shape shows whole inside it, on the placeholder, and one of
 * unknown shape fills it, cut to fit.
 *
 * Where the still stands among other titles' chapters, such as in Updates, [cover] tucks the entry's cover into its
 * bottom-start corner, ringed in the colour of the container around it, so the row names the series as well as the
 * episode.
 *
 * @param contentDescription what a screen reader says for a still with an [onClick].
 * @param preview draws the still with the modifier it is given, which sizes and clips it.
 * @param cover draws the entry's cover with the modifier it is given, which sizes and places it.
 */
@Composable
fun ChapterPreview(
    preview: @Composable (Modifier) -> Unit,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    aspectRatio: Float? = null,
    frameAspectRatio: Float? = null,
    cover: (@Composable (Modifier) -> Unit)? = null,
) {
    val shape = KatariTheme.shapes.coverThumbnail
    val clickModifier = if (onClick != null) {
        Modifier
            .semantics { contentDescription?.let { this.contentDescription = it } }
            .pressable(shape = shape, role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    val frame = frameAspectRatio ?: UNKNOWN_STILL_ASPECT_RATIO
    val still = @Composable { stillModifier: Modifier ->
        Box(
            modifier = stillModifier
                .aspectRatio(frame)
                .clip(shape)
                .background(KatariTheme.colors.placeholder),
            contentAlignment = Alignment.Center,
        ) {
            preview(
                if (aspectRatio == null || aspectRatio == frame) {
                    Modifier.matchParentSize()
                } else {
                    Modifier.aspectRatio(aspectRatio)
                },
            )
        }
    }
    if (cover == null) {
        still(modifier.then(clickModifier))
        return
    }
    val ring = KatariTheme.spacing.xxs
    Box(modifier = modifier.then(clickModifier)) {
        still(Modifier.fillMaxWidth())
        cover(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = -ring, y = ring)
                .fillMaxWidth(COVER_SHARE)
                .clip(shape)
                .background(currentSurfaceContainer())
                .padding(ring),
        )
    }
}

/** The frame of a still whose source didn't say its shape: most such stills are anime episodes'. */
internal const val UNKNOWN_STILL_ASPECT_RATIO = 16f / 9f

/** How much of the still's width the tucked-in cover takes: enough to know the series by, little of the picture. */
private const val COVER_SHARE = 0.23f
