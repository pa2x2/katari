package app.katari.presentation.kit.feedback

import androidx.compose.material3.SnackbarVisuals
import app.katari.presentation.kit.mascot.PonFace

/** Material's snackbar types, so screens can show snackbars through the kit's SnackbarHost. */
typealias SnackbarHostState = androidx.compose.material3.SnackbarHostState
typealias SnackbarResult = androidx.compose.material3.SnackbarResult
typealias SnackbarDuration = androidx.compose.material3.SnackbarDuration

/**
 * A snackbar whose message opens with Pon making [mascot], for a result worth a face, such as Library's snackbar after
 * a library update it started. Shown with `SnackbarHostState.showSnackbar(visuals)`.
 */
class MascotSnackbarVisuals(
    override val message: String,
    val mascot: PonFace,
    override val actionLabel: String?,
    override val withDismissAction: Boolean,
    override val duration: SnackbarDuration,
) : SnackbarVisuals
