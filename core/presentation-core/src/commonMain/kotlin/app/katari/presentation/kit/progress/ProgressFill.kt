package app.katari.presentation.kit.progress

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import app.katari.presentation.kit.theme.KatariTheme

/**
 * How far an indicator is filled while it glides after [amount]. Each glide ends before the next sets out for the
 * newest amount: animateFloatAsState starts over with every change, so under a fast download it never gets going.
 */
@Composable
internal fun rememberProgressFill(amount: () -> Float): State<Float> {
    val latestAmount by rememberUpdatedState(amount)
    val fill = remember { Animatable(amount()) }
    val glide: AnimationSpec<Float> =
        if (KatariTheme.reducedMotion) snap() else WavyProgressIndicatorDefaults.ProgressAnimationSpec
    LaunchedEffect(fill, glide) {
        snapshotFlow { latestAmount() }.collect { fill.animateTo(it, glide) }
    }
    return fill.asState()
}
