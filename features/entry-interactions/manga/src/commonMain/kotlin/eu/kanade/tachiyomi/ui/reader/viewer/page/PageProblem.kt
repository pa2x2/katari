package eu.kanade.tachiyomi.ui.reader.viewer.page

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged
import app.katari.entry.interactions.runtime.usage.WaitsOnUser
import app.katari.entry.ui.source.SourceFixer
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Error
import app.katari.icons.materialsymbols.rounded.OpenInBrowser
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemCard
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.tachiyomi.ui.reader.loader.ReaderLoadException
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.readerFormattedMessage
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Why [page] failed to show, with what its source needs first, a retry and, when the page has a web address, a way to
 * open it in the browser.
 */
@Composable
internal fun PageProblem(
    page: ReaderPage,
    error: Throwable?,
    sourceFixer: SourceFixer?,
    onOpenInWebView: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // Only on screen: the pages a viewer keeps composed beside the one shown fail with it, but nobody waits on them
    var onScreen by remember { mutableStateOf(false) }
    if (onScreen) WaitsOnUser()
    ProblemCard(
        icon = MaterialSymbols.Rounded.Error,
        heading = stringResource(MR.strings.decode_image_error),
        message = error?.readerFormattedMessage.orEmpty(),
        actions = listOfNotNull(
            (error as? ReaderLoadException)?.fix?.let { sourceFixer?.action(it) },
            ProblemAction(
                stringResource(MR.strings.action_retry),
                { page.chapter.pageLoader?.retryPage(page) },
                MaterialSymbols.Rounded.Refresh,
            ),
            onOpenInWebView?.let {
                ProblemAction(
                    stringResource(MR.strings.action_open_in_web_view),
                    it,
                    MaterialSymbols.Rounded.OpenInBrowser,
                )
            },
        ),
        modifier = modifier
            .onVisibilityChanged(minFractionVisible = 0f) { onScreen = it }
            .padding(KatariTheme.spacing.xl),
    )
}
