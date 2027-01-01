package app.katari.starrequest

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Star
import app.katari.presentation.kit.mascot.PonSpeech
import app.katari.ui.di.LocalAppUiGraph
import tachiyomi.core.common.Constants
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The [StarRequest] as Pon says it, while it is due. */
@Composable
internal fun starRequestSpeech(): PonSpeech? {
    val request = LocalAppUiGraph.current.starRequest
    val due by request.isDue.collectAsState()
    if (!due) return null
    val uriHandler = LocalUriHandler.current
    val text = stringResource(MR.strings.star_request)
    val action = stringResource(MR.strings.action_star_on_github)
    return remember(request, uriHandler, text, action) {
        PonSpeech(
            text = text,
            action = action,
            icon = MaterialSymbols.Rounded.Star,
            onAction = {
                uriHandler.openUri(Constants.URL_REPOSITORY)
                request.answer()
            },
            onClose = request::answer,
        )
    }
}
