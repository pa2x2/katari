package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ChromeReaderMode
import app.katari.icons.materialsymbols.rounded.AccountCircle
import app.katari.icons.materialsymbols.rounded.AutoAwesome
import app.katari.icons.materialsymbols.rounded.CloudSync
import app.katari.icons.materialsymbols.rounded.Code
import app.katari.icons.materialsymbols.rounded.CollectionsBookmark
import app.katari.icons.materialsymbols.rounded.DocumentScanner
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Explore
import app.katari.icons.materialsymbols.rounded.Hd
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.Notifications
import app.katari.icons.materialsymbols.rounded.Palette
import app.katari.icons.materialsymbols.rounded.PlayCircle
import app.katari.icons.materialsymbols.rounded.RecordVoiceOver
import app.katari.icons.materialsymbols.rounded.Security
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.rounded.Storage
import app.katari.icons.materialsymbols.rounded.Translate
import app.katari.icons.materialsymbols.rounded.Update
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.field.SearchField
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.RowListHeader
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.ui.page.SyncScreen
import app.katari.sync.ui.status.SyncRow
import app.katari.ui.di.AppUiGraph
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.LocalSettingsHighlights
import eu.kanade.presentation.more.settings.SettingsHighlight
import eu.kanade.presentation.more.settings.screen.about.AboutScreen
import eu.kanade.presentation.more.settings.screen.about.versionText
import eu.kanade.presentation.more.settings.screen.data.automatic.rememberAutomaticBackupsAttention
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.presentation.util.Screen
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import cafe.adriel.voyager.core.screen.Screen as VoyagerScreen

class SettingsMainScreen : Screen() {

    @Composable
    override fun Content() {
        SettingsMainList(twoPane = false)
    }
}

/**
 * What is typed in the field heading the settings list, held by Settings around both of its layouts, so folding or
 * resizing between one pane and two keeps the search and its results.
 */
internal val LocalSettingsSearchQuery = staticCompositionLocalOf<MutableState<String>> {
    error("The settings list is shown only inside Settings")
}

/**
 * The list of settings pages in four named groups under a search field: the screen in one pane, and the start pane
 * beside the open page in two. While something is typed, the groups give way to the matching settings.
 */
@Composable
internal fun SettingsMainList(twoPane: Boolean) {
    val navigator = LocalNavigator.currentOrThrow
    val backPress = LocalBackPress.currentOrThrow
    val focusManager = LocalFocusManager.current
    val query = LocalSettingsSearchQuery.current
    val highlights = LocalSettingsHighlights.current
    val graph = LocalAppUiGraph.current
    val groups = remember(graph) {
        itemGroups()
            .map { group -> group.copy(items = group.items.filter { it.isOffered(graph) }) }
            .filter { it.items.isNotEmpty() }
    }
    // In two panes the list sits on a container of its own, setting it apart from the page it opens beside it.
    val container = if (twoPane) SurfaceContainer.Lowest else SurfaceContainer.Surface
    val selectedItem = if (twoPane) groups.selectedBy(navigator.items.first()) else null
    // Held above the search, so clearing a search brings the groups back where they were left
    val groupsState = rememberLazyListState()
    LaunchedEffect(Unit) {
        // Once, as the list opens beside a page: to the page's group, header and all; every group lays out its header,
        // its rows and a gap
        val groupIndex = selectedItem?.let { item -> groups.indexOfFirst { item in it.items } } ?: return@LaunchedEffect
        groupsState.animateScrollToItem(groups.take(groupIndex).sumOf { it.items.size + 2 })
    }

    Scaffold(
        topBar = {
            AppBar(
                title = stringResource(MR.strings.label_settings),
                navigateUp = backPress::invoke,
            )
        },
        container = container,
        content = { contentPadding ->
            Column(Modifier.padding(top = contentPadding.calculateTopPadding())) {
                RowListHeader {
                    SearchField(
                        query = query.value,
                        onQueryChange = { query.value = it },
                        placeholder = stringResource(MR.strings.action_search_settings),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s),
                        searchShortcut = true,
                    )
                }
                val listPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding())
                val searching by remember(query) { derivedStateOf { query.value.isNotEmpty() } }
                if (searching) {
                    SettingsSearchResults(
                        searchKey = { query.value },
                        contentPadding = listPadding,
                        onItemClick = { result ->
                            focusManager.clearFocus()
                            result.row?.let { row -> highlights.request(SettingsHighlight(result.route, row)) }
                            navigator.navigate(result.route, twoPane)
                        },
                    )
                } else {
                    SettingsGroups(
                        groups = groups,
                        selectedItem = selectedItem,
                        state = groupsState,
                        contentPadding = listPadding,
                        onItemClick = { item -> navigator.navigate(item.screen, twoPane) },
                    )
                }
            }
        },
    )
}

