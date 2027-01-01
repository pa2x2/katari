package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import app.katari.presentation.kit.resources.Res
import app.katari.presentation.kit.resources.murecho
import org.jetbrains.compose.resources.Font

/**
 * Murecho, the family titles, headings and figures are set in on every platform. Its one file is a variable font whose
 * default instance is Thin, so each weight sets its own axis value. A letter Murecho lacks falls back to the platform's
 * fonts on its own, leaving the rest of the title in Murecho.
 *
 * The bundled file is Google Fonts' Murecho with only its OS/2 USE_TYPO_METRICS flag set. Its hhea ascent is tall
 * enough for Japanese, so a line box sized by it sits the capitals 0.07 em low, and a title beside an icon or a badge
 * reads as dropped; the typo metrics the flag selects centre them.
 */
@Composable
internal fun rememberTitleFontFamily(): FontFamily {
    val fonts = TITLE_WEIGHTS.map { weight ->
        Font(Res.font.murecho, weight, FontStyle.Normal, FontVariation.Settings(FontVariation.weight(weight.weight)))
    }
    return remember(fonts) { FontFamily(fonts) }
}

internal val TITLE_WEIGHTS =
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.Black)

/** For the heaviest weight, whose letters stand too far apart at the font's own spacing. */
internal val HEAVY_LETTER_SPACING = (-0.03).em
