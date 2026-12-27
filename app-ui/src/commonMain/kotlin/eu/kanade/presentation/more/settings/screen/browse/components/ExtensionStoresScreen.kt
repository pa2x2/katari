package eu.kanade.presentation.more.settings.screen.browse.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.domain.extension.model.ExtensionStore
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarTitle
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.sync.client.part.DataGroup
import app.katari.sync.ui.choice.DataSyncMark
import eu.kanade.presentation.category.components.CategoryFloatingActionButton
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoreScreenState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ExtensionStoresScreen(
    state: ExtensionStoreScreenState.Success,
    onClickCreate: () -> Unit,
    onCopy: (ExtensionStore) -> Unit,
    onOpenWebsite: (ExtensionStore) -> Unit,
    onOpenDiscord: (ExtensionStore) -> Unit,
    onClickDelete: (ExtensionStore) -> Unit,
    onClickRefresh: () -> Unit,
    navigateUp: () -> Unit,
) {
    val lazyListState = rememberLazyListState()
    Scaffold(
        topBar = {
            AppBar(
                navigateUp = navigateUp,
                titleContent = {
                    AppBarTitle(
                        title = stringResource(MR.strings.extensionStores),
                        titleSuffix = { DataSyncMark(DataGroup.EXTENSION_REPOSITORIES, TextRole.ScreenTitle) },
                    )
                },
                actions = {
                    IconButton(
                        icon = MaterialSymbols.Rounded.Refresh,
                        contentDescription = stringResource(resource = MR.strings.action_refresh),
                        onClick = onClickRefresh,
                    )
                },
            )
        },
        floatingActionButton = {
            CategoryFloatingActionButton(
                lazyListState = lazyListState,
                onCreate = onClickCreate,
            )
        },
    ) { paddingValues ->
        if (state.isEmpty) {
            EmptyScreen(
                MR.strings.extensionStoresScreen_emptyLabel,
                modifier = Modifier.padding(paddingValues),
            )
            return@Scaffold
        }

        ExtensionStoresContent(
            repos = state.stores,
            lazyListState = lazyListState,
            paddingValues = paddingValues + PaddingValues(top = KatariTheme.spacing.s),
            onCopy = onCopy,
            onOpenWebsite = onOpenWebsite,
            onOpenDiscord = onOpenDiscord,
            onClickDelete = onClickDelete,
        )
    }
}
