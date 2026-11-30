package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.media.EntryPreviewOpenTargetResult
import app.katari.entry.interactions.media.EntryPreviewSize
import app.katari.entry.interactions.navigation.EntryOpenFeature
import app.katari.entry.interactions.navigation.EntryOpenOptions
import app.katari.entry.interactions.navigation.EntryOpenResult
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.layout.FramedContent
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.ui.di.LocalAppUiGraph
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.entry.components.preview.PreviewContent
import eu.kanade.presentation.entry.components.preview.PreviewSizeUi
import eu.kanade.tachiyomi.ui.entry.EntryViewModel
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpenMessages
import eu.kanade.tachiyomi.ui.entry.preview.EntryPreviewState
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun BrowseEntryPreviewSheet(
    entryId: Long,
    onLibraryAction: (Entry) -> Unit,
    onMergeAction: (Entry) -> Unit,
    onOpenEntry: (Long) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val context = currentPlatformContext()
    val graph = LocalAppUiGraph.current
    val scope = rememberCoroutineScope()
    val profileManager = remember { graph.profileManager }
    val entryOpenFeature = remember { graph.entryOpenFeature }
    val openMessages = rememberEntryOpenMessages()
    val activeProfile by profileManager.activeProfile.collectAsStateWithLifecycle()
    var previousProfileId by remember(entryId) { mutableStateOf(activeProfile?.id) }
    var hasRequestedPreview by rememberSaveable(entryId) { mutableStateOf(false) }
    val viewModel = assistedMetroViewModel<EntryViewModel, EntryViewModel.Factory>(
        key = "browse-entry-preview-$entryId",
    ) {
        create(context = context, entryId = entryId, isFromSource = true, bypassMerge = false)
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val previewConfig by viewModel.preview.config.collectAsStateWithLifecycle()
    val previewState by viewModel.preview.previewState.collectAsStateWithLifecycle()

    LaunchedEffect(activeProfile?.id) {
        val currentProfileId = activeProfile?.id
        val lastProfileId = previousProfileId
        previousProfileId = currentProfileId

        if (currentProfileId != null && lastProfileId != null && currentProfileId != lastProfileId) {
            viewModel.preview.setExpanded(false)
            onDismissRequest()
        }
    }

    LaunchedEffect(state, hasRequestedPreview, previewState.chapterId) {
        if (!hasRequestedPreview && state is EntryViewModel.State.Success && previewState.chapterId == null) {
            hasRequestedPreview = true
            viewModel.preview.setExpanded(true)
        }
    }

    Sheet(
        onDismissRequest = onDismissRequest,
        modifier = Modifier.fillMaxSize(),
    ) {
        when (val currentState = state) {
            EntryViewModel.State.Loading,
            EntryViewModel.State.Error,
            -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
            }
            is EntryViewModel.State.Success -> {
                BrowseEntryPreviewDialogContent(
                    title = currentState.entry.displayTitle,
                    state = currentState,
                    previewState = previewState,
                    previewSize = previewConfig.size.toPreviewSizeUi(),
                    snackbarHostState = viewModel.snackbarHostState,
                    onLibraryAction = onLibraryAction,
                    onMergeAction = onMergeAction,
                    onOpenEntry = {
                        onDismissRequest()
                        onOpenEntry(currentState.entry.id)
                    },
                    onRetry = viewModel.preview::retry,
                    onPageLoad = viewModel.preview::loadPage,
                    onPageClick = (
                        { _: Long, pageIndex: Int ->
                            val target = viewModel.preview.openTarget(pageIndex)
                            if (target is EntryPreviewOpenTargetResult.Available) {
                                scope.launch {
                                    val chapter = currentState.chapters.firstOrNull {
                                        it.chapter.id == target.childId
                                    }?.chapter ?: return@launch
                                    val result = openChapter(
                                        context,
                                        entryOpenFeature,
                                        currentState.entry,
                                        chapter,
                                        target.pageIndex,
                                    )
                                    openMessages.report(currentState.entry.type, result)
                                }
                            }
                        }
                        ).takeIf {
                        viewModel.preview.isOpenApplicable(currentState.entry.type)
                    },
                )
            }
        }
    }
}

@Composable
private fun BrowseEntryPreviewDialogContent(
    title: String,
    state: EntryViewModel.State.Success,
    previewState: EntryPreviewState,
    previewSize: PreviewSizeUi,
    snackbarHostState: SnackbarHostState,
    onLibraryAction: (Entry) -> Unit,
    onMergeAction: (Entry) -> Unit,
    onOpenEntry: () -> Unit,
    onRetry: () -> Unit,
    onPageLoad: (Int) -> Unit,
    onPageClick: ((Long, Int) -> Unit)?,
) {
    val displayedPreviewState = if (
        previewState.chapterId == null && previewState.pages.isEmpty() && state.isRefreshingData
    ) {
        previewState.copy(
            isLoading = true,
            error = null,
        )
    } else {
        previewState
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        container = SurfaceContainer.High,
        snackbarHostState = snackbarHostState,
        topBar = { SheetHeader(title = title) },
        bottomBar = {
            BrowseEntryPreviewBottomBar(
                favorite = state.entry.favorite,
                onOpenEntry = onOpenEntry,
                onLibraryAction = { onLibraryAction(state.entry) },
                onMergeAction = { onMergeAction(state.entry) }.takeUnless { state.isPartOfMerge },
            )
        },
    ) { contentPadding ->
        FramedContent(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = KatariTheme.spacing.contentInset, vertical = KatariTheme.spacing.s),
            ) {
                PreviewContent(
                    state = displayedPreviewState,
                    size = previewSize,
                    onRetry = onRetry,
                    onPageLoad = onPageLoad,
                    onPageClick = onPageClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = maxHeight)
                        .verticalScroll(rememberScrollState()),
                    centerStates = true,
                    loadingContent = {
                        PreviewLoadingContent()
                    },
                )
            }
        }
    }
}

@Composable
private fun BoxScope.PreviewLoadingContent() {
    Column(
        modifier = Modifier.align(Alignment.Center),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
    ) {
        LoadingIndicator()
        Text(
            text = stringResource(MR.strings.transition_pages_loading),
            role = TextRole.Body,
        )
    }
}

private fun openChapter(
    context: PlatformContext,
    entryOpenFeature: EntryOpenFeature,
    entry: Entry,
    chapter: EntryChapter,
    pageIndex: Int? = null,
): EntryOpenResult = entryOpenFeature.open(
    context = context,
    entry = entry,
    chapter = chapter,
    options = EntryOpenOptions(pageIndex = pageIndex),
)

private fun EntryPreviewSize.toPreviewSizeUi(): PreviewSizeUi {
    return when (this) {
        EntryPreviewSize.SMALL -> PreviewSizeUi.SMALL
        EntryPreviewSize.MEDIUM -> PreviewSizeUi.MEDIUM
        EntryPreviewSize.LARGE -> PreviewSizeUi.LARGE
        EntryPreviewSize.EXTRA_LARGE -> PreviewSizeUi.EXTRA_LARGE
    }
}
