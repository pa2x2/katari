package app.katari.entry.interactions.manga.reader.text.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import app.katari.core.platform.clipboard.TextClipboard
import app.katari.entry.interactions.manga.reader.text.interaction.MangaReaderTextInteraction
import app.katari.entry.interactions.manga.reader.text.session.MangaReaderTextBlocker
import app.katari.entry.interactions.manga.reader.text.session.MangaReaderTextState
import app.katari.entry.interactions.manga.reader.text.translation.MangaPageTranslationIssue
import app.katari.entry.interactions.manga.reader.text.translation.MangaReaderTranslateNewChapters
import app.katari.entry.interactions.manga.reader.text.ui.controls.MangaReaderTextControlsEdge
import app.katari.entry.interactions.manga.reader.text.ui.controls.MangaReaderTextControlsPlacement
import app.katari.entry.interactions.manga.reader.text.ui.controls.MangaReaderTextFloatingControls
import app.katari.entry.interactions.manga.reader.text.ui.controls.MangaReaderTextToolbar
import app.katari.language.api.name.displayName
import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.ui.approval.ModelArtifactDownloadApprovalDialog
import app.katari.presentation.kit.feedback.SnackbarHost
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.text.recognition.ui.approval.TextRecognitionPlatformModelsDialog
import app.katari.translation.ui.presentation.CoordinatedTranslationSessionHost
import app.katari.translation.ui.presentation.TranslationResultSpeechState
import app.katari.translation.ui.presentation.TranslationResultSpeechTarget
import app.katari.translation.ui.presentation.TranslationSessionExternalAction
import app.katari.translation.ui.presentation.language.translationEffectiveTargetSummary
import app.katari.translation.ui.session.TranslationSessionHostCoordinator
import eu.kanade.presentation.reader.appbars.ReaderMenuBounds
import kotlinx.coroutines.flow.Flow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Everything translate mode draws above the reader: its toolbar, area outlining, dialogs, and the translation. */
@Composable
internal fun MangaReaderTextLayer(
    state: MangaReaderTextState,
    menuVisible: Boolean,
    menuBounds: ReaderMenuBounds,
    translationCoordinator: TranslationSessionHostCoordinator,
    translateNewChapters: MangaReaderTranslateNewChapters,
    recognitionLanguages: List<LanguageTag>,
    areaResult: MangaReaderTextInteraction.AreaResult?,
    observeModels: (List<ModelArtifactDescriptor>) -> Flow<List<ModelArtifactState>>,
    onConsumeAreaResult: () -> Unit,
    onAreaSelected: (Rect) -> Unit,
    onApproveModels: (List<ModelArtifactDownloadApproval>) -> Unit,
    onApprovePlatformModels: (MangaReaderTextBlocker.PlatformModelsRequired) -> Unit,
    onChooseLanguage: (LanguageTag?) -> Unit,
    onChoosePipeline: (LanguageTag) -> Unit,
    onDismissTranslation: () -> Unit,
    translationSpeechState: TranslationResultSpeechState,
    onTranslationSpeechToggle: (TranslationResultSpeechTarget) -> Unit,
    onRetryTranslation: () -> Unit,
    onToggleOverlay: () -> Unit,
    onToggleOriginal: () -> Unit,
    onDeleteStoredTranslation: () -> Unit,
    openLink: (String) -> Unit,
    clipboard: TextClipboard,
    onClose: () -> Unit,
) {
    val messages = rememberScreenMessages()
    var selectingArea by remember { mutableStateOf(false) }
    var approving by remember { mutableStateOf<List<ModelArtifactDescriptor>?>(null) }
    var approvingPlatform by remember { mutableStateOf<MangaReaderTextBlocker.PlatformModelsRequired?>(null) }
    var choosingLanguage by remember { mutableStateOf(false) }
    var showingLanguages by remember { mutableStateOf(false) }
    var disclosing by remember { mutableStateOf<MangaPageTranslationIssue.DisclosureRequired?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val choices by translationCoordinator.languages.choices.collectAsState()
    val target = remember(choices) { translationCoordinator.languages.effectiveTarget(choices) }
    val translateNewChaptersChoice by translateNewChapters.choice.collectAsState()
    val translateDownloadsOffer by translateNewChapters.offer.collectAsState()
    var controlsPlacement by rememberSaveable(stateSaver = MangaReaderTextControlsPlacementSaver) {
        mutableStateOf(MangaReaderTextControlsPlacement())
    }
    var controlsBounds by remember { mutableStateOf<Rect?>(null) }
    val controlsShown = state.active && !selectingArea

    LaunchedEffect(translateNewChapters) {
        translateNewChapters.downloadSetToAlways.collect { messages.show(MR.strings.entry_download_set_for_translate) }
    }
    LaunchedEffect(areaResult) {
        if (areaResult == MangaReaderTextInteraction.AreaResult.NoText) {
            messages.show(MR.strings.reader_text_area_empty)
        }
        if (areaResult != null) onConsumeAreaResult()
    }
    LaunchedEffect(state.active) {
        if (!state.active) selectingArea = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (state.active && selectingArea) {
            MangaReaderAreaSelectionLayer(
                onAreaSelected = { area ->
                    selectingArea = false
                    onAreaSelected(area)
                },
                onCancel = { selectingArea = false },
            )
        } else if (controlsShown) {
            MangaReaderTextFloatingControls(
                placement = controlsPlacement,
                onPlacementChange = { controlsPlacement = it },
                menuVisible = menuVisible,
                menuBounds = menuBounds,
                progress = state.progress,
                onBoundsChange = { controlsBounds = it },
            ) { toolbarModifier ->
                MangaReaderTextToolbar(
                    progress = state.progress,
                    overlay = state.overlay,
                    showOriginal = state.showOriginal,
                    languages = state.storedSetup?.let { stored ->
                        stringResource(
                            MR.strings.reader_text_saved_languages,
                            stringResource(
                                MR.strings.from_to,
                                stored.route.sourceLanguage.displayName(),
                                stored.route.targetLanguage.displayName(),
                            ),
                        )
                    } ?: state.language?.let { language ->
                        target?.let {
                            stringResource(
                                MR.strings.from_to,
                                language.displayName(),
                                it.language.displayName(),
                            )
                        } ?: language.displayName()
                    },
                    stored = state.storedSetup != null,
                    observeModels = observeModels,
                    onDownloadModels = { approving = it },
                    onDownloadPlatformModels = { approvingPlatform = it },
                    onChooseLanguage = { choosingLanguage = true },
                    onOpenLanguages = { showingLanguages = true },
                    onChoosePipeline = onChoosePipeline,
                    onFixTranslationIssue = { issue ->
                        translationCoordinator.fixPageTranslation(
                            issue = issue,
                            askDisclosure = { disclosing = it },
                            retry = onRetryTranslation,
                        )
                    },
                    onChangeEngine = {
                        translationCoordinator.handleExternalAction(TranslationSessionExternalAction.ChooseEngine) {}
                    },
                    onToggleOverlay = onToggleOverlay,
                    onToggleOriginal = onToggleOriginal,
                    onDeleteStoredTranslation = onDeleteStoredTranslation,
                    onSelectArea = { selectingArea = true },
                    onClose = onClose,
                    modifier = toolbarModifier,
                )
            }
        }

        CoordinatedTranslationSessionHost(
            coordinator = translationCoordinator,
            openLink = openLink,
            clipboard = clipboard,
            modifier = Modifier.fillMaxSize(),
            onDismiss = onDismissTranslation,
            popupAvoids = controlsBounds.takeIf { controlsShown },
            speechState = translationSpeechState,
            onSpeechToggle = onTranslationSpeechToggle,
            snackbarHostState = snackbarHostState,
            onChooseSourceLanguage = { choosingLanguage = true },
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        )
    }

    approving?.let { models ->
        ModelArtifactDownloadApprovalDialog(
            artifacts = models,
            onApprove = { approvals ->
                approving = null
                onApproveModels(approvals)
            },
            onDismiss = { approving = null },
        )
    }
    approvingPlatform?.let { blocker ->
        TextRecognitionPlatformModelsDialog(
            description = blocker.description,
            approximateSizeBytes = blocker.approximateSizeBytes,
            onApprove = {
                approvingPlatform = null
                onApprovePlatformModels(blocker)
            },
            onDismiss = { approvingPlatform = null },
        )
    }
    disclosing?.let { issue ->
        MangaPageTranslationDisclosureDialog(
            issue = issue,
            onConfirm = {
                disclosing = null
                translationCoordinator.handleExternalAction(
                    TranslationSessionExternalAction.ConfirmProviderDisclosure(issue.engine, issue.disclosure),
                ) {}
            },
            onDismiss = { disclosing = null },
        )
    }
    if (showingLanguages) {
        MangaReaderTextLanguagesSheet(
            pageLanguage = mangaPageLanguageSummary(state),
            target = target?.let { translationEffectiveTargetSummary(it) },
            translateNewChapters = translateNewChaptersChoice,
            onChoosePageLanguage = {
                showingLanguages = false
                choosingLanguage = true
            },
            onChooseTarget = {
                showingLanguages = false
                translationCoordinator.handleExternalAction(TranslationSessionExternalAction.ChooseTargetLanguage) {}
            },
            onTranslateNewChaptersChange = translateNewChapters::setMode,
            onDismiss = { showingLanguages = false },
        )
    }
    translateDownloadsOffer?.let { offer ->
        MangaTranslateDownloadsOfferDialog(
            count = offer.chapters.size,
            onTranslate = translateNewChapters::acceptOffer,
            onDismiss = translateNewChapters::declineOffer,
        )
    }
    if (choosingLanguage) {
        val recentLanguages by translationCoordinator.recentLanguages.collectAsState()
        val languageBlocker = state.blocker as? MangaReaderTextBlocker.LanguageRequired
        MangaReaderTextLanguageSheet(
            languages = languageBlocker?.languages ?: recognitionLanguages,
            required = languageBlocker != null,
            selected = state.language.takeIf { state.languageKept },
            recentLanguages = recentLanguages,
            sourceLanguage = state.declaredLanguage,
            followsSource = !state.languageKept,
            onChoose = { language ->
                choosingLanguage = false
                onChooseLanguage(language)
            },
            onFollowSource = {
                choosingLanguage = false
                onChooseLanguage(null)
            },
            onDismiss = { choosingLanguage = false },
        )
    }
}

private val MangaReaderTextControlsPlacementSaver = listSaver<MangaReaderTextControlsPlacement, Any?>(
    save = { listOf(it.horizontal, it.vertical, it.docked?.name) },
    restore = { saved ->
        MangaReaderTextControlsPlacement(
            horizontal = saved[0] as Float,
            vertical = saved[1] as Float,
            docked = (saved[2] as String?)?.let(MangaReaderTextControlsEdge::valueOf),
        )
    },
)
