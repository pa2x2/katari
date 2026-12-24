package app.katari.entry.translation.ui.newchapters

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.MessageRow
import app.katari.presentation.kit.theme.ContentTone
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_set_up
import tachiyomi.i18n.translation_not_set_up
import tachiyomi.presentation.core.i18n.stringResource

/** Says under a choice to translate that nothing will be translated yet, and leads to what is missing. */
@Composable
fun TranslationNotSetUpRow(onSetUp: () -> Unit) {
    MessageRow(
        message = { Text(stringResource(MR.strings.translation_not_set_up), tone = ContentTone.Warning) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Button(label = stringResource(MR.strings.action_set_up), onClick = onSetUp, style = ButtonStyle.Text)
    }
}
