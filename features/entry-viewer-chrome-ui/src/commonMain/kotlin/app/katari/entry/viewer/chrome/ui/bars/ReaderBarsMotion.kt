package app.katari.entry.viewer.chrome.ui.bars

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import app.katari.presentation.kit.theme.KatariTheme

/** How a reader's bars slide in and out: at once where motion is reduced ([KatariTheme.reducedMotion]). */
@Composable
fun <T> readerBarsSlideSpec(): FiniteAnimationSpec<T> = if (KatariTheme.reducedMotion) snap() else tween(SLIDE_MILLIS)

/** How a reader's bars fade as they slide: at once where motion is reduced ([KatariTheme.reducedMotion]). */
@Composable
fun <T> readerBarsFadeSpec(): FiniteAnimationSpec<T> = if (KatariTheme.reducedMotion) snap() else tween(FADE_MILLIS)

private const val SLIDE_MILLIS = 200
private const val FADE_MILLIS = 150
