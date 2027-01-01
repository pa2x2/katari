package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.katari.presentation.kit.resources.Res
import app.katari.presentation.kit.resources.alexandria
import org.jetbrains.compose.resources.Font

/** The family of titles, headings and figures, and the one their Arabic is set in, since Murecho has none. */
internal class TitleFamilies(val title: FontFamily, val arabic: FontFamily)

internal val LocalTitleFamilies = staticCompositionLocalOf<TitleFamilies?> { null }

@Composable
internal fun rememberArabicTitleFontFamily(): FontFamily {
    val fonts = TITLE_WEIGHTS.map { weight ->
        Font(Res.font.alexandria, weight, FontStyle.Normal, FontVariation.Settings(FontVariation.weight(weight.weight)))
    }
    return remember(fonts) { FontFamily(fonts) }
}

/**
 * [text] as a style of the title family draws it: with its Arabic in the bundled Arabic family. Left to the platform,
 * those letters come from the device's own font, which many devices have in no weight as heavy as a title's.
 */
@Composable
internal fun inTitleFonts(text: AnnotatedString): AnnotatedString {
    val arabic = LocalTitleFamilies.current?.arabic ?: return text
    return remember(text, arabic) { if (text.hasArabic()) withArabicIn(arabic, text) else text }
}

@Composable
internal fun inTitleFonts(text: String): AnnotatedString = inTitleFonts(remember(text) { AnnotatedString(text) })

/** [text] with its Arabic in [family], in [weight], or that of the text around it when null. */
internal fun withArabicIn(family: FontFamily, text: AnnotatedString, weight: FontWeight? = null): AnnotatedString =
    buildAnnotatedString {
        append(text)
        // Arabic letters join: spacing meant for Latin ones pulls them apart or over each other.
        val style = SpanStyle(fontFamily = family, fontWeight = weight, letterSpacing = 0.sp)
        ARABIC.findAll(text).forEach { run -> addStyle(style, run.range.first, run.range.last + 1) }
    }

/**
 * The height of [text]'s lines in large letters, in shares of their size: [latin], which is as tight as letters without
 * much above and below them allow, or what Arabic needs so a tail doesn't run into a hamza of the next line.
 */
internal fun titleLineHeight(text: CharSequence, latin: Float): Float =
    if (text.hasArabic()) maxOf(latin, ARABIC_LINE_HEIGHT) else latin

internal fun CharSequence.hasArabic(): Boolean = ARABIC.containsMatchIn(this)

// Alexandria's heaviest letters reach out of its own line of 1.22: a hamza above it, the dots of a final ya below
private const val ARABIC_LINE_HEIGHT = 1.5f

private const val LETTERS = "[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF\\uFB50-\\uFDFF\\uFE70-\\uFEFC]+"

// With the spaces and marks between its words, so a phrase is one run
private val ARABIC = Regex("$LETTERS(?:[\\s.:!,-]+$LETTERS)*")
