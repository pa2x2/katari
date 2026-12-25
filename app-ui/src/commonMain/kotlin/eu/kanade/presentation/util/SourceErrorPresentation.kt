package eu.kanade.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.ui.source.SourceFixer
import app.katari.entry.ui.source.rememberSourceFixer
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.ui.di.LocalAppUiGraph
import tachiyomi.domain.source.service.SourceFix
import java.util.WeakHashMap

/**
 * How a screen words the errors of a source's calls and what it offers to fix them: a source that needs the person signed
 * in says "Sign in to <source>", and [fixAction] gives the button opening its sign-in page.
 */
@Stable
class SourceErrorPresentation internal constructor(
    private val words: (Throwable) -> String,
    /** What [error] asks of the person; null when it asks nothing the app can lead to. */
    val fix: (error: Throwable) -> SourceFix?,
    private val fixer: SourceFixer,
) {
    private val told = WeakHashMap<Throwable, String>()

    /** The same words for as long as [error] shows: what it says of the network must not change once the network is back. */
    fun message(error: Throwable): String = told.getOrPut(error) { words(error) }

    /** This one with [words] of the screen's own, such as a feed's. */
    fun wording(words: (Throwable) -> String) = SourceErrorPresentation(words, fix, fixer)

    /** The button leading to [fix], which is the way on where a retry alone would fail again. */
    fun fixAction(error: Throwable): ProblemAction? = fix(error)?.let(fixer::action)
}

/**
 * [SourceErrorPresentation] for errors of [sourceId]'s calls. Once the person has done what an error asked of them,
 * [onFixed] loads again what failed.
 */
@Composable
fun rememberSourceErrorPresentation(sourceId: Long?, onFixed: () -> Unit): SourceErrorPresentation {
    val context = currentPlatformContext()
    val errorMessages = LocalAppUiGraph.current.sourceErrorMessages
    val fixer = rememberSourceFixer(onFixed)
    return remember(context, errorMessages, sourceId, fixer) {
        SourceErrorPresentation(
            words = { error -> errorMessages.message(context, error, sourceId) },
            fix = { error -> sourceId?.let { errorMessages.fix(error, it) } },
            fixer = fixer,
        )
    }
}
