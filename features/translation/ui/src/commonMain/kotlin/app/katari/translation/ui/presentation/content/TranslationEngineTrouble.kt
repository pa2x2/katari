package app.katari.translation.ui.presentation.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.translation.api.engine.TranslationEngineFailure
import app.katari.translation.ui.presentation.TranslationSessionExternalAction
import app.katari.translation.ui.presentation.engine.help
import app.katari.translation.ui.presentation.engine.message
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.translation_change_engine
import tachiyomi.presentation.core.i18n.stringResource

/** An engine that doesn't work: why, what helps, and the way to another engine. */
@Composable
internal fun EngineFailureContent(
    failure: TranslationEngineFailure,
    onRetry: () -> Unit,
    onExternalAction: (TranslationSessionExternalAction) -> Unit,
    compact: Boolean,
) {
    SessionMessage(failure.message(), compact)
    EngineTroubleActions(
        help = failure.problem.help.label,
        onHelp = { failure.help(onExternalAction, onRetry) },
        onExternalAction = onExternalAction,
    )
}

/** The [help] for an engine that doesn't translate, beside the way to another engine. */
@Composable
internal fun EngineTroubleActions(
    help: StringResource,
    onHelp: () -> Unit,
    onExternalAction: (TranslationSessionExternalAction) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s, Alignment.End),
    ) {
        ChangeEngineAction(onExternalAction)
        Button(label = stringResource(help), onClick = onHelp)
    }
}

@Composable
internal fun ChangeEngineAction(onExternalAction: (TranslationSessionExternalAction) -> Unit) {
    Button(
        label = stringResource(MR.strings.translation_change_engine),
        onClick = { onExternalAction(TranslationSessionExternalAction.ChooseEngine) },
        style = ButtonStyle.Text,
    )
}
