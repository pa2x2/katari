package app.katari.sourcemigration.config

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.util.fastForEachIndexed
import app.katari.entry.interactions.migration.EntryMigrationOption
import app.katari.entry.interactions.migration.EntryMigrationSubject
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ArrowForward
import app.katari.icons.materialsymbols.rounded.Deselect
import app.katari.icons.materialsymbols.rounded.Extension
import app.katari.icons.materialsymbols.rounded.Keep
import app.katari.icons.materialsymbols.rounded.SelectAll
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.FloatingActionButton
import app.katari.presentation.kit.button.shouldExpandFAB
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.focus.firstKeyLandsHere
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.AppBarTitle
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.sourcemigration.config.MigrationConfigViewModel.SelectionConfig
import app.katari.sourcemigration.config.components.MigrationConfigSourceRow
import app.katari.sourcemigration.list.MigrationListScreen
import app.katari.sourcemigration.review.SourceMigrationReviewScreen
import app.katari.sourcemigration.session.model.SourceMigrationDiscoveryDepth
import app.katari.sourcemigration.session.model.SourceMigrationGroupSelection
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.domain.source.language.sourceLanguageKey
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.browse.migration.search.MigrateSearchScreen
import eu.kanade.tachiyomi.ui.main.destination.openBrowse
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

