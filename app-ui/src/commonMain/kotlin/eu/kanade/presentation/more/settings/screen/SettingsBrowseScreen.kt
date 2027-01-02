package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.core.common.CustomPreferences
import app.katari.core.platform.currentPlatformContext
import app.katari.domain.extension.model.ContentWarning
import app.katari.entry.interactions.media.EntryPreviewSettings
import app.katari.entry.interactions.media.EntryPreviewSize
import app.katari.entry.interactions.media.EntryPreviewSourceRequirement
import app.katari.entry.interactions.settings.EntryInteractionPreferences
import app.katari.platform.presentation.platformPresentation
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.entry.components.label
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.presentation.more.settings.screen.browse.longpress.browseLongPressPrioritySummary
import eu.kanade.presentation.more.settings.screen.browse.singletitles.SingleTitlesScreen
import eu.kanade.presentation.more.settings.screen.browse.singletitles.labelRes
import eu.kanade.tachiyomi.source.entry.EntryContentRating
import kotlinx.collections.immutable.toImmutableMap
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import androidx.compose.runtime.collectAsState as collectFlowAsState

class SettingsBrowseScreen : SearchableSettings() {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.browse

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow
        val graph = LocalAppUiGraph.current

        val sourcePreferences = graph.sourcePreferences
        val customPreferences = graph.customPreferences
        val entryPreviewFeature = graph.entryPreviewFeature
        val getExtensionStoreCountAsFlow = graph.getExtensionStoreCountAsFlow

        val reposCount by getExtensionStoreCountAsFlow().collectFlowAsState(0)

