package app.katari.entry.viewer.settings.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.shared.ReaderCapabilityId
import app.katari.entry.viewer.settings.shared.ReaderSettingsSection
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingId
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingsRegistry
import app.katari.entry.viewer.settings.ui.binding.clearEntryOverrides
import app.katari.entry.viewer.settings.ui.binding.rememberViewerSettingOverrides
import app.katari.entry.viewer.settings.ui.binding.viewerSettingsResetMessage
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Edit
import app.katari.icons.materialsymbols.rounded.RestartAlt
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupScope
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.sheet.ViewerSettingsPages
import app.katari.presentation.kit.sheet.ViewerSettingsPanel
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A reader's settings for [scope], the open entry, in a tab for each of [sections] that the reader fills in [content],
 * and for each section a shared setting belongs in. [settingBindings] are the reader's own settings the entry can keep
 * values of its own for: a row of one the entry has its own value for is marked, with a reset of its own, and the
 * panel's Reset drops every such value, the shared settings' included, so a reader cannot add settings without also
 * defining how they return to their defaults.
 *
 * Applicable shared settings are projected from [sharedSettingsRegistry] so a reader cannot omit them; each shows at
 * the end of its section, after the reader's own: [content] is given their rows to put last in the section's last row
 * group, so they share its card, and a section only they fill shows them on its own. [sharedSettingDetails] adds what the open entry shows with a shared
 * setting, and [snackbarHostState] shows messages about changes made in the panel, such as the Undo after Reset. It opens at [initialSection] when
 * given, and otherwise at the section shown last; [onSectionShown] hears each section it shows. A row ending the Controls
 * section's last card leads to arranging the reader's tools on its bars, which [onArrangeTools] starts. [menuItems] are
 * the reader's own items for the panel's menu, which close it as they are picked.
 */
@Composable
fun ReaderSettingsPanel(
    visible: Boolean,
    scope: String?,
    sharedSettingsRegistry: ReaderSharedSettingsRegistry,
    settingsSurfaceId: String,
    capabilities: Set<ReaderCapabilityId>,
    settingBindings: Collection<ViewerSettingBinding<*>>,
    sharedSettingBindings: Map<ReaderSharedSettingId, ViewerSettingBinding<Boolean>>,
    sections: Set<ReaderSettingsSection>,
    onDismissRequest: () -> Unit,
    onOpenDefaultSettings: () -> Unit,
    onArrangeTools: () -> Unit,
    /** Names everything this reader opens, whose tools the panel's row arranges, such as "For every manga". */
    arrangeToolsReach: String,
    initialSection: ReaderSettingsSection? = null,
    onSectionShown: ((ReaderSettingsSection) -> Unit)? = null,
    sharedSettingDetails: Map<ReaderSharedSettingId, ReaderSharedSettingDetails> = emptyMap(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    menuItems: @Composable (close: () -> Unit) -> Unit = {},
    content: @Composable ColumnScope.(section: ReaderSettingsSection, sharedRows: RowGroupScope.() -> Unit) -> Unit,
) {
    val sharedSettings = remember(sharedSettingsRegistry, capabilities, settingsSurfaceId) {
        sharedSettingsRegistry.settingsFor(capabilities, settingsSurfaceId)
    }
    val overridable = remember(settingBindings, sharedSettings, sharedSettingBindings) {
        settingBindings + sharedSettings.map { sharedSettingBindings.getValue(it.id) }
    }
    val tabs = ReaderSettingsSection.entries.filter { section ->
        section in sections || sharedSettings.any { it.section == section }
    }
    ViewerSettingsPanel(
        visible = visible,
        onDismissRequest = onDismissRequest,
        snackbarHostState = snackbarHostState,
        overrides = rememberViewerSettingOverrides(overridable),
    ) {
        val coroutineScope = rememberCoroutineScope()
        val resetMessage = viewerSettingsResetMessage(scope)
        val undoLabel = stringResource(MR.strings.action_undo)
        ViewerSettingsPages(
            scope = scope,
            tabs = tabs,
            tabTitle = { stringResource(it.title) },
            initialTab = initialSection,
            onTabShown = onSectionShown,
            menu = { close ->
                DropdownMenuItem(
                    label = stringResource(MR.strings.action_open_default_reader_settings),
                    onClick = {
                        close()
                        onOpenDefaultSettings()
                    },
                    icon = MaterialSymbols.Rounded.Settings,
                )
                menuItems(close)
                DropdownMenuItem(
                    label = stringResource(MR.strings.viewer_settings_reset),
                    onClick = {
                        close()
                        coroutineScope.launch {
                            val restore = clearEntryOverrides(overridable)
                            val picked = snackbarHostState.showSnackbar(
                                resetMessage,
                                actionLabel = undoLabel,
                                // An action would otherwise keep it up until dismissed
                                duration = SnackbarDuration.Long,
                            )
                            if (picked) restore()
                        }
                    },
                    icon = MaterialSymbols.Rounded.RestartAlt,
                )
            },
        ) { section ->
            val sharedRows: RowGroupScope.() -> Unit = {
                sharedSettings.filter { it.section == section }.forEach { setting ->
                    val details = sharedSettingDetails[setting.id]
                    row(key = setting.id) {
                        SharedReaderToggleRow(setting, sharedSettingBindings.getValue(setting.id), details?.summary)
                    }
                    details?.rows?.forEachIndexed { index, detailRow ->
                        row(key = setting.id to index, content = detailRow)
                    }
                }
                if (section == ReaderSettingsSection.Controls) {
                    row(key = ARRANGE_TOOLS_ROW_KEY) {
                        SettingsRow(
                            title = stringResource(MR.strings.viewer_tools_arrange),
                            subtitle = arrangeToolsReach,
                            icon = MaterialSymbols.Rounded.Edit,
                            onClick = onArrangeTools,
                        )
                    }
                }
            }
            if (section in sections) content(section, sharedRows) else RowGroup(content = sharedRows)
        }
    }
}

private val ReaderSettingsSection.title
    get() = when (this) {
        ReaderSettingsSection.Reading -> MR.strings.pref_category_reading
        ReaderSettingsSection.Appearance -> MR.strings.pref_category_appearance
        ReaderSettingsSection.Text -> MR.strings.pref_category_text
        ReaderSettingsSection.Translation -> MR.strings.translation_title
        ReaderSettingsSection.Controls -> MR.strings.controls
        ReaderSettingsSection.Screen -> MR.strings.viewer_settings_screen
    }

private const val ARRANGE_TOOLS_ROW_KEY = "arrange_tools"
