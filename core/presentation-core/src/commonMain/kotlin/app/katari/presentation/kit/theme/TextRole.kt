package app.katari.presentation.kit.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** What a piece of text is for. The role fixes its size, weight and default colour. */
enum class TextRole {
    /** App bar titles. */
    ScreenTitle,

    /** Titles of sheets and dialogs. */
    SheetTitle,

    /** The name of what a page is about, such as an extension's. A series, film or book has a `LeadTitle`. */
    DetailTitle,

    /** Headings inside cards and sheets. */
    SectionTitle,

    /** Headers above a group of rows. */
    GroupLabel,

    /** Titles of list rows on screens. */
    ItemTitle,

    /** Paragraphs, descriptions and titles of compact rows. */
    Body,

    /** Row subtitles, hints and other secondary text. */
    Supporting,

    /** Buttons, tabs and chips. */
    Label,

    /** Pills, badges and counters. */
    Badge,

    /** Small captions, such as banner notices and notes inside a card. */
    Caption,

    /** Titles of entries laid under or over their covers in grids. */
    CoverTitle,

    /** Large numbers in statistics. */
    Metric,

    /** The one figure a statistics section or sheet leads with, larger than every [Metric] around it. */
    LeadMetric,

    /** Oversized text such as the empty-screen face. */
    Display,

    /** The one largest figure of a page, above [Display], such as the headline number of a shared story page. */
    Hero,

    /** Machine text such as logs, schemas and search syntax, in a monospace face. */
    Code,

    /** A short code the person reads off this screen and types on another device, such as a link code. */
    TypedCode,
}

internal fun TextRole.style(typography: Typography): TextStyle = when (this) {
    TextRole.ScreenTitle -> typography.titleLarge
    TextRole.SheetTitle -> typography.headlineSmall.copy(
        fontWeight = FontWeight.Medium,
        // A step under the title of the screen the sheet or dialog opens over
        fontSize = 20.sp,
        lineHeight = 28.sp,
    )
    TextRole.DetailTitle -> typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold)
    // Headings take the title family from titleLarge: titleMedium and titleSmall stay in the interface family for
    // Material's tabs and fields.
    TextRole.SectionTitle -> typography.titleMedium.copy(
        fontFamily = typography.titleLarge.fontFamily,
        fontWeight = FontWeight.SemiBold,
    )
    TextRole.GroupLabel -> typography.titleSmall.copy(
        fontFamily = typography.titleLarge.fontFamily,
        fontWeight = FontWeight.SemiBold,
    )
    TextRole.ItemTitle -> typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
    TextRole.Body -> typography.bodyMedium
    TextRole.Supporting -> typography.bodySmall
    TextRole.Label -> typography.labelLarge
    TextRole.Badge -> typography.labelSmall
    TextRole.Caption -> typography.labelMedium
    TextRole.CoverTitle -> typography.bodyMedium.copy(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    )
    TextRole.Metric -> typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold)
    TextRole.LeadMetric -> typography.displaySmall.copy(
        fontWeight = FontWeight.Black,
        letterSpacing = HEAVY_LETTER_SPACING,
    )
    TextRole.Display -> typography.displayMedium
    TextRole.Hero -> typography.displayLarge
    TextRole.Code -> typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
    TextRole.TypedCode -> typography.headlineMedium.copy(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
    )
}

/** The colour a role uses unless the caller asks for a tone; [Color.Unspecified] inherits the content colour. */
@Composable
@ReadOnlyComposable
internal fun TextRole.defaultColor(): Color = when (this) {
    TextRole.GroupLabel -> ContentTone.Primary.color()
    TextRole.Supporting -> ContentTone.Secondary.color()
    // Read off the screen and typed elsewhere, so in full contrast even inside a dialog's quieter content colour
    TextRole.TypedCode -> KatariTheme.colors.onSurface
    else -> Color.Unspecified
}
