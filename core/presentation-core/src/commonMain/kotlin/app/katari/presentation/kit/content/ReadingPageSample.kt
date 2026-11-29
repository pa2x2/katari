package app.katari.presentation.kit.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import app.katari.presentation.kit.control.ChoicePage
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.ReadingPalette
import app.katari.presentation.kit.theme.TextRole

/** A few lines of reading text on a page in [palette]'s colours, previewing colours before they are chosen. */
@Composable
fun ReadingPageSample(palette: ReadingPalette, text: String, modifier: Modifier = Modifier) {
    val shape = KatariTheme.shapes.medium
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.background)
            .border(KatariTheme.sizes.border, KatariTheme.colors.outlineVariant, shape)
            .padding(KatariTheme.spacing.l),
    ) {
        CompositionLocalProvider(LocalContentColor provides palette.foreground) {
            Text(text, role = TextRole.Body)
        }
    }
}

/** [palette]'s colours on a small page with "Aa" on it, picturing a choice of reading colours among the others. */
@Composable
fun ReadingPalettePicture(palette: ReadingPalette, modifier: Modifier = Modifier) {
    ChoicePage(modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize().background(palette.background), contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalContentColor provides palette.foreground) {
                Text(SWATCH_SAMPLE, role = TextRole.SectionTitle)
            }
        }
    }
}

// The usual sample of a typeface or text colour; not translated, like a font's own specimen.
private const val SWATCH_SAMPLE = "Aa"
