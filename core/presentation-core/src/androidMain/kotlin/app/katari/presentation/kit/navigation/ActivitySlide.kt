package app.katari.presentation.kit.navigation

import android.app.Activity
import android.os.Build
import tachiyomi.i18n.locale.textsRunRightToLeft
import tachiyomi.presentation.core.R

/** Slides this activity in from the end of the line as it opens, as screens inside an activity do. For `onCreate`. */
fun Activity.slideInOverPrevious() {
    val (enter, exit) = slide(onward = true)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, enter, exit)
    } else {
        @Suppress("DEPRECATION")
        overridePendingTransition(enter, exit)
    }
}

/** Slides this activity out the way [slideInOverPrevious] slid it in. For `finish`, after the parent class's. */
fun Activity.slideOutToPrevious() {
    val (enter, exit) = slide(onward = false)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, enter, exit)
    } else {
        @Suppress("DEPRECATION")
        overridePendingTransition(enter, exit)
    }
}

// The animations of the activity coming and of the one going. Where the app runs right to left, going on moves the way
// going back does elsewhere.
private fun slide(onward: Boolean): Pair<Int, Int> = if (onward != textsRunRightToLeft()) {
    R.anim.shared_axis_x_push_enter to R.anim.shared_axis_x_push_exit
} else {
    R.anim.shared_axis_x_pop_enter to R.anim.shared_axis_x_pop_exit
}
