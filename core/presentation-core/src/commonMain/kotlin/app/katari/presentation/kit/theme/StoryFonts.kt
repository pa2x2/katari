package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.katari.presentation.kit.resources.Res
import app.katari.presentation.kit.resources.murecho
import app.katari.presentation.kit.resources.roboto_flex
import org.jetbrains.compose.resources.Font

/**
 * Roboto Flex, whose letters can be set as narrow or as wide as a story page needs them. The bundled file is Google
 * Fonts' Roboto Flex cut down to the axes used here: weights 650 to 900, widths 25 to 151 and optical sizes from 18.
 *
 * @param opticalSize the size in dp the letters are drawn for: the larger, the tighter they are spaced.
 */
@Composable
internal fun storyFontFamily(weight: Int, width: Float, opticalSize: Float): FontFamily {
    val font = Font(
        Res.font.roboto_flex,
        FontWeight(weight),
        FontStyle.Normal,
        FontVariation.Settings(
            FontVariation.weight(weight),
            FontVariation.width(width),
            FontVariation.Setting("opsz", opticalSize),
        ),
    )
    return remember(font) { FontFamily(font) }
}

/** The fonts of the scripts Roboto Flex lacks, in a story's large letters. */
@Composable
internal fun storyScriptFonts(): StoryScriptFonts {
    val japanese = storyJapaneseFontFamily()
    val arabic = rememberArabicTitleFontFamily()
    return remember(japanese, arabic) { StoryScriptFonts(japanese, arabic) }
}

internal class StoryScriptFonts(private val japanese: FontFamily, private val arabic: FontFamily) {
    /**
     * [text] with its Japanese and Arabic in their own fonts. Left to the platform, a letter a font lacks comes from the
     * device's own font, which many Android phones have in one thin weight.
     */
    fun set(text: String): AnnotatedString = withArabicIn(arabic, withJapaneseIn(japanese, text), FontWeight.Black)
}

/** Whether all of it is Roboto Flex's, whose letters have a width to set. */
internal fun String.hasWidthToSet(): Boolean = !JAPANESE.containsMatchIn(this) && !hasArabic()

@Composable
private fun storyJapaneseFontFamily(): FontFamily {
    val font = Font(
        Res.font.murecho,
        FontWeight.Black,
        FontStyle.Normal,
        FontVariation.Settings(FontVariation.weight(FontWeight.Black.weight)),
    )
    return remember(font) { FontFamily(font) }
}

private fun withJapaneseIn(family: FontFamily, text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    JAPANESE.findAll(text).forEach { run ->
        addStyle(SpanStyle(fontFamily = family, fontWeight = FontWeight.Black), run.range.first, run.range.last + 1)
    }
}

// CJK punctuation, kana, ideographs and full-width forms
private val JAPANESE = Regex("[\\u3000-\\u30FF\\u3400-\\u9FFF\\uF900-\\uFAFF\\uFF00-\\uFFEF]+")
