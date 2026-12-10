package app.katari.presentation.kit.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.theme.TextRole

/**
 * About 30 characters of body text, so a message beside controls still reads as sentences. It is counted in body text
 * sizes rather than set as one length in sp: large font sizes scale up less than small ones, so a long sp length would
 * stay nearly the same while the text it measures grows.
 */
internal val ReadableLine: Dp
    @Composable
    @ReadOnlyComposable
    get() = with(LocalDensity.current) { TextRole.Body.drawingStyle.fontSize.toDp() } * READABLE_LINE_EMS

private const val READABLE_LINE_EMS = 15
