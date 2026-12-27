package app.katari.entry.interactions.anime.presentation

import app.katari.entry.interactions.presentation.EntryHistorySubtitlePresentation
import app.katari.entry.interactions.presentation.EntryMarkedVocabulary
import app.katari.entry.interactions.presentation.EntryMergeVocabulary
import app.katari.entry.interactions.presentation.EntryNotificationChildNumberPolicy
import app.katari.entry.interactions.presentation.EntryPartialProgressPresentation
import app.katari.entry.interactions.presentation.EntryReleaseEstimateVocabulary
import app.katari.entry.interactions.presentation.EntryTypePresentation
import app.katari.entry.interactions.presentation.EntryUpdateNotificationVocabulary
import app.katari.entry.interactions.runtime.EntryTypePresentationProvider
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.LiveTv
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.i18n.*

internal object AnimeEntryTypePresentationProvider : EntryTypePresentationProvider {
    override val presentation = EntryTypePresentation(
        displayNameLabel = MR.strings.entry_type_anime,
        titlesLabel = MR.strings.entry_type_anime,
        badgeIcon = MaterialSymbols.Rounded.LiveTv,
        markAsConsumedLabel = MR.strings.action_mark_as_watched,
        markAsUnconsumedLabel = MR.strings.action_mark_as_unwatched,
        markPreviousAsConsumedLabel = MR.strings.action_mark_previous_as_watched,
        markedConsumed = EntryMarkedVocabulary(
            childrenPlural = MR.plurals.marked_episodes_watched,
            titlesPlural = MR.plurals.marked_titles_watched,
        ),
        markedUnconsumed = EntryMarkedVocabulary(
            childrenPlural = MR.plurals.marked_episodes_unwatched,
            titlesPlural = MR.plurals.marked_titles_unwatched,
        ),
        consumedIndicatorLabel = MR.strings.state_watched,
        unconsumedIndicatorLabel = MR.strings.action_filter_unwatched,
        unconsumedCountPlural = MR.plurals.unwatched_count,
        bookmarkChildLabel = MR.strings.action_bookmark_episode,
        removeBookmarkChildLabel = MR.strings.action_remove_bookmark_episode,
        filterUnconsumedLabel = MR.strings.action_filter_unwatched,
        fillerChildLabel = MR.strings.chapter_kind_filler,
        openChildLabel = MR.strings.action_play,
        openChildAgainLabel = MR.strings.action_watch_again,
        childListTitle = MR.strings.episodes,
        childCountPlural = MR.plurals.anime_num_episodes,
        completedChildCountPlural = MR.plurals.activity_completed_episodes,
        missingChildCountPlural = MR.plurals.missing_episodes,
        hiddenChildCountPlural = MR.plurals.hidden_episodes,
        mergeTargetsNoteLabel = MR.strings.merge_targets_note_anime,
        mergeTargetsAllLabel = MR.strings.merge_targets_all_anime,
        noPinnedSourcesLabel = MR.strings.no_pinned_sources_anime,
        childNumberDisplayLabel = MR.strings.display_mode_episode,
        childNumberShortLabel = MR.strings.display_mode_episode_short,
        currentVersionLabel = MR.strings.merge_version_watching,
        merge = EntryMergeVocabulary(
            versionsSummary = MR.strings.merge_kind_versions_summary_episodes,
            partsExplanation = MR.strings.merge_editor_summary_episodes,
            versionsExplanation = MR.strings.merge_editor_summary_versions_episodes,
            mainKeepsLabel = MR.strings.merge_editor_main_keeps_episodes,
            firstTitleLabel = MR.strings.merge_editor_watched_first,
            listTitle = MR.strings.merge_editor_preview_episodes,
        ),
        goToCurrentChildLabel = MR.strings.action_go_to_current_episode,
        childNameSettingTitle = MR.strings.name_episodes_by,
        childNumberSettingLabel = MR.strings.show_episode_number,
        noChildrenFoundLabel = MR.strings.anime_no_episodes,
        noLocalChildrenLabel = MR.strings.local_source_no_episodes,
        noChildrenMatchLabel = MR.strings.episodes_no_match,
        otherChildrenLabel = MR.strings.chapter_group_other_episodes,
        noChildrenYetLabel = MR.strings.chapter_group_no_episodes_yet,
        selectGroupChildrenLabel = MR.strings.chapter_group_select_episodes,
        scanlatorLabel = MR.strings.scanlator_release_group,
        excludeScanlatorsLabel = MR.strings.exclude_release_groups,
        noScanlatorsFoundLabel = MR.strings.no_release_groups_found,
        scanlatorNotCreditedLabel = MR.strings.scanlator_not_credited_episodes,
        noNextChildLabel = MR.strings.no_next_episode,
        viewerUnavailableLabel = MR.strings.viewer_unavailable_watching,
        settingsTitle = MR.strings.episode_settings,
        setSettingsAsDefaultLabel = MR.strings.action_set_as_default,
        confirmSetSettingsAsDefaultLabel = MR.strings.confirm_set_episode_settings,
        alsoSetSettingsForLibraryLabel = MR.strings.also_set_episode_settings_for_library,
        settingsUpdatedLabel = MR.strings.episode_settings_updated,
        downloadAmountPlural = MR.plurals.download_amount_episodes,
        alsoDeleteDownloadsPlural = MR.plurals.also_delete_downloaded_episodes,
        deletedDownloadsPlural = MR.plurals.downloaded_episodes_are_deleted,
        childrenStayInListPlural = MR.plurals.episodes_stay_in_list,
        downloadsStayForProfilePlural = MR.plurals.downloaded_episodes_stay_for_profile,
        downloadUnconsumedLabel = MR.strings.download_unwatched,
        newChildrenHeaderLabel = MR.strings.entry_new_episodes_header,
        downloadNewChildrenLabel = MR.strings.download_new_episodes,
        downloadNumberSortLabel = MR.strings.action_order_by_episode_number,
        releaseEstimate = EntryReleaseEstimateVocabulary(
            expected = MR.strings.anime_interval_expected_update,
            expectedToday = MR.strings.anime_interval_expected_update_today,
            stopped = MR.strings.anime_interval_no_release,
            none = MR.strings.anime_interval_expected_update_null,
        ),
        immersiveOpenLabel = MR.strings.browse_anime_feed_open_in_player,
        immersiveOpenIcon = MaterialSymbols.RoundedFilled.PlayArrow,
        historySubtitle = EntryHistorySubtitlePresentation.NameTimestampAndDuration,
        partialProgress = EntryPartialProgressPresentation.Fixed(MR.strings.label_started),
        updateNotification = EntryUpdateNotificationVocabulary(
            childGeneric = MR.plurals.notification_episodes_generic,
            childSingle = MR.strings.display_mode_episode,
            childSingleAndMore = MR.strings.notification_episodes_single_and_more,
            childMultiple = MR.strings.episodes_numbered,
            childMultipleAndMore = MR.plurals.notification_episodes_multiple_and_more,
            viewChildrenLabel = MR.strings.action_view_episodes,
            numberPolicy = EntryNotificationChildNumberPolicy.NON_NEGATIVE,
            maxDisplayedNumbers = 5,
        ),
    )
}
