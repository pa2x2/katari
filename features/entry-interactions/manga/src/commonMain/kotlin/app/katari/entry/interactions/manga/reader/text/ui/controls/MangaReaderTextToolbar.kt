package app.katari.entry.interactions.manga.reader.text.ui.controls

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.interactions.manga.reader.text.session.MangaReaderTextBlocker
import app.katari.entry.interactions.manga.reader.text.session.MangaReaderTextProgress
import app.katari.entry.interactions.manga.reader.text.translation.MangaPageTranslationIssue
import app.katari.entry.interactions.manga.reader.text.ui.MangaReaderTextShortcuts
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.ArrowDropDown
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.InkSelection
import app.katari.icons.materialsymbols.rounded.Subtitles
import app.katari.icons.materialsymbols.rounded.Visibility
import app.katari.icons.materialsymbols.rounded.VisibilityOff
import app.katari.language.api.name.displayName
import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.ui.state.formatModelArtifactSize
import app.katari.model.artifacts.ui.state.modelArtifactFailureLabel
import app.katari.model.artifacts.ui.state.modelArtifactStateLabel
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.chip.AssistChip
import app.katari.presentation.kit.feedback.MessageRow
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.surface.OverlayPanel
import app.katari.presentation.kit.surface.OverlayToolRow
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.translation.ui.presentation.language.TranslationDirectionText
import kotlinx.coroutines.flow.Flow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Status and actions of translate mode, shown while it is active.
 *
 * [languages] names the page language and the target, and is null while the page language is unknown: the target alone
 * would read as the answer to the question which language the pages are in. While the pages on screen are [stored]
 * translations, it names the languages they were translated between and the stored translation can be deleted.
 */