        return listOf(
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.label_sources),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.hideInLibraryItems,
                        title = stringResource(MR.strings.pref_hide_in_library_items),
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.extensionStores),
                        subtitle = pluralStringResource(MR.plurals.num_repos, reposCount.toInt(), reposCount),
                        opensPage = true,
                        onClick = {
                            navigator.push(ExtensionStoresScreen())
                        },
                    ),
                ),
            ),
            getContentWarningsGroup(sourcePreferences),
            getBrowseBehaviorGroup(
                customPreferences = customPreferences,
                onOpenLongPressActions = { navigator.push(BrowseLongPressActionsScreen()) },
                onOpenSingleTitles = { navigator.push(SingleTitlesScreen()) },
            ),
            getPreviewGroup(
                settings = entryPreviewFeature.settings,
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_duplicate_detection),
                preferenceItems = listOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.pref_duplicate_detection),
                        subtitle = stringResource(MR.strings.pref_duplicate_detection_summary),
                        isProfileSpecific = true,
                        opensPage = true,
                        onClick = {
                            navigator.push(DuplicateDetectionSettingsScreen())
                        },
                    ),
                ),
            ),
        )
    }

    @Composable
    private fun getContentWarningsGroup(sourcePreferences: SourcePreferences): Preference.PreferenceGroup {
        val context = currentPlatformContext()
        val authentication = LocalAppUiGraph.current.settingChangeAuthentication
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.label_extensions),
            preferenceItems = listOf(
                Preference.PreferenceItem.MultiSelectListPreference(
                    preference = sourcePreferences.enabledContentWarnings,
                    entries = mapOf(
                        ContentWarning.SAFE to stringResource(MR.strings.ext_content_warning_safe),
                        ContentWarning.MIXED to stringResource(MR.strings.ext_content_warning_mixed),
                        ContentWarning.NSFW to stringResource(MR.strings.ext_content_warning_nsfw),
                        ContentWarning.NOT_RATED to stringResource(MR.strings.ext_content_warning_not_rated),
                    ),
                    title = stringResource(MR.strings.pref_allowed_content_warnings),
                    subtitleProvider = { value, entries ->
                        remember(value, entries) {
                            entries.filterKeys { it in value }.values.joinToNames()
                        }
                            .takeUnless { it.isBlank() }
                            ?: stringResource(MR.strings.none)
                    },
                    onValueChanged = { newValue ->
                        val added = newValue - sourcePreferences.enabledContentWarnings.get()
                        if (added.any { it != ContentWarning.SAFE }) {
                            authentication.authenticate(
                                context = context,
                                title = context.stringResource(MR.strings.pref_allowed_content_warnings),
                            )
                        } else {
                            true
                        }
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = sourcePreferences.highestContentRating,
                    entries = EntryContentRating.entries.associateWith { it.label() },
                    title = stringResource(MR.strings.pref_highest_content_rating),
                    onValueChanged = { newValue ->
                        if (newValue > sourcePreferences.highestContentRating.get()) {
                            authentication.authenticate(
                                context = context,
                                title = context.stringResource(MR.strings.pref_highest_content_rating),
                            )
                        } else {
                            true
                        }
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = sourcePreferences.applyContentWarningsToInstalled,
                    title = stringResource(MR.strings.pref_apply_content_warnings_to_installed),
                    subtitle = stringResource(MR.strings.pref_apply_content_warnings_to_installed_summary),
                    onValueChanged = { newValue ->
                        if (newValue) {
                            true
                        } else {
                            authentication.authenticate(
                                context = context,
                                title = context.stringResource(MR.strings.pref_apply_content_warnings_to_installed),
                            )
                        }
                    },
                ),
                Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.content_warnings_info)),
            ),
        )
    }

    @Composable
    private fun getBrowseBehaviorGroup(
        customPreferences: CustomPreferences,
        onOpenLongPressActions: () -> Unit,
        onOpenSingleTitles: () -> Unit,
    ): Preference.PreferenceGroup {
        val storedPriority by customPreferences.browseLongPressActionPriority.collectAsState()
        val singleTitleOpening by customPreferences.singleTitleOpening.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_behavior),
            preferenceItems = listOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(platformPresentation.pointer.browseLongPressPriorityLabel),
                    subtitle = browseLongPressPrioritySummary(storedPriority),
                    storedPreference = customPreferences.browseLongPressActionPriority,
                    opensPage = true,
                    onClick = onOpenLongPressActions,
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.single_titles),
                    subtitle = stringResource(singleTitleOpening.labelRes),
                    storedPreference = customPreferences.singleTitleOpening,
                    opensPage = true,
                    onClick = onOpenSingleTitles,
                ),
            ),
        )
    }

    @Composable
    private fun getPreviewGroup(
        settings: List<EntryPreviewSettings>,
    ): Preference.PreferenceGroup {
        val items = buildList {
            settings.forEach { previewSettings ->
                val enabled by previewSettings.enabled.collectAsState()
                val typeName = stringResource(previewSettings.type.entryTypePresentation().displayNameLabel)

                add(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = previewSettings.enabled,
                        title = stringResource(MR.strings.pref_entry_type_preview, typeName),
                    ),
                )
                if (previewSettings.sourceRequirement == EntryPreviewSourceRequirement.PREVIEW_CAPABILITY) {
                    add(
                        Preference.PreferenceItem.InfoPreference(
                            stringResource(MR.strings.pref_anime_preview_source_support_info),
                        ),
                    )
                }
                add(
                    Preference.PreferenceItem.SliderPreference(
                        preference = previewSettings.pageCount,
                        valueRange = EntryInteractionPreferences.PREVIEW_PAGE_COUNT_RANGE,
                        title = stringResource(MR.strings.pref_manga_preview_page_count),
                        visible = enabled,
                    ),
                )
                add(
                    Preference.PreferenceItem.ListPreference(
                        preference = previewSettings.size,
                        entries = EntryPreviewSize.entries
                            .associateWith { stringResource(it.previewSizeTitleRes) }
                            .toImmutableMap(),
                        title = stringResource(MR.strings.pref_manga_preview_size),
                        visible = enabled,
                    ),
                )
            }
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.entry_preview),
            visible = items.isNotEmpty(),
            preferenceItems = items,
        )
    }
}

internal val EntryPreviewSize.previewSizeTitleRes
    get() = when (this) {
        EntryPreviewSize.SMALL -> MR.strings.size_small
        EntryPreviewSize.MEDIUM -> MR.strings.size_medium
        EntryPreviewSize.LARGE -> MR.strings.size_large
        EntryPreviewSize.EXTRA_LARGE -> MR.strings.size_extra_large
    }