class MigrationConfigScreen private constructor(
    private val subjects: Collection<EntryMigrationSubject>,
    private val sessionGroups: List<SourceMigrationGroupSelection>?,
    private val originSourceId: Long?,
) : Screen() {

    constructor(subjects: Collection<EntryMigrationSubject>) : this(subjects, null, null)

    constructor(subject: EntryMigrationSubject) : this(listOf(subject), null, null)

    constructor(groups: List<SourceMigrationGroupSelection>, originSourceId: Long) :
        this(emptyList(), groups, originSourceId)

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow

        val isSourceSession = sessionGroups != null && originSourceId != null
        val viewModel = assistedMetroViewModel<MigrationConfigViewModel, MigrationConfigViewModel.Factory> {
            create(
                subjects = subjects,
                sessionGroups = sessionGroups.orEmpty(),
                excludedSourceId = originSourceId,
                persistSourceSelection = !isSourceSession,
            )
        }
        val state by viewModel.state.collectAsState()

        LaunchedEffect(state.createdSessionId) {
            state.createdSessionId?.let { sessionId ->
                navigator.popUntilRoot()
                navigator.push(SourceMigrationReviewScreen(sessionId))
            }
        }

        var migrationSheetOpen by rememberSaveable { mutableStateOf(false) }

        fun continueMigration(
            openSheet: Boolean,
            extraSearchQuery: String?,
            selectedOptions: Set<EntryMigrationOption> = emptySet(),
            initialDiscoveryDepth: SourceMigrationDiscoveryDepth = SourceMigrationDiscoveryDepth.STANDARD,
        ) {
            if (isSourceSession) {
                if (openSheet) {
                    migrationSheetOpen = true
                } else {
                    viewModel.startSession(
                        originSourceId = requireNotNull(originSourceId),
                        selectedOptions = selectedOptions,
                        initialDiscoveryDepth = initialDiscoveryDepth,
                    )
                }
                return
            }
            val subject = state.subjects.singleOrNull()
            if (subject == null && openSheet) {
                migrationSheetOpen = true
                return
            }
            val screen = if (subject == null) {
                MigrationListScreen(state.subjects, extraSearchQuery, selectedOptions)
            } else {
                MigrateSearchScreen(subject)
            }
            navigator.replace(screen)
        }

        if (state.isLoading) {
            LoadingScreen()
            return
        }

        val (selectedSources, availableSources) = state.sources.partition { it.isSelected }
        val showLanguage by remember(state) {
            derivedStateOf {
                state.sources.distinctBy { sourceLanguageKey(it.source.lang) }.size > 1
            }
        }

        val lazyListState = rememberLazyListState()
        Scaffold(
            topBar = {
                AppBar(
                    titleContent = {
                        AppBarTitle(
                            title = stringResource(MR.strings.migrationConfigScreen_title),
                            // A source's session starts from sources of its own and keeps none of the choice
                            setting = viewModel.sourcePreferences.migrationSources.takeUnless { isSourceSession },
                        )
                    },
                    navigateUp = navigator::pop,
                    actions = {
                        if (state.sources.isNotEmpty()) {
                            AppBarActions(
                                listOf(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.action_select_all),
                                        icon = MaterialSymbols.Rounded.SelectAll,
                                        onClick = { viewModel.toggleSelection(SelectionConfig.All) },
                                    ),
                                    AppBar.Action(
                                        title = stringResource(MR.strings.migrationConfigScreen_selectNoneLabel),
                                        icon = MaterialSymbols.Rounded.Deselect,
                                        onClick = { viewModel.toggleSelection(SelectionConfig.None) },
                                    ),
                                    AppBar.OverflowAction(
                                        title = stringResource(MR.strings.migrationConfigScreen_selectEnabledLabel),
                                        onClick = { viewModel.toggleSelection(SelectionConfig.Enabled) },
                                        icon = MaterialSymbols.Rounded.SelectAll,
                                    ),
                                    AppBar.OverflowAction(
                                        title = stringResource(MR.strings.migrationConfigScreen_selectPinnedLabel),
                                        onClick = { viewModel.toggleSelection(SelectionConfig.Pinned) },
                                        icon = MaterialSymbols.Rounded.Keep,
                                    ),
                                ),
                            )
                        }
                    },
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    label = stringResource(MR.strings.action_continue),
                    icon = MaterialSymbols.AutoMirroredRounded.ArrowForward,
                    onClick = {
                        viewModel.saveSources()
                        continueMigration(openSheet = true, extraSearchQuery = null)
                    },
                    expanded = lazyListState.shouldExpandFAB(),
                    visible = selectedSources.isNotEmpty(),
                )
            },
        ) { contentPadding ->
            val reorderableState = rememberReorderableLazyListState(lazyListState, contentPadding) { from, to ->
                val fromIndex = selectedSources.indexOfFirst { it.id == from.key }
                val toIndex = selectedSources.indexOfFirst { it.id == to.key }
                if (fromIndex == -1 || toIndex == -1) return@rememberReorderableLazyListState
                viewModel.orderSource(fromIndex, toIndex)
            }

            if (state.sources.isEmpty()) {
                NoSourceToSearch(
                    onOpenExtensions = { navigator.openBrowse(BrowseTab.Page.Extensions) },
                    modifier = Modifier.padding(contentPadding),
                )
                return@Scaffold
            }
            RowList(
                fastScroll = true,
                modifier = Modifier.fillMaxSize(),
                state = lazyListState,
                contentPadding = contentPadding,
            ) {
                if (selectedSources.isEmpty() && availableSources.isNotEmpty()) {
                    item("choose-note") {
                        RowGroupNote(stringResource(MR.strings.migrationConfigScreen_chooseNote))
                    }
                }
                listOf(selectedSources, availableSources).fastForEachIndexed { listIndex, sources ->
                    val selectedSourceList = listIndex == 0
                    if (sources.isEmpty()) return@fastForEachIndexed
                    val headerPrefix = if (selectedSourceList) "selected" else "available"
                    if (!selectedSourceList && selectedSources.isNotEmpty()) {
                        item("$headerPrefix-gap") { RowGroupGap() }
                    }
                    item("$headerPrefix-header") {
                        RowGroupHeader(
                            text = stringResource(
                                resource = if (selectedSourceList) {
                                    MR.strings.migrationConfigScreen_selectedHeader
                                } else {
                                    MR.strings.migrationConfigScreen_availableHeader
                                },
                            ),
                            modifier = itemMotion(),
                        )
                    }
                    itemsIndexed(
                        items = sources,
                        key = { _, item -> item.id },
                    ) { index, item ->
                        MigrationConfigSourceRow(
                            source = item,
                            position = RowGroupPosition.of(index, sources.size),
                            showLanguage = showLanguage,
                            reorder = ReorderPosition(index, sources.size) { to -> viewModel.orderSource(index, to) }
                                .takeIf { selectedSourceList && sources.size > 1 },
                            state = reorderableState,
                            key = if (selectedSourceList) item.id else "available-${item.id}",
                            onClick = { viewModel.toggleSelection(item.id) },
                        )
                    }
                }
            }
        }

        if (migrationSheetOpen) {
            MigrationConfigScreenSheet(
                preferences = viewModel.sourcePreferences,
                showSearchOptions = !isSourceSession,
                showInitialAdvancedSearchOption = isSourceSession,
                onDismissRequest = { migrationSheetOpen = false },
                onStartMigration = { extraSearchQuery, selectedOptions, initialDiscoveryDepth ->
                    migrationSheetOpen = false
                    continueMigration(
                        openSheet = false,
                        extraSearchQuery = extraSearchQuery,
                        selectedOptions = selectedOptions,
                        initialDiscoveryDepth = initialDiscoveryDepth,
                    )
                },
            )
        }
    }
}

@Composable
private fun NoSourceToSearch(onOpenExtensions: () -> Unit, modifier: Modifier = Modifier) {
    EmptyScreen(
        stringRes = MR.strings.migrationConfigScreen_noSource,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(MR.strings.migrationConfigScreen_noSourceNote),
            modifier = Modifier.padding(top = KatariTheme.spacing.s),
            role = TextRole.Supporting,
            textAlign = TextAlign.Center,
        )
        Button(
            label = stringResource(MR.strings.label_extensions),
            onClick = onOpenExtensions,
            modifier = Modifier.padding(top = KatariTheme.spacing.xl).firstKeyLandsHere(),
            icon = MaterialSymbols.Rounded.Extension,
        )
    }
}
