package app.katari.presentation.kit.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.unit.LayoutDirection
import app.katari.presentation.kit.theme.colorscheme.BaseColorScheme
import app.katari.presentation.kit.theme.colorscheme.CatppuccinColorScheme
import app.katari.presentation.kit.theme.colorscheme.ClassicColorScheme
import app.katari.presentation.kit.theme.colorscheme.DefaultColorScheme
import app.katari.presentation.kit.theme.colorscheme.GreenAppleColorScheme
import app.katari.presentation.kit.theme.colorscheme.LavenderColorScheme
import app.katari.presentation.kit.theme.colorscheme.MidnightDuskColorScheme
import app.katari.presentation.kit.theme.colorscheme.MonochromeColorScheme
import app.katari.presentation.kit.theme.colorscheme.NordColorScheme
import app.katari.presentation.kit.theme.colorscheme.StrawberryColorScheme
import app.katari.presentation.kit.theme.colorscheme.TakoColorScheme
import app.katari.presentation.kit.theme.colorscheme.TealTurqoiseColorScheme
import app.katari.presentation.kit.theme.colorscheme.TidalWaveColorScheme
import app.katari.presentation.kit.theme.colorscheme.TokyoNightColorScheme
import app.katari.presentation.kit.theme.colorscheme.YinYangColorScheme
import app.katari.presentation.kit.theme.colorscheme.YotsubaColorScheme
import app.katari.presentation.kit.theme.colorscheme.rememberMonetColorScheme
import app.katari.presentation.kit.theme.colorscheme.withReadableContent
import app.katari.presentation.kit.window.ProvideWindowLayout
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.TabletUiMode
import tachiyomi.i18n.locale.textsRunRightToLeft
import tachiyomi.presentation.core.util.collectAsState

/**
 * The app's theme, in the colours and fonts the user chose, laid out in the direction the app's texts run. An app or a
 * window puts it at its root; screens don't.
 */
