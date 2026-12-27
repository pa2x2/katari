package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CloudSync
import app.katari.icons.materialsymbols.rounded.Tune
import app.katari.presentation.kit.button.InlineIconButton
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.SegmentedButtons
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.LocalSettingMarks
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.SettingMarks
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.SliderRow
import app.katari.presentation.kit.list.ThemeChoiceRow
import app.katari.presentation.kit.list.TitleChoiceMark
import app.katari.presentation.kit.list.ToggleRow
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarTitle
import app.katari.presentation.kit.sheet.OverlayDrawerHeader
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.surface.OverlayPanel
import app.katari.presentation.kit.surface.OverlayPanelTitle
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.Preference

private const val LONG_TITLE = "Source languages, pinned and hidden sources"

/** Every place that shows a setting's mark after its title, with a title that leaves the mark no room beside it. */
internal val SettingMarkStories = listOf(
    specimens(
        "setting-marks",
        "Setting marks",
        "ControlRow",
        "ThemeChoiceRow",
        "SheetHeader",
        "OverlayDrawerHeader",
        "OverlayPanelTitle",
        "TitleChoiceMark",
    ) {
        CompositionLocalProvider(LocalSettingMarks provides SampleMarks) {
            Specimen("Rows and a group's header", bleeds = true) {
                RowGroupHeader("Skip an entry when…", setting = SampleSetting)
                RowGroup {
                    row { SettingsRow("Home screen tabs", subtitle = "Library, Updates", setting = SampleSetting) }
                    row { SettingsRow(LONG_TITLE, opensPage = true, onClick = {}, setting = SampleSetting) }
                    row { ToggleRow("Incognito mode", true, {}, setting = SampleSetting) }
                    row { SliderRow("Page gap", 2, 0..5, {}, setting = SampleSetting) }
                    row {
                        ControlRow(title = "Light or dark", setting = SampleSetting) {
                            SegmentedButtons(listOf("System", "Light", "Dark"), "System", {}, { it })
                        }
                    }
                    row {
                        ThemeChoiceRow(
                            AppTheme.entries.filter { it.titleRes != null },
                            AppTheme.DEFAULT,
                            false,
                            {},
                            title = "Colours",
                            setting = SampleSetting,
                        )
                    }
                }
            }
            Specimen("Choices for one title", bleeds = true) {
                SheetHeader("Updates", titleSuffix = { TitleChoiceMark("Updates", TextRole.SheetTitle) })
                ChipsRow(title = "Quality", titleSuffix = { TitleChoiceMark("Quality", TextRole.GroupLabel) }) {
                    listOf("Auto", "1080p", "720p").forEach { FilterChip(it, selected = it == "Auto", onClick = {}) }
                }
            }
            Specimen("App bar, sheet, drawer and panel titles, short and long", bleeds = true) {
                listOf("Sources to search", LONG_TITLE).forEach { title ->
                    AppBar(titleContent = { AppBarTitle(title, setting = SampleSetting) }, navigateUp = {})
                    SheetHeader(title, setting = SampleSetting)
                    OverlayDrawerHeader(title, MaterialSymbols.Rounded.Tune, "Close", {}, setting = SampleSetting)
                    OverlayPanel {
                        OverlayPanelTitle(
                            title,
                            MaterialSymbols.Rounded.Tune,
                            Modifier.padding(KatariTheme.spacing.m),
                            setting = SampleSetting,
                        ) {
                            Text("Press and hold a tool, then drop it where you want it.", role = TextRole.Supporting)
                        }
                    }
                }
            }
        }
    },
)

private val SampleSetting: Preference<*> = UiPreferences(InMemoryPreferenceStore()).themeMode

private object SampleMarks : SettingMarks {
    override fun hasMark(setting: Preference<*>) = true

    @Composable
    override fun Mark(
        setting: Preference<*>,
        title: String,
        role: TextRole,
        open: Boolean,
        onOpenChange: (Boolean) -> Unit,
    ) = InlineIconButton(
        imageVector = MaterialSymbols.Rounded.CloudSync,
        contentDescription = "Synced",
        role = role,
        onClick = { onOpenChange(true) },
        tone = ContentTone.Secondary,
    )

    @Composable
    override fun TitleChoiceMark(
        setting: Preference<*>?,
        title: String,
        role: TextRole,
        open: Boolean,
        onOpenChange: (Boolean) -> Unit,
    ) = Mark(SampleSetting, title, role, open, onOpenChange)
}