@Composable
internal fun MangaReaderTextToolbar(
    progress: MangaReaderTextProgress,
    overlay: Boolean,
    showOriginal: Boolean,
    languages: String?,
    stored: Boolean,
    observeModels: (List<ModelArtifactDescriptor>) -> Flow<List<ModelArtifactState>>,
    onDownloadModels: (List<ModelArtifactDescriptor>) -> Unit,
    onDownloadPlatformModels: (MangaReaderTextBlocker.PlatformModelsRequired) -> Unit,
    onChooseLanguage: () -> Unit,
    onOpenLanguages: () -> Unit,
    onChoosePipeline: (LanguageTag) -> Unit,
    onFixTranslationIssue: (MangaPageTranslationIssue) -> Unit,
    onChangeEngine: () -> Unit,
    onToggleOverlay: () -> Unit,
    onToggleOriginal: () -> Unit,
    onDeleteStoredTranslation: () -> Unit,
    onSelectArea: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = progressText(progress, observeModels)
    val blockerFix = blockerFix(
        blocker = (progress as? MangaReaderTextProgress.Blocked)?.blocker,
        onDownloadModels = onDownloadModels,
        onDownloadPlatformModels = onDownloadPlatformModels,
        onChoosePipeline = onChoosePipeline,
        onChooseLanguage = onChooseLanguage,
    )
    OverlayPanel(modifier = modifier.widthIn(max = KatariTheme.sizes.readableWidth)) {
        Column(modifier = Modifier.width(IntrinsicSize.Max)) {
            if (message != null) {
                MessageRow(
                    message = { TranslationDirectionText(text = message) },
                    modifier = Modifier.fillMaxWidth(),
                    leading = {
                        if (progress.isWorking) {
                            LoadingIndicator(modifier = Modifier.size(KatariTheme.sizes.iconSmall))
                        }
                    },
                    controls = blockerFix?.action?.let { action ->
                        { Button(label = action.label, onClick = action.onClick, style = ButtonStyle.Text) }
                    },
                )
            }
            OverlayToolRow(
                actions = toolActions(
                    selectArea = blockerFix == null,
                    overlay = overlay,
                    showOriginal = showOriginal,
                    stored = stored,
                    onSelectArea = onSelectArea,
                    onToggleOverlay = onToggleOverlay,
                    onToggleOriginal = onToggleOriginal,
                    onDeleteStoredTranslation = onDeleteStoredTranslation,
                ),
                modifier = Modifier.fillMaxWidth(),
                end = {
                    IconButton(
                        icon = MaterialSymbols.Rounded.Close,
                        contentDescription = stringResource(MR.strings.action_close),
                        onClick = onClose,
                    )
                },
            ) {
                if (languages != null) {
                    AssistChip(onClick = onOpenLanguages, trailingIcon = MaterialSymbols.Rounded.ArrowDropDown) {
                        TranslationDirectionText(languages, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            (progress as? MangaReaderTextProgress.TranslationUnavailable)?.let {
                MangaPageTranslationIssueRow(
                    issue = it.issue,
                    onFix = onFixTranslationIssue,
                    onChangeEngine = onChangeEngine,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * A blocker the toolbar asks to clear before anything else, such as models to download, with the [action] that clears
 * it; null [action] while it clears by itself, such as platform models installing.
 */
private class BlockerFix(val action: BlockerAction?)

private class BlockerAction(val label: String, val onClick: () -> Unit)

/** How the toolbar has [blocker] cleared; null for no blocker, or one the toolbar offers no way past. */
@Composable
private fun blockerFix(
    blocker: MangaReaderTextBlocker?,
    onDownloadModels: (List<ModelArtifactDescriptor>) -> Unit,
    onDownloadPlatformModels: (MangaReaderTextBlocker.PlatformModelsRequired) -> Unit,
    onChoosePipeline: (LanguageTag) -> Unit,
    onChooseLanguage: () -> Unit,
): BlockerFix? = when (blocker) {
    is MangaReaderTextBlocker.ModelsRequired ->
        BlockerFix(BlockerAction(stringResource(MR.strings.action_download)) { onDownloadModels(blocker.models) })
    is MangaReaderTextBlocker.PlatformModelsRequired -> BlockerFix(
        if (blocker.installing) {
            null
        } else {
            BlockerAction(stringResource(MR.strings.action_download)) { onDownloadPlatformModels(blocker) }
        },
    )
    is MangaReaderTextBlocker.PipelineChoiceRequired -> BlockerFix(
        BlockerAction(stringResource(MR.strings.action_choose)) { onChoosePipeline(blocker.language) },
    )
    is MangaReaderTextBlocker.LanguageRequired ->
        BlockerFix(BlockerAction(stringResource(MR.strings.action_choose_language), onChooseLanguage))
    is MangaReaderTextBlocker.UnsupportedLanguage, is MangaReaderTextBlocker.Unavailable, null -> null
}

/**
 * The tools of translate mode, in the order they fold into ⋮ from the end when the languages need the room. Selecting
 * an area is offered unless the toolbar asks to clear a blocker first.
 */
@Composable
private fun toolActions(
    selectArea: Boolean,
    overlay: Boolean,
    showOriginal: Boolean,
    stored: Boolean,
    onSelectArea: () -> Unit,
    onToggleOverlay: () -> Unit,
    onToggleOriginal: () -> Unit,
    onDeleteStoredTranslation: () -> Unit,
): List<AppBar.AppBarAction> = buildList {
    if (selectArea) {
        add(
            AppBar.Action(
                title = stringResource(MR.strings.reader_text_select_area),
                icon = MaterialSymbols.Rounded.InkSelection,
                onClick = onSelectArea,
                shortcut = MangaReaderTextShortcuts.SelectArea(selecting = false),
            ),
        )
    }
    add(
        AppBar.Action(
            title = stringResource(MR.strings.pref_page_text_translation_overlay),
            icon = MaterialSymbols.Rounded.Subtitles,
            onClick = onToggleOverlay,
            checked = overlay,
        ),
    )
    if (overlay) {
        add(
            AppBar.Action(
                title = if (showOriginal) {
                    stringResource(MR.strings.reader_text_show_translations)
                } else {
                    stringResource(MR.strings.reader_text_show_original)
                },
                icon = if (showOriginal) MaterialSymbols.Rounded.Visibility else MaterialSymbols.Rounded.VisibilityOff,
                onClick = onToggleOriginal,
                shortcut = MangaReaderTextShortcuts.ToggleOriginal(showOriginal),
            ),
        )
    }
    if (stored) {
        add(
            AppBar.OverflowAction(
                title = stringResource(MR.strings.action_delete_translation),
                onClick = onDeleteStoredTranslation,
                icon = MaterialSymbols.Rounded.Delete,
            ),
        )
    }
}

/**
 * What the toolbar says about [progress]. Null once pages are ready, when the languages say everything a hint would,
 * and for a page translation problem, which gets a row of its own below.
 */
@Composable
private fun progressText(
    progress: MangaReaderTextProgress,
    observeModels: (List<ModelArtifactDescriptor>) -> Flow<List<ModelArtifactState>>,
): String? = when (progress) {
    MangaReaderTextProgress.Waiting -> stringResource(MR.strings.reader_text_waiting)
    MangaReaderTextProgress.Recognizing -> stringResource(MR.strings.recognizing_text)
    MangaReaderTextProgress.Translating -> stringResource(MR.strings.reader_text_translating)
    is MangaReaderTextProgress.TranslationUnavailable, MangaReaderTextProgress.Ready -> null
    MangaReaderTextProgress.NoText -> stringResource(MR.strings.reader_text_no_text)
    is MangaReaderTextProgress.Failed -> stringResource(MR.strings.reader_text_failed, progress.message.orEmpty())
    is MangaReaderTextProgress.Blocked -> when (val blocker = progress.blocker) {
        is MangaReaderTextBlocker.ModelsRequired -> modelsText(blocker.models, observeModels)
        is MangaReaderTextBlocker.PlatformModelsRequired -> if (blocker.installing) {
            stringResource(MR.strings.reader_text_platform_models_installing)
        } else {
            blocker.description
        }
        is MangaReaderTextBlocker.PipelineChoiceRequired ->
            stringResource(MR.strings.reader_text_pipeline_required, blocker.language.displayName())
        is MangaReaderTextBlocker.LanguageRequired -> stringResource(MR.strings.reader_text_language_required)
        is MangaReaderTextBlocker.UnsupportedLanguage ->
            stringResource(MR.strings.reader_text_unsupported_language, blocker.language.displayName())
        is MangaReaderTextBlocker.Unavailable -> stringResource(MR.strings.reader_text_unavailable, blocker.reason)
    }
}

/**
 * Download progress once approved models are downloading, waiting for a network or being prepared, otherwise what
 * they would take.
 */
@Composable
private fun modelsText(
    models: List<ModelArtifactDescriptor>,
    observeModels: (List<ModelArtifactDescriptor>) -> Flow<List<ModelArtifactState>>,
): String {
    val states by remember(models) { observeModels(models) }.collectAsState(initial = emptyList())
    states.filterIsInstance<ModelArtifactState.Failed>().firstOrNull()?.let {
        return modelArtifactFailureLabel(it.failure)
    }
    if (states.any { it is ModelArtifactState.Downloading }) {
        val total = models.sumOf { it.sizeBytes }
        val done = states.zip(models).sumOf { (state, model) ->
            when (state) {
                is ModelArtifactState.Downloading -> state.downloadedBytes
                ModelArtifactState.Preparing, is ModelArtifactState.Installed -> model.sizeBytes
                else -> 0L
            }
        }
        return stringResource(
            MR.strings.reader_text_models_downloading,
            formatModelArtifactSize(done),
            formatModelArtifactSize(total),
        )
    }
    val waiting = states.zip(models).firstOrNull { (state, _) -> state is ModelArtifactState.WaitingForNetwork }
    if (waiting != null) return modelArtifactStateLabel(waiting.second, waiting.first)
    if (ModelArtifactState.Preparing in states) return stringResource(MR.strings.reader_text_models_preparing)
    return stringResource(
        MR.strings.reader_text_models_required,
        formatModelArtifactSize(
            models.sumOf {
                it.sizeBytes
            },
        ),
    )
}
