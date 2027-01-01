package app.katari.presentation.kit.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.katari.presentation.kit.content.alignedInLayout

/**
 * The Material type scale with Expressive's emphasized title. The display, headline and titleLarge slots, which titles
 * and figures take, are set in [titleFamily]; the rest in [interfaceFamily], or Material's default family when null.
 * App bars and other Material components read titleLarge straight from the theme, so its weight is set here; the other
 * emphasized roles only change in [TextRole.style], where Material's own text fields, tabs and pickers don't see them.
 * Body and label text is set closer than Material's, whose spacing looks stretched beside the titles.
 *
 * Each text runs in the direction of its own words, such as an English description in an Arabic app, and by the layout
 * only where it has no letters. Where its lines start is the layout's all the same: see [alignedInLayout].
 */
internal fun katariTypography(interfaceFamily: FontFamily?, titleFamily: FontFamily): Typography {
    val typography = Typography().setIn(interfaceFamily, titleFamily)
    return typography.copy(titleLarge = typography.titleLarge.copy(fontWeight = FontWeight.Medium))
}

private fun Typography.setIn(interfaceFamily: FontFamily?, titleFamily: FontFamily): Typography {
    fun TextStyle.inTitle() = copy(fontFamily = titleFamily, textDirection = TextDirection.Content)
    fun TextStyle.inInterface(spacing: TextUnit = letterSpacing) =
        copy(
            fontFamily = interfaceFamily ?: fontFamily,
            letterSpacing = spacing,
            textDirection = TextDirection.Content,
        )
    return Typography(
        displayLarge = displayLarge.inTitle(),
        displayMedium = displayMedium.inTitle(),
        displaySmall = displaySmall.inTitle(),
        headlineLarge = headlineLarge.inTitle(),
        headlineMedium = headlineMedium.inTitle(),
        headlineSmall = headlineSmall.inTitle(),
        titleLarge = titleLarge.inTitle(),
        titleMedium = titleMedium.inInterface(),
        titleSmall = titleSmall.inInterface(),
        bodyLarge = bodyLarge.inInterface(0.1.sp),
        bodyMedium = bodyMedium.inInterface(0.sp),
        bodySmall = bodySmall.inInterface(0.1.sp),
        labelLarge = labelLarge.inInterface(0.sp),
        labelMedium = labelMedium.inInterface(0.1.sp),
        labelSmall = labelSmall.inInterface(0.2.sp),
        displayLargeEmphasized = displayLargeEmphasized.inTitle(),
        displayMediumEmphasized = displayMediumEmphasized.inTitle(),
        displaySmallEmphasized = displaySmallEmphasized.inTitle(),
        headlineLargeEmphasized = headlineLargeEmphasized.inTitle(),
        headlineMediumEmphasized = headlineMediumEmphasized.inTitle(),
        headlineSmallEmphasized = headlineSmallEmphasized.inTitle(),
        titleLargeEmphasized = titleLargeEmphasized.inTitle(),
        titleMediumEmphasized = titleMediumEmphasized.inInterface(),
        titleSmallEmphasized = titleSmallEmphasized.inInterface(),
        bodyLargeEmphasized = bodyLargeEmphasized.inInterface(0.1.sp),
        bodyMediumEmphasized = bodyMediumEmphasized.inInterface(0.sp),
        bodySmallEmphasized = bodySmallEmphasized.inInterface(0.1.sp),
        labelLargeEmphasized = labelLargeEmphasized.inInterface(0.sp),
        labelMediumEmphasized = labelMediumEmphasized.inInterface(0.1.sp),
        labelSmallEmphasized = labelSmallEmphasized.inInterface(0.2.sp),
    )
}
