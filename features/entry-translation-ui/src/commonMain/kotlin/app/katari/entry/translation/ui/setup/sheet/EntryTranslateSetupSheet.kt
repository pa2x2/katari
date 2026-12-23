package app.katari.entry.translation.ui.setup.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.translate.EntryTranslatePlan
import app.katari.entry.interactions.translate.EntryTranslatePreparation
import app.katari.entry.interactions.translate.EntryTranslateRequirement
import app.katari.entry.translation.ui.setup.EntryTranslateSetupController
import app.katari.entry.translation.ui.setup.EntryTranslateSetupState
import app.katari.language.api.name.displayName
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.ui.state.modelDownloadProgress
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_cancel
import tachiyomi.i18n.chapter_translation_other_engine
import tachiyomi.i18n.chapter_translation_setup_resolved
import tachiyomi.i18n.chapter_translation_setup_title
import tachiyomi.i18n.chapter_translation_setup_uses
import tachiyomi.i18n.from_to
import tachiyomi.i18n.name_and_more
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Lists everything that blocks translating the chosen chapters, each with its fix, and what translation will use. What
 * needs it goes ahead when the person confirms once nothing is left.
 */
@Composable
internal fun EntryTranslateSetupSheet(state: EntryTranslateSetupState, controller: EntryTranslateSetupController) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { controller.refresh() }
    val context = currentPlatformContext()
    var pending by remember { mutableStateOf<PendingFix?>(null) }

    Sheet(onDismissRequest = controller::dismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetHeader(title = stringResource(MR.strings.chapter_translation_setup_title))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = KatariTheme.spacing.m),
                verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
            ) {
                val showTitles = state.shown.size > 1
                state.shown.forEach { (entries, preparation) ->
                    if (showTitles) RowGroupHeader(entriesTitle(entries))
                    PlanText(preparation.plan)
                    when (preparation) {
                        is EntryTranslatePreparation.Ready -> Text(
                            text = stringResource(MR.strings.chapter_translation_setup_resolved),
                            modifier = Modifier.padding(horizontal = KatariTheme.spacing.rowInset),
                            role = TextRole.Body,
                        )
                        is EntryTranslatePreparation.Blocked -> RequirementRows(
                            requirements = preparation.requirements,
                            underWay = state.underWay,
                            controller = controller,
                            onFix = { requirement, fix ->
                                when (fix) {
                                    is EntryTranslateFix.InDialog -> pending = PendingFix(entries, requirement, fix)
                                    is EntryTranslateFix.ChoosePipeline ->
                                        controller.openPipelineChoice(context, fix.language)
                                    is EntryTranslateFix.DownloadTranslationModels ->
                                        controller.downloadTranslationModels(requirement, fix.models)
                                    is EntryTranslateFix.OpenEngineSetup -> controller.openEngineSetup(fix.engine)
                                    EntryTranslateFix.TryAgain -> controller.refresh()
                                }
                            },
                        )
                    }
                }
            }
            SheetActions(
                confirm = DialogAction(
                    label = stringResource(state.purpose.confirmLabel),
                    onClick = controller::confirm,
                    enabled = state.ready != null,
                ),
                dismiss = DialogAction(stringResource(MR.strings.action_cancel), controller::dismiss),
            )
        }
    }

    pending?.let { fix -> EntryTranslateFixDialog(fix, controller, onDone = { pending = null }) }
}

@Composable
private fun entriesTitle(entries: List<Entry>): String {
    val others = entries.size - 1
    if (others == 0) return entries.first().title
    return pluralStringResource(MR.plurals.name_and_more, others, entries.first().title, others)
}

@Composable
private fun PlanText(plan: EntryTranslatePlan) {
    val source = plan.contentLanguage ?: return
    val target = plan.targetLanguage ?: return
    val languages = stringResource(MR.strings.from_to, source.displayName(), target.displayName())
    Text(
        text = plan.engine?.let { stringResource(MR.strings.chapter_translation_setup_uses, languages, it.engineName) }
            ?: languages,
        modifier = Modifier.padding(horizontal = KatariTheme.spacing.rowInset),
        role = TextRole.Body,
        tone = ContentTone.Secondary,
    )
}

/** What one entry's chapters still need, and the way to another engine where the one they'd use is in the way. */
@Composable
private fun RequirementRows(
    requirements: List<EntryTranslateRequirement>,
    underWay: Set<EntryTranslateRequirement>,
    controller: EntryTranslateSetupController,
    onFix: (EntryTranslateRequirement, EntryTranslateFix) -> Unit,
) {
    val engineProblem = requirements.firstOrNull { it.comesFromEngine }
    val otherEngines = remember(engineProblem) { controller.otherEngines }
    RowGroup {
        requirements.forEach { requirement ->
            row(key = requirement) {
                RequirementRow(
                    row = entryTranslateRequirementRow(requirement),
                    underWay = requirement in underWay,
                    controller = controller,
                    onFix = { onFix(requirement, it) },
                )
            }
        }
        if (engineProblem != null && otherEngines.isNotEmpty()) {
            row(key = "other-engine") {
                SettingsRow(
                    title = stringResource(MR.strings.chapter_translation_other_engine),
                    subtitle = otherEngines.joinToString(", "),
                    onClick = { onFix(engineProblem, EntryTranslateFix.ChooseEngine) },
                )
            }
        }
    }
}

/** Something missing as a row whose action is its fix, with the fix named at its end until it is under way. */
@Composable
private fun RequirementRow(
    row: EntryTranslateRequirementRow,
    underWay: Boolean,
    controller: EntryTranslateSetupController,
    onFix: (EntryTranslateFix) -> Unit,
) {
    val action = row.action
    val download = (action?.fix as? EntryTranslateFix.DownloadRecognitionModels)?.let {
        rememberDownload(it, controller)
    }
    val busy = underWay || download?.inProgress == true
    SettingsRow(
        title = row.title,
        subtitle = download?.text ?: row.subtitle,
        subtitleTone = if (download?.failed == true) ContentTone.Error else ContentTone.Inherit,
        showsProgress = download?.inProgress == true,
        trailing = when {
            busy -> {
                { LoadingIndicator(modifier = Modifier.size(KatariTheme.sizes.icon)) }
            }
            action != null -> {
                { Button(label = action.label, onClick = { onFix(action.fix) }, style = ButtonStyle.Tonal) }
            }
            else -> null
        },
        onClick = action?.takeIf { !busy }?.let { { onFix(it.fix) } },
    )
}

private class Download(val text: String?, val inProgress: Boolean, val failed: Boolean)

@Composable
private fun rememberDownload(
    fix: EntryTranslateFix.DownloadRecognitionModels,
    controller: EntryTranslateSetupController,
): Download {
    val states by remember(fix) { controller.observeModels(fix.models) }.collectAsState(initial = emptyList())
    return Download(
        text = modelDownloadProgress(fix.models, states),
        inProgress = states.any { it is ModelArtifactState.InProgress },
        failed = states.any { it is ModelArtifactState.Failed },
    )
}
