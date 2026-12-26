package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.entry.ui.library.visualName
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Tune
import app.katari.library.update.planning.LibraryUpdateSettings
import app.katari.library.update.planning.LibraryUpdateSkipRule
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.control.Switch
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.components.BaseSourceItem
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.library.update.libraryUpdateRunSummaryText
import eu.kanade.presentation.library.update.sourcePauseStateText
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.libraryupdates.CategoryUpdateRulesScreen
import eu.kanade.presentation.more.settings.screen.libraryupdates.LibraryUpdateNextRunCard
import eu.kanade.presentation.more.settings.screen.libraryupdates.LibraryUpdatesSettingsViewModel
import eu.kanade.presentation.more.settings.screen.libraryupdates.libraryUpdateIntervalLabel
import eu.kanade.presentation.more.settings.screen.libraryupdates.libraryUpdateIntervals
import eu.kanade.presentation.more.settings.screen.libraryupdates.titleRes
import eu.kanade.tachiyomi.ui.library.update.report.LibraryUpdateReportScreen
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_CHARGING
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_NETWORK_NOT_METERED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_ONLY_ON_WIFI
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import androidx.compose.runtime.collectAsState as collectFlowAsState

/**
 * What library updates check and when. Every setting here belongs to the active profile.
 *
 * Categories, sources and types are switches that take their entries out of updates; the skip rules leave out entries
 * that probably have nothing new. The entry screen can override all of it for one entry.
 */
class SettingsLibraryUpdatesScreen : SearchableSettings() {

    @Composable
    @ReadOnlyComposable
    override fun getTitleRes() = MR.strings.library_updates

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow
        val graph = LocalAppUiGraph.current
        val libraryPreferences = graph.libraryPreferences
        val viewModel = metroViewModel<LibraryUpdatesSettingsViewModel>()
        val state by viewModel.state.collectFlowAsState()

