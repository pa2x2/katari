package app.katari.presentation.kit.refresh

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonFace
import app.katari.presentation.kit.progress.CircularProgressIndicator
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A screen's pull to refresh. The pull brings down Pon's head on a disc: surprised while pulled, looking hard in a
 * spinning ring while the refresh runs.
 *
 * The pull is a touch gesture only. Every screen that offers it also shows a [RefreshButton] or [refreshAppBarAction]
 * running the same refresh, which is how a mouse or keyboard reaches it and what owns F5.
 *
 * @param refreshing Whether the layout is currently refreshing
 * @param onRefresh Lambda which is invoked when a swipe to refresh gesture is completed.
 * @param enabled Whether the the layout should react to swipe gestures or not.
 * @param indicatorPadding Content padding for the indicator, to inset the indicator in if required.
 * @param content The content containing a vertically scrollable composable.
 */
@Composable
fun PullRefresh(
    refreshing: Boolean,
    enabled: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    indicatorPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable () -> Unit,
) {
    val state = rememberPullToRefreshState()
    val wheelSkipsPull = remember { WheelScrollSkipsPull() }
    Box(
        modifier = modifier
            .pullToRefresh(
                isRefreshing = refreshing,
                state = state,
                enabled = enabled,
                onRefresh = onRefresh,
            )
            .pointerInput(wheelSkipsPull) {
                awaitPointerEventScope {
                    while (true) {
                        when (awaitPointerEvent(PointerEventPass.Initial).type) {
                            PointerEventType.Scroll -> wheelSkipsPull.wheelDriven = true
                            PointerEventType.Press -> wheelSkipsPull.wheelDriven = false
                        }
                    }
                }
            }
            .nestedScroll(wheelSkipsPull),
    ) {
        content()

        PullToRefreshDefaults.IndicatorBox(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(indicatorPadding)
                .size(INDICATOR_SIZE),
            isRefreshing = refreshing,
            state = state,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Crossfade(targetState = refreshing, animationSpec = KatariTheme.motion.fade()) { refreshing ->
                Pon(if (refreshing) PonFace.LookingHard else PonFace.Surprised, PON_WIDTH)
            }
            if (refreshing) CircularProgressIndicator(Modifier.fillMaxSize())
        }
    }
}

// Larger than Material's 40 dp disc, so Pon's head fits inside the refresh's ring with room to turn
private val INDICATOR_SIZE = 56.dp
private val PON_WIDTH = 36.dp

/**
 * Material's pull settles only in `onPreFling`, and Compose never flings after a mouse wheel or touchpad scroll, so a
 * wheel scroll past the content's top would leave the indicator stuck half-pulled with no way to release or trigger
 * it. Wheel input therefore never pulls; the screen's refresh button is there instead. The flag stays set through the
 * wheel's smooth-scroll animation, which keeps dispatching after the last event, and clears on the next press so touch
 * drags pull again.
 */
private class WheelScrollSkipsPull : NestedScrollConnection {
    var wheelDriven = false

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (wheelDriven && available.y > 0f) Offset(0f, available.y) else Offset.Zero
}