@Composable
private fun SettingsGroups(
    groups: List<ItemGroup>,
    selectedItem: Item?,
    state: LazyListState,
    contentPadding: PaddingValues,
    onItemClick: (Item) -> Unit,
) {
    RowList(
        state = state,
        contentPadding = contentPadding,
    ) {
        groups.forEachIndexed { groupIndex, group ->
            item(key = "header-$groupIndex") {
                RowGroupHeader(text = stringResource(group.titleRes))
            }
            rowGroupItems(
                items = group.items,
                selected = { item -> item == selectedItem },
            ) { item ->
                val onClick = { onItemClick(item) }
                item.row?.invoke(onClick) ?: run {
                    val subtitle = item.formatSubtitle()
                    TextPreferenceWidget(
                        title = stringResource(item.titleRes),
                        subtitle = subtitle?.text,
                        subtitleTone = subtitle?.tone ?: ContentTone.Inherit,
                        icon = item.icon,
                        opensPage = true,
                        onPreferenceClick = onClick,
                    )
                }
            }
            item(key = "gap-$groupIndex") {
                RowGroupGap()
            }
        }
    }
}

/** The row of the page open beside the list, the readers' settings standing for a viewer's own. */
private fun List<ItemGroup>.selectedBy(openPage: VoyagerScreen): Item? = asSequence()
    .flatMap { it.items }
    .firstOrNull { item ->
        item.screen::class == openPage::class ||
            (item.screen is SettingsReaderScreen && openPage is AppEntryViewerSettingsScreenProjection)
    }

private fun Navigator.navigate(screen: VoyagerScreen, twoPane: Boolean) {
    if (twoPane) replaceAll(screen) else push(screen)
}

/** The page two panes open beside the list when no page was asked for: the list's first, so the list opens at its top. */
internal fun firstSettingsPage(graph: AppUiGraph): VoyagerScreen =
    itemGroups().asSequence().flatMap { it.items }.first { it.isOffered(graph) }.screen

/** The pages the settings list offers, with what it says about them. */
internal fun listedSettingsPages(graph: AppUiGraph): List<ListedSettingsPage> =
    itemGroups().flatMap { it.items }
        .filter { it.isOffered(graph) }
        .map { ListedSettingsPage(it.titleRes, it.subtitleRes, it.screen) }

internal data class ListedSettingsPage(
    val titleRes: StringResource,
    val summaryRes: StringResource?,
    val screen: VoyagerScreen,
)

private data class ItemGroup(val titleRes: StringResource, val items: List<Item>)

private data class Item(
    val titleRes: StringResource,
    val subtitleRes: StringResource? = null,
    /** The subtitle, in a tone while the page needs looking into, such as a failed backup on Data and storage's. */
    val formatSubtitle: @Composable () -> TonedSpan? = { subtitleRes?.let { TonedSpan(stringResource(it)) } },
    val icon: ImageVector,
    val screen: VoyagerScreen,
    /** The whole row, for a page whose row is shared with another list, as Sync's is with More's. */
    val row: (@Composable (onClick: () -> Unit) -> Unit)? = null,
) {
    fun isOffered(graph: AppUiGraph): Boolean = (screen as? SearchableSettings)?.isOffered(graph) != false
}

