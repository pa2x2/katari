package app.katari.presentation.kit.pager

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** The screens of a [ScreenPager], which of them it shows and which others it keeps built. */
@Stable
class ScreenPagerState<T : Any> internal constructor(screens: List<T>, initial: T) {
    internal var screens by mutableStateOf(screens)

    internal val pager = PagerState(currentPage = screens.indexOf(initial).coerceAtLeast(0)) { this.screens.size }

    /** The screen being gone to other than by a swipe. */
    internal var goingTo by mutableStateOf<T?>(null)
        private set

    /**
     * The screen to mark as open, as a dock does: while a swipe moves the screens, the one mostly in view, which a
     * finger letting go there stays on. The pager's own target changes sooner, for swipes that then go back.
     */
    val markedScreen: T get() = goingTo ?: screens[pager.currentPage.coerceAtMost(screens.lastIndex)]

    /** How visible the screens are while one takes another's place without a swipe. */
    internal val visibility = Animatable(1f)

    private val built = mutableStateSetOf<T>()
    private var lastActivity = TimeSource.Monotonic.markNow()

    /**
     * Has every screen but the one open next put together anew when it is next gone to. For going to a screen on a
     * request from outside, such as a notification, which can come with a menu open: kept, the screen left would have it
     * open again on going back.
     */
    fun forgetScreens() = built.clear()

    internal fun keep(screen: T) {
        built += screen
    }

    internal fun isBuilt(screen: T): Boolean = screen in built || screen == goingTo || isInView(screen)

    internal fun isInView(screen: T): Boolean =
        abs(pager.currentPage + pager.currentPageOffsetFraction - screens.indexOf(screen)) < 1f - AT_REST_FRACTION

    private fun isAt(screen: T): Boolean =
        screens.getOrNull(pager.currentPage) == screen && !pager.isScrollInProgress

    /** Something was touched or scrolled, so work that can wait does. */
    internal fun onActivity() {
        lastActivity = TimeSource.Monotonic.markNow()
    }

    /** Goes to [screen] with the fade a tap on a dock has, unless a swipe led there already. */
    internal suspend fun goTo(screen: T) {
        if (screen !in screens || (isAt(screen) && visibility.value == 1f)) return
        goingTo = screen
        try {
            // Putting the screen together can take longer than a frame, which shows less before anything moves. After
            // a change of the list of screens, the pager finds the open one's new place by then.
            repeat(2) { withFrameNanos {} }
            if (!isAt(screen)) {
                visibility.animateTo(0f, tween(FADE_OUT_MILLIS, easing = FastOutLinearInEasing))
                pager.scroll(MutatePriority.PreventUserInput) {
                    with(pager) { updateCurrentPage(screens.indexOf(screen)) }
                }
            }
            visibility.animateTo(1f, tween(FADE_IN_MILLIS, easing = LinearOutSlowInEasing))
        } finally {
            goingTo = null
        }
    }

    /** Tells [onSwipedTo] the screen each swipe comes to rest on. */
    internal suspend fun followSwipes(onSwipedTo: (screen: T) -> Unit) = coroutineScope {
        snapshotFlow { pager.isScrollInProgress || goingTo != null }.collectLatest { moving ->
            if (moving) return@collectLatest
            if (abs(pager.currentPageOffsetFraction) < AT_REST_FRACTION) {
                screens.getOrNull(pager.currentPage)?.let(onSwipedTo)
                return@collectLatest
            }
            // A finger has let go and its fling starts within a frame. With none, as when swiping was switched off under
            // the finger, the screens would stay where it left them.
            repeat(2) { withFrameNanos {} }
            this@coroutineScope.launch { pager.animateScrollToPage(pager.currentPage) }
        }
    }

    /**
     * Builds the screens beside the open one while nothing else goes on, so a swipe to one finds it ready. Starts only
     * once the transition that brought the screens in has ended.
     */
    internal suspend fun prepareNeighbours() {
        delay(ENTER_TIME)
        snapshotFlow { pager.currentPage.takeUnless { pager.isScrollInProgress || goingTo != null } }
            .collectLatest { open ->
                if (open == null) return@collectLatest
                for (neighbour in listOf(open + 1, open - 1)) {
                    val screen = screens.getOrNull(neighbour) ?: continue
                    if (screen in built) continue
                    onActivity()
                    awaitQuiet()
                    // No frames come while the app is out of view
                    withFrameNanos {}
                    keep(screen)
                    withFrameNanos {}
                }
            }
    }

    private suspend fun awaitQuiet() {
        while (true) {
            val left = QUIET_TIME - lastActivity.elapsedNow()
            if (left <= Duration.ZERO) return
            delay(left)
        }
    }
}

/** A [ScreenPager]'s state for [screens], in their order, opening on [initial]. */
@Composable
fun <T : Any> rememberScreenPagerState(screens: List<T>, initial: T): ScreenPagerState<T> {
    val state = remember { ScreenPagerState(screens, initial) }
    SideEffect { state.screens = screens }
    return state
}

private const val FADE_OUT_MILLIS = 70
private const val FADE_IN_MILLIS = 130
private val QUIET_TIME = 250.milliseconds
private val ENTER_TIME = 600.milliseconds
