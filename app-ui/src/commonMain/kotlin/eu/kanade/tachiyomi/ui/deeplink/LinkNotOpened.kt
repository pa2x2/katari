package eu.kanade.tachiyomi.ui.deeplink

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.AccountCircle
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.rounded.TravelExplore
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemContent
import eu.kanade.presentation.util.rememberSourceErrorPresentation
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Why [source] couldn't open a link it recognises: it failed with [cause], or found nothing there when that is null. */
@Composable
internal fun LinkNotOpened(
    source: Source,
    cause: Throwable?,
    onRetry: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val errors = rememberSourceErrorPresentation(source.id, onSignedIn = onRetry)
    val signIn = cause?.let(errors.signIn)
    ProblemContent(
        message = cause?.let(errors::message) ?: stringResource(MR.strings.no_results_found),
        actions = listOfNotNull(
            signIn?.let {
                ProblemAction(
                    label = stringResource(MR.strings.action_sign_in),
                    icon = MaterialSymbols.Rounded.AccountCircle,
                    onClick = it,
                )
            },
            ProblemAction(
                label = stringResource(MR.strings.action_retry),
                icon = MaterialSymbols.Rounded.Refresh,
                onClick = onRetry,
            ),
            ProblemAction(
                label = stringResource(MR.strings.action_search_instead),
                icon = MaterialSymbols.Rounded.TravelExplore,
                onClick = onSearch,
            ),
        ),
        modifier = modifier,
    )
}
