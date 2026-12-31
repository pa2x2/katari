package eu.kanade.presentation.more.stats.recap.story

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.more.stats.recap.components.RecapTitleTargets
import eu.kanade.presentation.more.stats.recap.motion.RecapClock
import eu.kanade.presentation.more.stats.recap.motion.recapSlowdown
import eu.kanade.tachiyomi.ui.stats.recap.period.StatisticsRecapPeriod

/**
 * One time a page of a story is open. Coming back to a page is a new visit, which plays it from its start.
 *
 * @param forward whether the page was turned to from the one before it.
 */
@Stable
internal class RecapVisit(val index: Int, val clock: RecapClock, val forward: Boolean) {
    val targets = RecapTitleTargets()
}

/** Which page of a story is open, and the one it's being turned in over until that is covered. */
@Stable
internal class RecapVisits(startIndex: Int, private val newClock: (turnsIn: Boolean) -> RecapClock) {
    var current by mutableStateOf(RecapVisit(startIndex, newClock(false), forward = true))
        private set

    private var before by mutableStateOf<RecapVisit?>(null)

    val leaving: RecapVisit? get() = before?.takeIf { current.clock.turned < 1f }

    fun turnTo(index: Int) {
        // Left before its end, the page shows what it had to tell as it is covered
        current.clock.skipEntrance()
        before = current
        current = RecapVisit(index, newClock(true), forward = index > current.index)
    }
}

/** Remembers the open page through the window changing and the app being restored. */
@Composable
internal fun rememberRecapVisits(period: StatisticsRecapPeriod): RecapVisits {
    val context = currentPlatformContext()
    val still by rememberUpdatedState(KatariTheme.reducedMotion)
    val newClock = { turnsIn: Boolean -> RecapClock(still, context.recapSlowdown(), turnsIn) }
    return rememberSaveable(
        period,
        saver = Saver(save = { it.current.index }, restore = { RecapVisits(it, newClock) }),
    ) {
        RecapVisits(startIndex = 0, newClock)
    }
}
