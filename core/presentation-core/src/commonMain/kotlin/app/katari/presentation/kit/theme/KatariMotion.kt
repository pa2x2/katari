package app.katari.presentation.kit.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Immutable

/**
 * How what appears, moves and changes in the app moves: Material's expressive springs, or at once where motion is
 * reduced ([KatariTheme.reducedMotion]). Compose's animations each fall back to a spring of their own, so every one
 * names its motion from here. What follows a finger, a clock or a page, such as a page turn or a reader's bars, keeps
 * a timing of its own.
 */
@Immutable
class KatariMotion internal constructor(private val scheme: MotionScheme, private val reduced: Boolean) {

    /** What moves or changes size, such as a bar sliding in or rows making room: goes just past its end and settles. */
    fun <T> move(): FiniteAnimationSpec<T> = if (reduced) snap() else scheme.defaultSpatialSpec()

    /** A small part that moves, such as a dock item's label or an arrow turning: quicker, and bounces more. */
    fun <T> moveSmall(): FiniteAnimationSpec<T> = if (reduced) snap() else scheme.fastSpatialSpec()

    /** Fades and colours, which never go past their end. */
    fun <T> fade(): FiniteAnimationSpec<T> = if (reduced) snap() else scheme.defaultEffectsSpec()
}
