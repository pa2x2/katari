package app.katari.presentation.kit.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.currentWindowLayout

/**
 * A figure, such as a QR code, and the words that go with it, centred: the words under the figure, or beside it in a
 * window too short for that, where they would be pushed out of the dialog or sheet it sits in.
 */
@Composable
fun FigureWithText(
    figure: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    text: @Composable ColumnScope.() -> Unit,
) {
    val words: @Composable (Modifier) -> Unit = { wordsModifier ->
        Column(
            modifier = wordsModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
            content = text,
        )
    }
    val window = currentWindowLayout()
    if (window.isShort || (window.usesSideNavigation && window.size.height < StackedMinWindowHeight)) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            figure()
            words(Modifier.weight(1f))
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
        ) {
            figure()
            words(Modifier.fillMaxWidth())
        }
    }
}

// What a QR code over a few lines of text takes in a dialog with a title and buttons
private val StackedMinWindowHeight = 640.dp
