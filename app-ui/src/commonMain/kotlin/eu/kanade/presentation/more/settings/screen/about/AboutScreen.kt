package eu.kanade.presentation.more.settings.screen.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.core.platform.currentPlatformContext
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Public
import app.katari.icons.simpleicons.Github
import app.katari.icons.simpleicons.SimpleIcons
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.rememberDateTimeFormatter
import kotlinx.coroutines.launch
import tachiyomi.core.common.Constants
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

class AboutScreen : Screen() {

    @Composable
    override fun Content() {
        val context = currentPlatformContext()
        val graph = LocalAppUiGraph.current
        val appBuild = graph.appBuild
        val deviceDiagnostics = graph.deviceDiagnostics
        val uriHandler = LocalUriHandler.current
        val handleBack = LocalBackPress.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val buildDateTimeFormat = rememberDateTimeFormatter()

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.pref_category_about),
                    navigateUp = if (handleBack != null) handleBack::invoke else null,
                )
            },
        ) { contentPadding ->
            val versionRows = buildList<@Composable () -> Unit> {
                add {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.version),
                        subtitle = appBuild.versionText(buildDateTimeFormat),
                        onPreferenceClick = {
                            scope.launch {
                                val deviceInfo = deviceDiagnostics.debugInfo(context)
                                graph.textClipboard.copy("Debug information", deviceInfo)
                            }
                        },
                    )
                }
                addAll(graph.appUpdateSettings.aboutRows())
            }
            val linkRows = buildList<@Composable () -> Unit> {
                appBuild.releaseNotesUrl?.let { releaseNotesUrl ->
                    add {
                        TextPreferenceWidget(
                            title = stringResource(MR.strings.whats_new),
                            onPreferenceClick = { uriHandler.openUri(releaseNotesUrl) },
                        )
                    }
                }
                add {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.action_star_on_github),
                        onPreferenceClick = { uriHandler.openUri(Constants.URL_REPOSITORY) },
                    )
                }
                add {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.licenses),
                        opensPage = true,
                        onPreferenceClick = { navigator.push(OpenSourceLicensesScreen()) },
                    )
                }
            }
            RowList(
                contentPadding = contentPadding,
            ) {
                item {
                    LogoHeader(nightly = appBuild.isNightly)
                }

                rowGroupItems(versionRows) { it() }
                item { RowGroupGap() }
                rowGroupItems(linkRows) { it() }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = KatariTheme.spacing.s),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        LinkIcon(
                            label = stringResource(MR.strings.website),
                            icon = MaterialSymbols.Rounded.Public,
                            url = Constants.URL_WEBSITE,
                        )
                        LinkIcon(
                            label = "Katari",
                            icon = SimpleIcons.Github,
                            url = Constants.URL_REPOSITORY,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkIcon(label: String, icon: ImageVector, url: String) {
    val uriHandler = LocalUriHandler.current
    IconButton(
        icon = icon,
        contentDescription = label,
        onClick = { uriHandler.openUri(url) },
        modifier = Modifier.padding(KatariTheme.spacing.xs),
        tone = ContentTone.Primary,
    )
}
