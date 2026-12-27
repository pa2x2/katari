package eu.kanade.tachiyomi.ui.browse.catalog.local

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import app.katari.presentation.kit.control.ConnectedToggleRow
import app.katari.presentation.kit.theme.KatariTheme
import kotlinx.coroutines.flow.flowOf
import tachiyomi.presentation.core.i18n.stringResource

/** What [titles] shows; null in the list of any source but Local source, and while the sync server has none. */
@Composable
internal fun rememberLocalTitlesShown(titles: LocalCatalogTitles?): State<LocalTitlesShown?> =
    remember(titles) { titles?.shown ?: flowOf(null) }.collectAsState(null)

@Composable
internal fun LocalTitlesShownToggles(shown: LocalTitlesShown, onShow: (LocalTitlesShown) -> Unit) {
    ConnectedToggleRow(
        options = LocalTitlesShown.entries,
        key = { it },
        selected = { it == shown },
        onClick = onShow,
        label = { stringResource(it.label) },
        contentPadding = PaddingValues(horizontal = KatariTheme.spacing.m),
    )
}
