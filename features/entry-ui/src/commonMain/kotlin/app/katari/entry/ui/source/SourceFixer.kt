package app.katari.entry.ui.source

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.AccountCircle
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.presentation.kit.feedback.ProblemAction
import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.source.service.SourceFix
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource

/** How the app leads the person to a [SourceFix], over the screen, reader or player that asks for it. */
interface SourceFixing {
    /** Opens a fix, and calls [onFixed] once the person has been there, to repeat what failed. */
    @Composable
    fun rememberOpener(onFixed: () -> Unit): (SourceFix) -> Unit
}

val LocalSourceFixing = staticCompositionLocalOf<SourceFixing> { error("No SourceFixing provided") }

/** Offers what a source needs of the person as a button, such as Sign in on a chapter that couldn't load. */
@Stable
class SourceFixer internal constructor(
    private val context: PlatformContext,
    val open: (SourceFix) -> Unit,
) {
    fun action(fix: SourceFix) = ProblemAction(context.stringResource(fix.label), { open(fix) }, fix.icon)
}

/** What the button leading to it says. */
val SourceFix.label: StringResource
    get() = when (this) {
        is SourceFix.SignIn -> MR.strings.action_sign_in
        is SourceFix.Settings -> MR.strings.source_settings
    }

val SourceFix.icon: ImageVector
    get() = when (this) {
        is SourceFix.SignIn -> MaterialSymbols.Rounded.AccountCircle
        is SourceFix.Settings -> MaterialSymbols.Rounded.Settings
    }

/** A [SourceFixer] that calls [onFixed] once the person comes back from what it opened. */
@Composable
fun rememberSourceFixer(onFixed: () -> Unit): SourceFixer {
    val context = currentPlatformContext()
    val open = LocalSourceFixing.current.rememberOpener(onFixed)
    return remember(context, open) { SourceFixer(context, open) }
}
