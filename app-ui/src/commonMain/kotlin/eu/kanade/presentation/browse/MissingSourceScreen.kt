package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.ProblemContent
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import eu.kanade.tachiyomi.source.sourceNotInstalledName
import tachiyomi.domain.source.model.SourceDisplayInfo
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun MissingSourceScreen(
    source: SourceDisplayInfo,
    navigateUp: () -> Unit,
) {
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = source.name,
                navigateUp = navigateUp,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        ProblemContent(
            message = stringResource(MR.strings.source_not_installed, source.sourceNotInstalledName()),
            actions = emptyList(),
            modifier = Modifier.padding(paddingValues),
        )
    }
}