        return listOfNotNull(
            Preference.PreferenceItem.TextPreference(
                title = stringResource(MR.strings.library_updates_last_update),
                subtitle = state.otherDeviceRun?.let { libraryUpdateRunSummaryText(it) }
                    ?: state.lastRun?.let { libraryUpdateRunSummaryText(it) }
                    ?: stringResource(MR.strings.library_updates_last_update_none),
                isProfileSpecific = true,
                opensPage = true,
                onClick = { navigator.push(LibraryUpdateReportScreen()) }
                    .takeIf { state.lastRun != null || state.otherDeviceRun != null },
            ),
            Preference.PreferenceItem.CustomPreference(
                title = stringResource(MR.strings.library_updates_next_automatic),
                isProfileSpecific = true,
                framed = false,
            ) {
                LibraryUpdateNextRunCard(nextRunAt = state.nextRunAt, preview = state.preview)
            },
            getScheduleGroup(viewModel, state, libraryPreferences),
            getCategoriesGroup(state, viewModel, onOpenCategory = { navigator.push(CategoryUpdateRulesScreen(it)) })
                .takeIf { state.hasUserCategories },
            // Built while hidden too, so their settings are known wherever these screens list them
            getSourcesGroup(state, viewModel, libraryPreferences),
            getTypesGroup(state, viewModel, libraryPreferences),
            getSkipRulesGroup(state, viewModel, libraryPreferences),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.library_updates_also),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = libraryPreferences.autoUpdateMetadata,
                        title = stringResource(MR.strings.pref_library_update_refresh_metadata),
                        subtitle = stringResource(MR.strings.pref_library_update_refresh_metadata_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = libraryPreferences.newShowUpdatesCount,
                        title = stringResource(MR.strings.pref_library_update_show_tab_badge),
                    ),
                ),
            ),
        )
    }

    @Composable
    private fun getScheduleGroup(
        viewModel: LibraryUpdatesSettingsViewModel,
        state: LibraryUpdatesSettingsViewModel.State,
        libraryPreferences: LibraryPreferences,
    ): Preference.PreferenceGroup {
        val interval by libraryPreferences.autoUpdateInterval.collectAsState()
        val schedulePeriod = LibraryUpdateSettings.schedulePeriodHours(interval, state.categories.map { it.rules })
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.library_updates_schedule),
            preferenceItems = listOfNotNull(
                Preference.PreferenceItem.ListPreference(
                    preference = libraryPreferences.autoUpdateInterval,
                    entries = mapOf(0 to stringResource(MR.strings.off)) + libraryUpdateIntervals(),
                    title = stringResource(MR.strings.pref_library_update_interval),
                    onValueChanged = {
                        viewModel.setInterval(it)
                        true
                    },
                ),
                Preference.PreferenceItem.MultiSelectListPreference(
                    preference = libraryPreferences.autoUpdateDeviceRestrictions,
                    entries = listOfNotNull(
                        (DEVICE_ONLY_ON_WIFI to stringResource(platformPresentation.wifiOnlyLabel))
                            .takeIf { viewModel.offersWifiOnly },
                        DEVICE_NETWORK_NOT_METERED to stringResource(MR.strings.network_not_metered),
                        DEVICE_CHARGING to stringResource(MR.strings.charging),
                    ).toMap(),
                    title = stringResource(MR.strings.pref_library_update_restriction),
                    subtitle = stringResource(MR.strings.restrictions),
                    onValueChanged = {
                        viewModel.rescheduleAfterDeviceConditionsChange()
                        true
                    },
                ).takeIf { schedulePeriod != null && viewModel.offersDeviceRestrictions },
            ),
        )
    }

    @Composable
    private fun getCategoriesGroup(
        state: LibraryUpdatesSettingsViewModel.State,
        viewModel: LibraryUpdatesSettingsViewModel,
        onOpenCategory: (Long) -> Unit,
    ): Preference.PreferenceGroup {
        var expanded by rememberSaveable { mutableStateOf(false) }
        val rows = if (expanded) state.categories else state.categories.take(COLLAPSED_ROWS)
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.categories),
            preferenceItems = rows.map { row ->
                val overrides = row.rules.overrides
                Preference.PreferenceItem.TextPreference(
                    title = row.category.visualName,
                    subtitle = buildList {
                        add(pluralStringResource(MR.plurals.library_updates_entries, row.entryCount, row.entryCount))
                        if (!row.rules.autoUpdate) {
                            add(stringResource(MR.strings.library_updates_not_checked))
                        } else if (overrides != null) {
                            overrides.intervalHours?.let { add(libraryUpdateIntervalLabel(it)) }
                            add(stringResource(MR.strings.library_updates_own_skip_rules))
                        }
                    }
                        .joinToString(" · "),
                    isProfileSpecific = true,
                    widget = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (overrides != null) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = KatariTheme.spacing.m),
                                    tone = ContentTone.Primary,
                                )
                            }
                            Switch(
                                checked = row.rules.autoUpdate,
                                onCheckedChange = { viewModel.setCategoryChecked(row.category.id, it) },
                            )
                        }
                    },
                    opensPage = true,
                    onClick = { onOpenCategory(row.category.id) },
                )
            } + listOfNotNull(
                showAllToggle(expanded, onToggle = { expanded = !expanded })
                    .takeIf { state.categories.size > COLLAPSED_ROWS },
            ),
        )
    }

    @Composable
    private fun getSourcesGroup(
        state: LibraryUpdatesSettingsViewModel.State,
        viewModel: LibraryUpdatesSettingsViewModel,
        libraryPreferences: LibraryPreferences,
    ): Preference.PreferenceGroup {
        var expanded by rememberSaveable { mutableStateOf(false) }
        val off = state.sources.count { !it.checked }
        val total = state.sources.size
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.label_sources),
            visible = state.sources.isNotEmpty(),
            storedPreference = libraryPreferences.updatePausedSources,
            preferenceItems = if (expanded) {
                state.sources.map { sourceSwitch(it, viewModel) } +
                    showAllToggle(expanded = true, onToggle = { expanded = false })
            } else {
                // Paused sources stay listed, so resuming one doesn't take a search through every source.
                listOf(
                    Preference.PreferenceItem.TextPreference(
                        title = if (off == 0) {
                            pluralStringResource(MR.plurals.library_updates_sources_all_checked, total, total)
                        } else {
                            pluralStringResource(MR.plurals.library_updates_sources_some_off, total, off, total)
                        },
                        subtitle = stringResource(MR.strings.library_updates_show_all),
                        isProfileSpecific = true,
                        onClick = { expanded = true },
                    ),
                ) + state.sources.filterNot { it.checked }.map { sourceSwitch(it, viewModel) }
            },
        )
    }

    @Composable
    private fun sourceSwitch(
        row: LibraryUpdatesSettingsViewModel.SourceRow,
        viewModel: LibraryUpdatesSettingsViewModel,
    ) = Preference.PreferenceItem.CustomPreference(title = row.source.visualName, isProfileSpecific = true) {
        BaseSourceItem(
            source = row.source,
            detail = listOfNotNull(
                pluralStringResource(MR.plurals.library_updates_entries, row.entryCount, row.entryCount),
                row.pausedUntil?.let { sourcePauseStateText(it) },
            ).joinToString(" · "),
            onClickItem = { viewModel.setSourceChecked(row.source.id, !row.checked) },
            action = { Switch(checked = row.checked, onCheckedChange = null) },
        )
    }

    @Composable
    private fun getTypesGroup(
        state: LibraryUpdatesSettingsViewModel.State,
        viewModel: LibraryUpdatesSettingsViewModel,
        libraryPreferences: LibraryPreferences,
    ): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.library_updates_types),
            visible = state.types.size > 1,
            storedPreference = libraryPreferences.updateExcludedEntryTypes,
            preferenceItems = state.types.map { row ->
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(row.type.entryTypePresentation().displayNameLabel),
                    subtitle = pluralStringResource(MR.plurals.library_updates_entries, row.entryCount, row.entryCount),
                    isProfileSpecific = true,
                    widget = { Switch(checked = row.checked, onCheckedChange = null) },
                    onClick = { viewModel.setTypeChecked(row.type, !row.checked) },
                )
            },
        )
    }

    @Composable
    private fun getSkipRulesGroup(
        state: LibraryUpdatesSettingsViewModel.State,
        viewModel: LibraryUpdatesSettingsViewModel,
        libraryPreferences: LibraryPreferences,
    ): Preference.PreferenceGroup {
        val values by libraryPreferences.updateSkipRules.collectAsState()
        val rules = LibraryPreferences.skipRulesOf(values)
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.library_updates_skip_when),
            storedPreference = libraryPreferences.updateSkipRules,
            preferenceItems = LibraryUpdateSkipRule.entries.map { rule ->
                val on = rule.isOn(rules)
                val hits = state.preview?.skipRuleHits?.get(rule)
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(rule.titleRes),
                    subtitle = hits?.let {
                        if (rule == LibraryUpdateSkipRule.OUTSIDE_RELEASE_PERIOD) {
                            pluralStringResource(MR.plurals.library_updates_defers, it, it)
                        } else {
                            pluralStringResource(MR.plurals.library_updates_entries, it, it)
                        }
                    },
                    isProfileSpecific = true,
                    widget = { Switch(checked = on, onCheckedChange = null) },
                    onClick = { viewModel.setSkipRule(rule, !on) },
                )
            },
        )
    }

    @Composable
    private fun showAllToggle(expanded: Boolean, onToggle: () -> Unit) = Preference.PreferenceItem.TextPreference(
        title = stringResource(
            if (expanded) MR.strings.action_show_fewer else MR.strings.library_updates_show_all,
        ),
        isProfileSpecific = true,
        onClick = onToggle,
    )
}

private const val COLLAPSED_ROWS = 5