private fun itemGroups() = listOf(
    ItemGroup(
        MR.strings.settings_group_reading_watching,
        listOf(
            Item(
                titleRes = MR.strings.pref_category_readers,
                subtitleRes = MR.strings.pref_reader_summary,
                icon = MaterialSymbols.AutoMirroredRounded.ChromeReaderMode,
                screen = SettingsReaderScreen(),
            ),
            Item(
                titleRes = MR.strings.pref_category_players,
                subtitleRes = MR.strings.pref_player_summary,
                icon = MaterialSymbols.Rounded.PlayCircle,
                screen = SettingsPlayerScreen(),
            ),
            Item(
                titleRes = MR.strings.translation_title,
                subtitleRes = MR.strings.translation_settings_summary,
                icon = MaterialSymbols.Rounded.Translate,
                screen = SettingsTranslationScreen(),
            ),
            Item(
                titleRes = MR.strings.tts_title,
                subtitleRes = MR.strings.tts_settings_summary,
                icon = MaterialSymbols.Rounded.RecordVoiceOver,
                screen = SettingsTtsScreen(),
            ),
            Item(
                titleRes = MR.strings.text_recognition_title,
                subtitleRes = MR.strings.text_recognition_settings_summary,
                icon = MaterialSymbols.Rounded.DocumentScanner,
                screen = SettingsTextRecognitionScreen(),
            ),
            Item(
                titleRes = MR.strings.image_enhancement_title,
                subtitleRes = MR.strings.image_enhancement_settings_summary,
                icon = MaterialSymbols.Rounded.AutoAwesome,
                screen = SettingsImageEnhancementScreen(),
            ),
            Item(
                titleRes = MR.strings.video_enhancement_title,
                subtitleRes = MR.strings.video_enhancement_settings_summary,
                icon = MaterialSymbols.Rounded.Hd,
                screen = SettingsVideoEnhancementScreen(),
            ),
        ),
    ),
    ItemGroup(
        MR.strings.settings_group_library_sources,
        listOf(
            Item(
                titleRes = MR.strings.label_library,
                subtitleRes = MR.strings.pref_library_summary_unified,
                icon = MaterialSymbols.Rounded.CollectionsBookmark,
                screen = SettingsLibraryScreen(),
            ),
            Item(
                titleRes = MR.strings.library_updates,
                subtitleRes = MR.strings.pref_library_updates_summary,
                icon = MaterialSymbols.Rounded.Update,
                screen = SettingsLibraryUpdatesScreen(),
            ),
            Item(
                titleRes = MR.strings.downloads,
                subtitleRes = MR.strings.pref_downloads_summary,
                icon = MaterialSymbols.Rounded.Download,
                screen = SettingsDownloadScreen(),
            ),
            Item(
                titleRes = MR.strings.browse,
                subtitleRes = MR.strings.pref_browse_summary,
                icon = MaterialSymbols.Rounded.Explore,
                screen = SettingsBrowseScreen(),
            ),
        ),
    ),
    ItemGroup(
        MR.strings.settings_group_your_data,
        listOf(
            Item(
                titleRes = MR.strings.label_data_storage,
                subtitleRes = MR.strings.pref_backup_summary,
                formatSubtitle = {
                    rememberAutomaticBackupsAttention() ?: TonedSpan(stringResource(MR.strings.pref_backup_summary))
                },
                icon = MaterialSymbols.Rounded.Storage,
                screen = SettingsDataScreen(),
            ),
            Item(
                titleRes = MR.strings.sync_title,
                icon = MaterialSymbols.Rounded.CloudSync,
                screen = SyncScreen(),
                row = { onClick -> SyncRow(onClick = onClick) },
            ),
            Item(
                titleRes = MR.strings.profiles_title,
                subtitleRes = MR.strings.profiles_manage,
                icon = MaterialSymbols.Rounded.AccountCircle,
                screen = SettingsProfilesScreen(),
            ),
            Item(
                titleRes = MR.strings.pref_category_security,
                subtitleRes = platformPresentation.securitySettingsSummary,
                icon = MaterialSymbols.Rounded.Security,
                screen = SettingsSecurityScreen(),
            ),
        ),
    ),
    ItemGroup(
        MR.strings.settings_group_app,
        listOfNotNull(
            Item(
                titleRes = MR.strings.pref_category_general,
                subtitleRes = MR.strings.pref_general_summary,
                icon = MaterialSymbols.Rounded.Settings,
                screen = SettingsGeneralScreen(),
            ),
            Item(
                titleRes = MR.strings.pref_category_appearance,
                subtitleRes = MR.strings.pref_appearance_layout_summary,
                icon = MaterialSymbols.Rounded.Palette,
                screen = SettingsAppearanceScreen(),
            ),
            platformPresentation.touchpadSettings?.let { entry ->
                Item(
                    titleRes = entry.title,
                    subtitleRes = entry.summary,
                    icon = entry.icon,
                    screen = SettingsTouchpadScreen(),
                )
            },
            Item(
                titleRes = MR.strings.pref_category_notifications,
                subtitleRes = MR.strings.pref_notifications_summary,
                icon = MaterialSymbols.Rounded.Notifications,
                screen = SettingsNotificationsScreen(),
            ),
            Item(
                titleRes = MR.strings.pref_category_advanced,
                subtitleRes = MR.strings.pref_advanced_logs_network_summary,
                icon = MaterialSymbols.Rounded.Code,
                screen = SettingsAdvancedScreen(),
            ),
            Item(
                titleRes = MR.strings.pref_category_about,
                formatSubtitle = {
                    TonedSpan(
                        "${stringResource(MR.strings.app_name)} ${LocalAppUiGraph.current.appBuild.versionText()}",
                    )
                },
                icon = MaterialSymbols.Rounded.Info,
                screen = AboutScreen(),
            ),
        ),
    ),
)
