package app.katari.tools.uikitgallery.story

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/** A component under [caption]; with [bleeds], one that insets itself, such as a row, reaches the window's edges. */
@Composable
fun Specimen(caption: String, bleeds: Boolean = false, content: @Composable () -> Unit) {
    val inset = Modifier.padding(horizontal = KatariTheme.spacing.contentInset)
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = KatariTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
    ) {
        Text(caption, inset, role = TextRole.Caption, tone = ContentTone.Secondary)
        Column(if (bleeds) Modifier else inset) { content() }
    }
}

/** States of one small component side by side, wrapping where they don't fit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SideBySide(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) { content() }
}
