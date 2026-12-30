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
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.ui.state.formatModelArtifactSize
import app.katari.model.artifacts.ui.state.modelDownloadProgress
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
    onSetUp: () -> Unit,
    onOpenLanguages: () -> Unit,
    onFixTranslationIssue: (MangaPageTranslationIssue) -> Unit,
    onChangeEngine: () -> Unit,
    onToggleOverlay: () -> Unit,
    onToggleOriginal: () -> Unit,
    onDeleteStoredTranslation: () -> Unit,
    onSelectArea: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val blocker = (progress as? MangaReaderTextProgress.Blocked)?.blocker
    val models = (blocker as? MangaReaderTextBlocker.ModelsRequired)?.models.orEmpty()
    val modelStates by remember(models) { observeModels(models) }.collectAsState(initial = emptyList())
    val message = progressText(progress, modelStates)
    val needsSetup = blocker?.needsSetup == true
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
                    controls = if (needsSetup && modelStates.none { it is ModelArtifactState.InProgress }) {
                        {
                            Button(
                                label = stringResource(MR.strings.action_set_up),
                                onClick = onSetUp,
                                style = ButtonStyle.Text,
                            )
                        }
                    } else {
                        null
                    },
                )
            }
            OverlayToolRow(
                actions = toolActions(
                    selectArea = !needsSetup,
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
    modelStates: List<ModelArtifactState>,
): String? = when (progress) {
    MangaReaderTextProgress.Waiting -> stringResource(MR.strings.reader_text_waiting)
    MangaReaderTextProgress.Recognizing -> stringResource(MR.strings.recognizing_text)
    MangaReaderTextProgress.Translating -> stringResource(MR.strings.reader_text_translating)
    is MangaReaderTextProgress.TranslationUnavailable, MangaReaderTextProgress.Ready -> null
    MangaReaderTextProgress.NoText -> stringResource(MR.strings.text_recognition_no_text)
    is MangaReaderTextProgress.Failed -> stringResource(MR.strings.text_recognition_failed, progress.message.orEmpty())
    is MangaReaderTextProgress.Blocked -> when (val blocker = progress.blocker) {
        is MangaReaderTextBlocker.ModelsRequired -> modelDownloadProgress(blocker.models, modelStates)
            ?: stringResource(
                MR.strings.reader_text_models_required,
                formatModelArtifactSize(blocker.models.sumOf { it.sizeBytes }),
            )
        is MangaReaderTextBlocker.PlatformModelsRequired -> stringResource(blocker.description)
        is MangaReaderTextBlocker.PipelineChoiceRequired ->
            stringResource(MR.strings.text_recognition_pipeline_required, blocker.language.displayName())
        MangaReaderTextBlocker.LanguageRequired -> stringResource(MR.strings.text_recognition_language_required)
        is MangaReaderTextBlocker.UnsupportedLanguage ->
            stringResource(MR.strings.text_recognition_unsupported_language, blocker.language.displayName())
        is MangaReaderTextBlocker.Unavailable ->
            stringResource(MR.strings.text_recognition_unavailable, stringResource(blocker.reason))
    }
}
