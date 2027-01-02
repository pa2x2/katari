package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.entry.interactions.reader.settings.BookDocumentFirstLineIndent
import app.katari.entry.interactions.reader.settings.BookDocumentLetterSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentLineSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentMargins
import app.katari.entry.interactions.reader.settings.BookDocumentParagraphSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentReaderFont
import app.katari.entry.interactions.reader.settings.BookDocumentReaderProgressStyle
import app.katari.entry.interactions.reader.settings.BookDocumentReaderSettings
import app.katari.entry.interactions.reader.settings.BookDocumentReaderTheme
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.interactions.reader.settings.BookDocumentTextAlignment
import app.katari.entry.interactions.reader.settings.BookDocumentTextWeight
import app.katari.entry.interactions.reader.settings.BookDocumentWordSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentWriting
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.settings.PageTurn
import app.katari.entry.interactions.reader.settings.ReaderPageLayout
import app.katari.entry.interactions.reader.settings.presetNameRes
import app.katari.entry.interactions.reader.settings.systemNameRes
import app.katari.entry.viewer.chrome.ui.tap.DISABLED_TAP_ZONES
import app.katari.entry.viewer.chrome.ui.tap.readerTapInversionLabels
import app.katari.entry.viewer.chrome.ui.tap.readerTapZoneLabels
import app.katari.entry.viewer.settings.asProfilePreference
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.control.StepperKind
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.textrules.BookTextRulesScreen
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

class SettingsBookDocumentReaderScreen : AppEntryViewerSettingsScreenProjection() {
    override val surfaceId = BookDocumentReaderSettings.SURFACE_ID

    override fun newScreen() = SettingsBookDocumentReaderScreen()

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.book_reader

