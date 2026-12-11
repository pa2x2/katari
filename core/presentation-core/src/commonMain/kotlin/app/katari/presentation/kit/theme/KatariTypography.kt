package app.katari.presentation.kit.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/**
 * The Material type scale with Expressive's emphasized title. The display, headline and titleLarge slots, which titles
 * and figures take, are set in [titleFamily]; the rest in [interfaceFamily], or Material's default family when null.
 * App bars and other Material components read titleLarge straight from the theme, so its weight is set here; the other
 * emphasized roles only change in [TextRole.style], where Material's own text fields, tabs and pickers don't see them.
 */
internal fun katariTypography(interfaceFamily: FontFamily?, titleFamily: FontFamily): Typography {
    val typography = Typography().setIn(interfaceFamily, titleFamily)
    return typography.copy(titleLarge = typography.titleLarge.copy(fontWeight = FontWeight.Medium))
}

private fun Typography.setIn(interfaceFamily: FontFamily?, titleFamily: FontFamily): Typography {
    fun TextStyle.inTitle() = copy(fontFamily = titleFamily)
    fun TextStyle.inInterface() = if (interfaceFamily != null) copy(fontFamily = interfaceFamily) else this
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
        bodyLarge = bodyLarge.inInterface(),
        bodyMedium = bodyMedium.inInterface(),
        bodySmall = bodySmall.inInterface(),
        labelLarge = labelLarge.inInterface(),
        labelMedium = labelMedium.inInterface(),
        labelSmall = labelSmall.inInterface(),
        displayLargeEmphasized = displayLargeEmphasized.inTitle(),
        displayMediumEmphasized = displayMediumEmphasized.inTitle(),
        displaySmallEmphasized = displaySmallEmphasized.inTitle(),
        headlineLargeEmphasized = headlineLargeEmphasized.inTitle(),
        headlineMediumEmphasized = headlineMediumEmphasized.inTitle(),
        headlineSmallEmphasized = headlineSmallEmphasized.inTitle(),
        titleLargeEmphasized = titleLargeEmphasized.inTitle(),
        titleMediumEmphasized = titleMediumEmphasized.inInterface(),
        titleSmallEmphasized = titleSmallEmphasized.inInterface(),
        bodyLargeEmphasized = bodyLargeEmphasized.inInterface(),
        bodyMediumEmphasized = bodyMediumEmphasized.inInterface(),
        bodySmallEmphasized = bodySmallEmphasized.inInterface(),
        labelLargeEmphasized = labelLargeEmphasized.inInterface(),
        labelMediumEmphasized = labelMediumEmphasized.inInterface(),
        labelSmallEmphasized = labelSmallEmphasized.inInterface(),
    )
}
