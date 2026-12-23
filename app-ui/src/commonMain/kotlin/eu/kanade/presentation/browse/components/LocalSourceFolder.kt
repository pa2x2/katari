package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Help
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.ui.di.LocalAppUiGraph
import tachiyomi.core.common.Constants
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.io.LocalFolderContents

/** What Local source's folder holds, read again each time [loading] ends; null until it is first known. */
@Composable
fun rememberLocalFolderContents(loading: Boolean): LocalFolderContents? {
    val fileSystem = LocalAppUiGraph.current.localSourceFileSystem
    val contents by produceState<LocalFolderContents?>(null, loading) {
        if (!loading) value = withIOContext { fileSystem.getContents() }
    }
    return contents
}

/** Opens the website's page on how Local source's files have to be arranged. */
@Composable
fun localSourceGuide(): () -> Unit {
    val uriHandler = LocalUriHandler.current
    return { uriHandler.openUri("${Constants.URL_DOCS}local-source/") }
}

@Composable
fun localSourceGuideAction() = EmptyScreenAction(
    stringRes = MR.strings.local_source_help_guide,
    icon = MaterialSymbols.AutoMirroredRounded.Help,
    onClick = localSourceGuide(),
)

/** Stands in for Local source's list while its folder holds no series, and says where they go. */
@Composable
fun LocalFolderEmpty(modifier: Modifier = Modifier) {
    EmptyScreen(
        stringRes = MR.strings.local_source_empty,
        modifier = modifier,
        actions = listOf(localSourceGuideAction()),
    )
}

/** Tells that [count] files beside the series' folders aren't listed. */
@Composable
fun LooseLocalFilesNotice(count: Int) {
    NoticeCard(
        text = pluralStringResource(MR.plurals.local_source_loose_files, count = count, count),
        tone = NoticeTone.Info,
        actionLabel = stringResource(MR.strings.action_guide),
        onAction = localSourceGuide(),
    )
}
