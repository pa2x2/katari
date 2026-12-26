package app.katari.presentation.kit.feedback

import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Stable
import app.katari.presentation.kit.mascot.PonFace

/**
 * The snackbars of one screen or sheet, shown one after another by the kit's Scaffold, Sheet or [SnackbarHost] it is
 * given to.
 */
@Stable
class SnackbarHostState {
    internal val material = androidx.compose.material3.SnackbarHostState()

    /**
     * Shows [message] once those before it are gone, and waits until it goes: true when its action was picked, false
     * when it was dismissed or timed out. [mascot] opens the message with Pon making that face, for a result worth one, such as Library's snackbar after a
     * library update it started.
     */
    @IgnorableReturnValue
    suspend fun showSnackbar(
        message: String,
        actionLabel: String? = null,
        withDismissAction: Boolean = false,
        duration: SnackbarDuration = if (actionLabel == null) SnackbarDuration.Short else SnackbarDuration.Long,
        mascot: PonFace? = null,
    ): Boolean = material.showSnackbar(
        KitSnackbarVisuals(message, mascot, actionLabel, withDismissAction, duration.material),
    ) == androidx.compose.material3.SnackbarResult.ActionPerformed

    /** Takes down the snackbar that shows, if any, so the next one doesn't wait behind it. */
    fun dismissCurrent() {
        material.currentSnackbarData?.dismiss()
    }
}

/** How long a snackbar stays without being answered, by what missing it costs. */
enum class SnackbarDuration(internal val material: androidx.compose.material3.SnackbarDuration) {
    /** 4 seconds, when nothing is lost by missing it, such as "Cover saved" or an Undo that is as easily done by hand. */
    Short(androidx.compose.material3.SnackbarDuration.Short),

    /** 10 seconds, when it offers what can't be had again, or has a reason or a second sentence to read. */
    Long(androidx.compose.material3.SnackbarDuration.Long),

    /** Until it is closed, only when the screen has nothing to show before it is answered, such as a failed load. */
    Indefinite(androidx.compose.material3.SnackbarDuration.Indefinite),
}

internal class KitSnackbarVisuals(
    override val message: String,
    val mascot: PonFace?,
    override val actionLabel: String?,
    override val withDismissAction: Boolean,
    override val duration: androidx.compose.material3.SnackbarDuration,
) : SnackbarVisuals