    @Composable
    override fun getSurfacePreferences(): List<Preference> {
        val graph = LocalAppUiGraph.current
        val provider = surfaceSettings() as BookDocumentReaderSettings
        val binder = graph.viewerSettingBinder
        val deviceControls = graph.viewerDeviceControls
        val readingMode = remember(provider, binder) { binder.bind(provider.readingModeSetting).asProfilePreference() }
        val pageLayout = remember(provider, binder) { binder.bind(provider.pageLayoutSetting).asProfilePreference() }
        val tapZones = remember(provider, binder) { binder.bind(provider.tapZonesSetting).asProfilePreference() }
        val tapZoneLayout by tapZones.collectAsState()
        val tapInversion =
            remember(provider, binder) { binder.bind(provider.tapInversionSetting).asProfilePreference() }
        val pageTurn = remember(provider, binder) { binder.bind(provider.pageTurnSetting).asProfilePreference() }
        val volumeKeys = remember(provider, binder) { binder.bind(provider.volumeKeysSetting).asProfilePreference() }
        val invertVolumeKeys =
            remember(provider, binder) { binder.bind(provider.invertVolumeKeysSetting).asProfilePreference() }
        val savedColors by provider.savedColors.collectAsState()
        val theme = remember(provider, binder) {
            binder.bind(provider.themeSetting).asProfilePreference()
        }
        val publisherStyles = remember(provider, binder) {
            binder.bind(provider.publisherStylesSetting).asProfilePreference()
        }
        val textSize = remember(provider, binder) {
            binder.bind(provider.textSizeSetting).asProfilePreference()
        }
        val fontLibrary = graph.bookDocumentReaderFontLibrary
        val importedFonts = remember(fontLibrary) {
            fontLibrary.importedFonts(graph.activeProfileProvider.activeProfileId)
        }
        val font = remember(provider, binder) {
            val binding = binder.bind(provider.fontSetting)
            // A restore doesn't bring imported font files back; such a choice falls back to Book.
            val chosen = binding.resolveProfile().profileValue
            if (chosen is BookDocumentReaderFont.Imported && chosen !in importedFonts) binding.resetProfileValue()
            binding.asProfilePreference()
        }
        val lineSpacing = remember(provider, binder) {
            binder.bind(provider.lineSpacingSetting).asProfilePreference()
        }
        val paragraphSpacing = remember(provider, binder) {
            binder.bind(provider.paragraphSpacingSetting).asProfilePreference()
        }
        val firstLineIndent = remember(provider, binder) {
            binder.bind(provider.firstLineIndentSetting).asProfilePreference()
        }
        val letterSpacing = remember(provider, binder) {
            binder.bind(provider.letterSpacingSetting).asProfilePreference()
        }
        val textWeight = remember(provider, binder) {
            binder.bind(provider.textWeightSetting).asProfilePreference()
        }
        val wordSpacing = remember(provider, binder) {
            binder.bind(provider.wordSpacingSetting).asProfilePreference()
        }
        val margins = remember(provider, binder) { binder.bind(provider.marginsSetting).asProfilePreference() }
        val textAlignment = remember(provider, binder) {
            binder.bind(provider.textAlignmentSetting).asProfilePreference()
        }
        val hyphenation = remember(provider, binder) {
            binder.bind(provider.hyphenationSetting).asProfilePreference()
        }
        val readings = remember(provider, binder) {
            binder.bind(provider.readingsSetting).asProfilePreference()
        }
        val writing = remember(provider, binder) {
            binder.bind(provider.writingSetting).asProfilePreference()
        }
        val keepScreenAlive = remember(provider, binder) {
            binder.bind(provider.keepScreenAliveSetting).asProfilePreference()
        }
        val showStatusBar = remember(provider, binder) {
            binder.bind(provider.showStatusBarSetting).asProfilePreference()
        }
        val showTimeAndBattery = remember(provider, binder) {
            binder.bind(provider.showTimeAndBatterySetting).asProfilePreference()
        }
        val showNavigationBar = remember(provider, binder) {
            binder.bind(provider.showNavigationBarSetting).asProfilePreference()
        }
        val showTextSelectionMenu = remember(provider, binder) {
            binder.bind(provider.showTextSelectionMenuSetting).asProfilePreference()
        }
        val showReadingProgress = remember(provider, binder) {
            binder.bind(provider.showReadingProgressSetting).asProfilePreference()
        }
        val readingProgressStyle = remember(provider, binder) {
            binder.bind(provider.readingProgressStyleSetting).asProfilePreference()
        }
        val chapterTransitionMode = remember(provider, binder) {
            binder.bind(provider.chapterTransitionModeSetting).asProfilePreference()
        }
        val readingProgressVisible by showReadingProgress.collectAsState()
        val navigator = LocalNavigator.currentOrThrow
        val textRules by provider.textRules.collectAsState()
        return listOf(
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_category_reading_mode),
                preferenceItems = listOf(
                    Preference.PreferenceItem.ListPreference(
                        preference = readingMode,
                        title = stringResource(MR.strings.pref_viewer_type),
                        entries = BookDocumentReadingMode.entries.associateWith { stringResource(it.stringRes) },
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = pageLayout,
                        title = stringResource(MR.strings.pref_reader_pages),
                        entries = ReaderPageLayout.entries.associateWith { stringResource(it.stringRes) },
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = tapZones,
                        title = stringResource(platformPresentation.pointer.pageZonesLabel),
                        entries = readerTapZoneLabels
                            .mapIndexed { index, label -> index to stringResource(label) }.toMap(),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = tapInversion,
                        title = stringResource(platformPresentation.pointer.invertPageZonesLabel),
                        entries = readerTapInversionLabels
                            .mapIndexed { index, label -> index to stringResource(label) }.toMap(),
                        visible = tapZoneLayout != DISABLED_TAP_ZONES,
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = pageTurn,
                        entries = PageTurn.entries.associateWith { stringResource(it.titleRes) },
                        title = stringResource(MR.strings.pref_page_turn),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        volumeKeys,
                        title = stringResource(MR.strings.pref_read_with_volume_keys),
                        visible = deviceControls.volumeKeys,
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        invertVolumeKeys,
                        title = stringResource(MR.strings.pref_read_with_volume_keys_inverted),
                        visible = deviceControls.volumeKeys,
                    ),
                ),
            ),

            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_category_appearance),
                preferenceItems = listOf(
                    Preference.PreferenceItem.ListPreference(
                        preference = theme,
                        entries = buildMap {
                            BookDocumentReaderTheme.presets.forEach {
                                put(it, stringResource(requireNotNull(it.presetNameRes)))
                            }
                            savedColors.forEachIndexed { index, colors ->
                                put(colors, stringResource(MR.strings.book_document_reader_theme_custom, index + 1))
                            }
                        },
                        title = stringResource(MR.strings.pref_category_theme),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = publisherStyles,
                        title = stringResource(MR.strings.book_document_reader_publisher_styles),
                        subtitle = stringResource(MR.strings.book_document_reader_publisher_styles_summary),
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_category_text),
                preferenceItems = listOf(
                    Preference.PreferenceItem.StepperPreference(
                        preference = textSize,
                        valueRange = BookDocumentReaderSettings.TEXT_SIZE_RANGE,
                        step = BookDocumentReaderSettings.TEXT_SIZE_STEP_PERCENT,
                        kind = StepperKind.TextSize,
                        valueFormatter = { "$it%" },
                        inputSuffix = "%",
                        decreaseContentDescription = stringResource(MR.strings.action_decrease_text_size),
                        increaseContentDescription = stringResource(MR.strings.action_increase_text_size),
                        editContentDescription = stringResource(MR.strings.action_edit_text_size),
                        title = stringResource(MR.strings.pref_book_document_reader_text_size),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = font,
                        entries = (BookDocumentReaderFont.system + importedFonts).associateWith {
                            when (it) {
                                is BookDocumentReaderFont.Imported -> it.displayName
                                else -> stringResource(requireNotNull(it.systemNameRes))
                            }
                        },
                        title = stringResource(MR.strings.font),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = textWeight,
                        entries = BookDocumentTextWeight.entries.associateWith { stringResource(it.stringRes) },
                        title = stringResource(MR.strings.pref_book_document_reader_text_weight),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = lineSpacing,
                        entries = BookDocumentLineSpacing.entries.associateWith { stringResource(it.stringRes) },
                        title = stringResource(MR.strings.pref_book_document_reader_line_spacing),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = paragraphSpacing,
                        entries = BookDocumentParagraphSpacing.entries.associateWith { stringResource(it.stringRes) },
                        title = stringResource(MR.strings.pref_book_document_reader_paragraph_spacing),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = firstLineIndent,
                        entries = BookDocumentFirstLineIndent.entries.associateWith { stringResource(it.stringRes) },
                        title = stringResource(MR.strings.pref_book_document_reader_first_line_indent),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = letterSpacing,
                        entries = BookDocumentLetterSpacing.entries.associateWith { stringResource(it.stringRes) },
                        title = stringResource(MR.strings.pref_book_document_reader_letter_spacing),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = wordSpacing,
                        entries = BookDocumentWordSpacing.entries.associateWith { stringResource(it.stringRes) },
                        title = stringResource(MR.strings.pref_book_document_reader_word_spacing),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = margins,
                        entries = BookDocumentMargins.entries.associateWith { stringResource(it.stringRes) },
                        title = stringResource(MR.strings.pref_book_document_reader_margins),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = textAlignment,
                        entries = BookDocumentTextAlignment.entries.associateWith { stringResource(it.stringRes) },
                        title = stringResource(MR.strings.pref_book_document_reader_text_alignment),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = writing,
                        entries = BookDocumentWriting.entries.associateWith { stringResource(it.stringRes) },
                        title = stringResource(MR.strings.pref_book_document_reader_writing),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = hyphenation,
                        title = stringResource(MR.strings.pref_book_document_reader_hyphenation),
                        subtitle = stringResource(MR.strings.pref_book_document_reader_hyphenation_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = readings,
                        title = stringResource(MR.strings.pref_book_document_reader_readings),
                        subtitle = stringResource(MR.strings.pref_book_document_reader_readings_summary),
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_behavior),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = keepScreenAlive,
                        title = stringResource(MR.strings.pref_book_document_reader_keep_screen_alive),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = chapterTransitionMode,
                        entries = ChapterTransitionMode.entries.associateWith { stringResource(it.titleRes) },
                        title = stringResource(MR.strings.pref_chapter_transition),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = showTextSelectionMenu,
                        title = stringResource(MR.strings.pref_book_document_reader_show_text_selection_menu),
                        visible = deviceControls.textSelectionToolbar,
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = showStatusBar,
                        title = stringResource(MR.strings.pref_reader_show_status_bar),
                        visible = deviceControls.systemBars,
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = showTimeAndBattery,
                        title = stringResource(MR.strings.pref_book_document_reader_show_time_and_battery),
                        subtitle = stringResource(
                            if (deviceControls.systemBars) {
                                MR.strings.pref_book_document_reader_show_time_and_battery_summary
                            } else {
                                MR.strings.pref_book_document_reader_show_time_and_battery_summary_without_status_bar
                            },
                        ),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = showNavigationBar,
                        title = stringResource(MR.strings.pref_reader_show_navigation_bar),
                        visible = deviceControls.systemBars,
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = showReadingProgress,
                        title = stringResource(MR.strings.pref_book_document_reader_show_reading_progress),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = readingProgressStyle,
                        entries = mapOf(
                            BookDocumentReaderProgressStyle.EDGE_FILL_RAIL to
                                stringResource(MR.strings.book_document_reader_progress_edge_fill_rail),
                            BookDocumentReaderProgressStyle.EDGE_POSITION_MARKER to
                                stringResource(MR.strings.book_document_reader_progress_edge_position_marker),
                            BookDocumentReaderProgressStyle.BOTTOM_HAIRLINE to
                                stringResource(MR.strings.book_document_reader_progress_bottom_hairline),
                            BookDocumentReaderProgressStyle.PERCENTAGE to
                                stringResource(MR.strings.percentage),
                        ),
                        title = stringResource(MR.strings.pref_book_document_reader_reading_progress_style),
                        visible = readingProgressVisible,
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.pref_book_text_rules),
                        subtitle = if (textRules.isEmpty()) {
                            stringResource(MR.strings.pref_book_text_rules_summary)
                        } else {
                            pluralStringResource(MR.plurals.book_text_rules_count, textRules.size, textRules.size)
                        },
                        storedPreference = provider.textRules,
                        opensPage = true,
                        onClick = { navigator.push(BookTextRulesScreen()) },
                    ),
                ),
            ),
        )
    }
}
