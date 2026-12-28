package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonFace
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.StoryPalette
import app.katari.presentation.kit.theme.StoryTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette

/**
 * A page at the size of its [form], drawn at three pixels per dp: an upright one is always 1080 by 1920, the size it's
 * shared at, whatever the screen. The screen scales it to fit; [modifier] applies to the page itself, as captured.
 *
 * The page has no background of its own: the story fills the whole window with the palette's colour behind it, and a
 * shared page brings its own.
 *
 * @param footer the line at the foot of every page, so a page shared on its own still says whose and when.
 */
@Composable
internal fun RecapPageFrame(
    palette: StoryPalette,
    footer: String,
    form: RecapPageForm,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    StoryTheme(palette, page = true) {
        CompositionLocalProvider(
            LocalDensity provides Density(PAGE_DENSITY, fontScale = 1f),
            LocalRecapPalette provides palette,
            LocalRecapPageForm provides form,
        ) {
            Box(modifier.requiredSize(form.size)) {
                if (form.isBook) WordsPage(palette.shade, form, Modifier.align(Alignment.CenterEnd))
                content()
                // Pon signs every page, so a page shared on its own still shows whose app made it
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(
                            start = form.sideMargin + if (form.isBook) form.size.width / 2 else 0.dp,
                            bottom = StoryMetrics.footerBottom,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Pon(PonFace.PleasedWithItself)
                    // An open book has the period's name over it already
                    if (!form.isBook) Text(text = footer, role = TextRole.Caption, tone = ContentTone.Secondary)
                }
            }
        }
    }
}

/** The other half of an open book, a step from the picture's in colour, from the top of the window to its foot. */
@Composable
private fun WordsPage(color: Color, form: RecapPageForm, modifier: Modifier = Modifier) {
    Spacer(
        modifier.fillMaxWidth(0.5f).fillMaxHeight().drawBehind {
            val end = form.beside.toPx()
            drawRect(
                color,
                topLeft = Offset(if (layoutDirection == LayoutDirection.Ltr) 0f else -end, -form.above.toPx()),
                size = Size(size.width + end, size.height + (form.above + form.below).toPx()),
            )
        },
    )
}

private const val PAGE_DENSITY = 3f