@Composable
fun KatariTheme(content: @Composable () -> Unit) = KatariTheme(appTheme = null, amoled = null) {
    // The platform mirrors by the system's language, which the app may not be in
    val rightToLeft = textsRunRightToLeft(LocalLocale.current.platformLocale)
    CompositionLocalProvider(
        LocalLayoutDirection provides if (rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr,
        content = content,
    )
}

@Composable
internal fun KatariTheme(
    appTheme: AppTheme? = null,
    amoled: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val graph = rememberKatariThemeGraph()
    val uiPreferences = remember(graph) { graph.uiPreferences }
    val tabletUiMode by uiPreferences.tabletUiMode.collectAsState()
    val userTheme = currentUserTheme(uiPreferences)
    val interfaceFamily = rememberInterfaceFontFamily()
    val titleFamily = rememberTitleFontFamily()
    val typography = remember(interfaceFamily, titleFamily) { katariTypography(interfaceFamily, titleFamily) }
    val arabicFamily = rememberArabicTitleFontFamily()
    val titleFamilies = remember(titleFamily, arabicFamily) { TitleFamilies(titleFamily, arabicFamily) }
    ProvideWindowLayout(wideLayoutsAllowed = tabletUiMode != TabletUiMode.NEVER) {
        CompositionLocalProvider(
            LocalReducedMotion provides rememberSystemReducedMotion(),
            LocalTitleFamilies provides titleFamilies,
        ) {
            BaseKatariTheme(
                appTheme = appTheme ?: userTheme.appTheme,
                isAmoled = amoled ?: userTheme.isAmoled,
                isDark = userTheme.isDark,
                typography = typography,
                content = content,
            )
        }
    }
}

/**
 * [content] in the user's theme made [dark] or light whatever the app's own is, for what is drawn on a surface of the
 * other kind, such as a chapter's card on a reader's black pages in a light app.
 */
@Composable
internal fun KatariTheme(dark: Boolean, content: @Composable () -> Unit) {
    val userTheme = currentUserTheme(rememberKatariThemeGraph().uiPreferences)
    BaseKatariTheme(
        appTheme = userTheme.appTheme,
        isAmoled = userTheme.isAmoled,
        isDark = dark,
        typography = MaterialTheme.typography,
        content = content,
    )
}

/** The app's default theme for a `@Preview`, which has no user's choices to read. */
@Composable
fun KatariPreviewTheme(
    isAmoled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val titleFamily = rememberTitleFontFamily()
    val typography = remember(titleFamily) { katariTypography(interfaceFamily = null, titleFamily) }
    BaseKatariTheme(AppTheme.DEFAULT, isAmoled, isSystemInDarkTheme(), typography, content)
}

@Composable
private fun BaseKatariTheme(
    appTheme: AppTheme,
    isAmoled: Boolean,
    isDark: Boolean,
    typography: Typography,
    content: @Composable () -> Unit,
) {
    val monetColorScheme = rememberMonetColorScheme()
    val colorScheme = remember(appTheme, isDark, isAmoled, monetColorScheme) {
        getThemeColorScheme(
            monetColorScheme = monetColorScheme,
            appTheme = appTheme,
            isDark = isDark,
            isAmoled = isAmoled,
        )
    }
    val colors = remember(colorScheme, isDark, appTheme) {
        KatariColors(colorScheme, isDark, isMonochrome = appTheme == AppTheme.MONOCHROME)
    }
    MaterialExpressiveTheme(colorScheme = colorScheme, typography = typography, shapes = KatariShapes.material) {
        CompositionLocalProvider(LocalKatariColors provides colors, content = content)
    }
}

/**
 * The kit's scales: spacing, sizes and text roles for screens, colours and shapes for the kit's own components. A size
 * or colour typed into a screen fails the build.
 */
object KatariTheme {
    internal val colors: KatariColors
        @Composable
        @ReadOnlyComposable
        get() = LocalKatariColors.current

    /** Colours for drawing charts, the one part of the colour scheme drawing code outside the kit reads directly. */
    val chart: ChartColors
        @Composable
        @ReadOnlyComposable
        get() = LocalKatariColors.current.chart

    /** Colours for marks drawn over a page or image, such as an outlined area or numbered text regions. */
    val markup: MarkupColors
        @Composable
        @ReadOnlyComposable
        get() = LocalKatariColors.current.markup

    val spacing: KatariSpacing get() = KatariSpacing

    val sizes: KatariSizes get() = KatariSizes

    internal val shapes: KatariShapes
        @Composable
        @ReadOnlyComposable
        get() = KatariShapes.current()

    /** How things move and fade here, for every animation that isn't timed on purpose. */
    val motion: KatariMotion
        @Composable
        get() {
            val scheme = MaterialTheme.motionScheme
            val reduced = reducedMotion
            return remember(scheme, reduced) { KatariMotion(scheme, reduced) }
        }

    /**
     * Whether what moves on its own should jump or hold still instead: the system asks for less motion, or the content
     * shows on an e-ink screen ([EInkScreen]).
     */
    val reducedMotion: Boolean
        @Composable
        get() = LocalReducedMotion.current
}

private fun getThemeColorScheme(
    monetColorScheme: () -> BaseColorScheme,
    appTheme: AppTheme,
    isDark: Boolean,
    isAmoled: Boolean,
): ColorScheme {
    val colorScheme = if (appTheme == AppTheme.MONET) {
        monetColorScheme()
    } else {
        colorSchemes.getOrDefault(appTheme, DefaultColorScheme)
    }
    return colorScheme.getColorScheme(
        isDark = isDark,
        isAmoled = isAmoled,
        overrideDarkSurfaceContainers = appTheme != AppTheme.MONET,
    ).withReadableContent()
}

private val colorSchemes: Map<AppTheme, BaseColorScheme> = mapOf(
    AppTheme.DEFAULT to DefaultColorScheme,
    AppTheme.CLASSIC to ClassicColorScheme,
    AppTheme.CATPPUCCIN to CatppuccinColorScheme,
    AppTheme.TOKYONIGHT to TokyoNightColorScheme,
    AppTheme.GREEN_APPLE to GreenAppleColorScheme,
    AppTheme.LAVENDER to LavenderColorScheme,
    AppTheme.MIDNIGHT_DUSK to MidnightDuskColorScheme,
    AppTheme.MONOCHROME to MonochromeColorScheme,
    AppTheme.NORD to NordColorScheme,
    AppTheme.STRAWBERRY_DAIQUIRI to StrawberryColorScheme,
    AppTheme.TAKO to TakoColorScheme,
    AppTheme.TEALTURQUOISE to TealTurqoiseColorScheme,
    AppTheme.TIDAL_WAVE to TidalWaveColorScheme,
    AppTheme.YINYANG to YinYangColorScheme,
    AppTheme.YOTSUBA to YotsubaColorScheme,
)
