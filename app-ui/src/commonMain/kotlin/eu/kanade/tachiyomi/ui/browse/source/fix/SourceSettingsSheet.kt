package eu.kanade.tachiyomi.ui.browse.source.fix

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.sync.client.setting.scope.SettingsArea
import app.katari.sync.ui.choice.AreaSyncMark
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.core.util.ifSourcesLoaded
import eu.kanade.tachiyomi.source.visualName
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourceEditText
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferenceFailureMessages
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferenceHost
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferenceNode
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferenceRow
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferenceSection
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourceTextField
import eu.kanade.tachiyomi.ui.browse.source.preferences.sourceFailureMessage
import tachiyomi.domain.source.service.SourceFix
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The settings [fix] names, over the screen whose source needs them. Text is typed into the sheet and saved by its
 * button, which then repeats what failed ([onSaved]); the other settings change at once, as on the source's own page,
 * which [onOpenAll] opens. That page opens by itself when the source doesn't show one of the named settings.
 */
@Composable
internal fun SourceSettingsSheet(
    fix: SourceFix.Settings,
    onDismissRequest: () -> Unit,
    onOpenAll: () -> Unit,
    onSaved: () -> Unit,
) {
    if (!ifSourcesLoaded()) return
    val context = currentPlatformContext()
    val graph = LocalAppUiGraph.current
    val host = remember(fix.sourceId) { graph.sourcePreferenceHosts.open(fix.sourceId, context) }
    DisposableEffect(host) {
        onDispose { host?.release() }
    }
    if (host == null) {
        LaunchedEffect(Unit) { onDismissRequest() }
        return
    }
    val showsAll = remember(host) {
        val shown = host.sections().flatMap { it.nodes }.mapNotNull { it.key }
        shown.containsAll(fix.preferenceKeys)
    }
    if (!showsAll) {
        LaunchedEffect(Unit) { onOpenAll() }
        return
    }
    SourceSettingsForm(
        host = host,
        sourceName = graph.sourceManager.getDisplayInfo(fix.sourceId).visualName(),
        fix = fix,
        onDismissRequest = onDismissRequest,
        onOpenAll = onOpenAll,
        onSaved = onSaved,
    )
}

@Composable
private fun SourceSettingsForm(
    host: SourcePreferenceHost,
    sourceName: String,
    fix: SourceFix.Settings,
    onDismissRequest: () -> Unit,
    onOpenAll: () -> Unit,
    onSaved: () -> Unit,
) {
    val revision by host.revision.collectAsState()
    val sections = remember(host, revision) { host.sections().withOnly(fix.preferenceKeys) }
    // Read here rather than in the rows, so what was typed outlives a row scrolled out of the list
    val drafts = sections.flatMap { it.nodes }.filterIsInstance<SourcePreferenceNode.Text>()
        .associate { node -> node.key to key(node.key) { rememberTextDraft(node) } }
    val lastDraft = drafts.values.lastOrNull()
    val lastSetting = sections.lastOrNull()?.nodes?.lastOrNull()
    // Every one is saved, whichever fail
    val saveDrafts = { drafts.values.map(SourceTextDraft::save).all { it } }
    val saveAndRetry = {
        if (saveDrafts()) onSaved()
    }

    val header = @Composable {
        SheetHeader(
            title = sourceName,
            subtitle = stringResource(MR.strings.source_settings),
            titleSuffix = { AreaSyncMark(SettingsArea.EXTENSION_SETTINGS, TextRole.SheetTitle) },
        )
    }
    val actions = @Composable {
        SheetActions(
            confirm = DialogAction(
                label = stringResource(MR.strings.source_settings_save_and_retry),
                onClick = saveAndRetry,
            ),
            neutral = DialogAction(
                label = stringResource(MR.strings.source_settings_all),
                onClick = {
                    // The page shows the settings as stored, so what was typed here would be lost
                    if (saveDrafts()) onOpenAll()
                },
            ),
        )
    }
    // A phone on its side has room for little more than one field above its keyboard
    val scrollsWhole = currentWindowLayout().isShort

    Sheet(onDismissRequest = onDismissRequest) {
        SourcePreferenceFailureMessages(fix.sourceId, host)
        Column {
            if (!scrollsWhole) header()
            RowList(Modifier.weight(1f, fill = false)) {
                if (scrollsWhole) item { header() }
                fix.message?.let { item { RowGroupNote(it) } }
                sections.forEachIndexed { index, section ->
                    item {
                        Column {
                            if (index > 0) RowGroupGap()
                            // Tells apart settings of the same name; a single group is told by the message
                            section.title?.takeIf { sections.size > 1 }?.let { RowGroupHeader(it) }
                            RowGroup(
                                section.nodes.map { node ->
                                    {
                                        when (val draft = drafts[node.key]) {
                                            null -> SourcePreferenceRow(node)
                                            else -> TextDraftRow(
                                                draft = draft,
                                                isLast = draft === lastDraft,
                                                onDone = saveAndRetry.takeIf { node === lastSetting },
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
                if (scrollsWhole) item { actions() }
            }
            if (!scrollsWhole) actions()
        }
    }
}

private fun List<SourcePreferenceSection>.withOnly(keys: List<String>): List<SourcePreferenceSection> =
    map { section -> section.copy(nodes = section.nodes.filter { it.key in keys }) }.filter { it.nodes.isNotEmpty() }

/** What is typed for one of the source's text settings, until the sheet's button saves it. */
private class SourceTextDraft(
    val node: SourcePreferenceNode.Text,
    val editText: SourceEditText,
    val state: TextFieldState,
    stored: MutableState<String>,
    failure: MutableState<Exception?>,
) {
    /** What the setting holds, which is read again after a save, as a failure elsewhere keeps the sheet open. */
    var stored by stored
        private set

    /** What the source's code failed on the text with when it was last saved. */
    var failure by failure
        private set

    /** False when the source's code failed on the text. */
    fun save(): Boolean {
        val text = state.text.toString()
        failure = if (text == stored) null else node.enter(text)
        // Not the text itself, as the source may have refused it or stored another
        if (failure == null) stored = node.editText().text
        return failure == null
    }
}

@Composable
private fun rememberTextDraft(node: SourcePreferenceNode.Text): SourceTextDraft {
    val editText = remember { node.editText() }
    val stored = remember { mutableStateOf(editText.text) }
    val failure = remember { mutableStateOf<Exception?>(null) }
    return SourceTextDraft(node, editText, rememberTextFieldState(editText.text), stored, failure)
}

/** [onDone] is set where nothing is left to fill in after this field, so that its Done key does what the button does. */
@Composable
private fun TextDraftRow(draft: SourceTextDraft, isLast: Boolean, onDone: (() -> Unit)?) {
    val (node, editText) = draft.node to draft.editText
    // Sources often show the stored value as the summary, which the field already says, or hides
    val explanation = node.dialogMessage ?: node.summary?.takeUnless {
        if (editText.input.secret) draft.stored.isNotEmpty() && draft.stored in it else it == draft.stored
    }
    ControlRow(supportingText = explanation) {
        SourceTextField(
            state = draft.state,
            input = editText.input,
            modifier = Modifier.fillMaxWidth(),
            label = node.title,
            hint = editText.hint,
            enabled = node.enabled,
            error = sourceFailureMessage(draft.failure),
            singleLineImeAction = if (isLast) ImeAction.Done else ImeAction.Next,
            onDone = onDone,
        )
    }
}
