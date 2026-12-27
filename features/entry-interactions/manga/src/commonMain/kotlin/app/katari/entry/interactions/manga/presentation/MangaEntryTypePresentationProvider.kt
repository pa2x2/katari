package app.katari.entry.interactions.manga.presentation

import app.katari.entry.interactions.presentation.EntryHistorySubtitlePresentation
import app.katari.entry.interactions.presentation.EntryMarkedVocabulary
import app.katari.entry.interactions.presentation.EntryMergeVocabulary
import app.katari.entry.interactions.presentation.EntryNotificationChildNumberPolicy
import app.katari.entry.interactions.presentation.EntryPartialProgressPresentation
import app.katari.entry.interactions.presentation.EntryReleaseEstimateVocabulary
import app.katari.entry.interactions.presentation.EntryTypePresentation
import app.katari.entry.interactions.presentation.EntryUpdateNotificationVocabulary
import app.katari.entry.interactions.runtime.EntryTypePresentationProvider
import app.katari.icons.custommaterialsymbols.CustomMaterialSymbols
import app.katari.icons.custommaterialsymbols.rounded.ComicPage
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.MenuBook
import tachiyomi.i18n.*

internal object MangaEntryTypePresentationProvider : EntryTypePresentationProvider {
    override val presentation = EntryTypePresentation(
        displayNameLabel = MR.strings.entry_type_manga,
        titlesLabel = MR.strings.titles_comics,
        badgeIcon = CustomMaterialSymbols.Rounded.ComicPage,
        markAsConsumedLabel = MR.strings.action_mark_as_read,
        markAsUnconsumedLabel = MR.strings.action_mark_as_unread,
        markPreviousAsConsumedLabel = MR.strings.action_mark_previous_as_read,
        markedConsumed = EntryMarkedVocabulary(
            childrenPlural = MR.plurals.marked_chapters_read,
            titlesPlural = MR.plurals.marked_titles_read,
        ),
        markedUnconsumed = EntryMarkedVocabulary(
            childrenPlural = MR.plurals.marked_chapters_unread,
            titlesPlural = MR.plurals.marked_titles_unread,
        ),
        consumedIndicatorLabel = MR.strings.state_read,
        unconsumedIndicatorLabel = MR.strings.unread,
        unconsumedCountPlural = MR.plurals.unread_count,
        bookmarkChildLabel = MR.strings.action_bookmark,
        removeBookmarkChildLabel = MR.strings.action_remove_bookmark,
        filterUnconsumedLabel = MR.strings.action_filter_unread,
        fillerChildLabel = MR.strings.chapter_kind_extra,
        openChildLabel = MR.strings.action_read_chapter,
        openChildAgainLabel = MR.strings.action_read_again,
        childListTitle = MR.strings.chapters,
        childCountPlural = MR.plurals.manga_num_chapters,
        completedChildCountPlural = MR.plurals.activity_completed_chapters,
        missingChildCountPlural = MR.plurals.missing_chapters,
        hiddenChildCountPlural = MR.plurals.hidden_chapters,
        mergeTargetsNoteLabel = MR.strings.merge_targets_note_manga,
        mergeTargetsAllLabel = MR.strings.merge_targets_all_manga,
        noPinnedSourcesLabel = MR.strings.no_pinned_sources_manga,
        childNumberDisplayLabel = MR.strings.display_mode_chapter,
        childNumberShortLabel = MR.strings.display_mode_chapter_short,
        currentVersionLabel = MR.strings.merge_version_reading,
        merge = EntryMergeVocabulary(
            versionsSummary = MR.strings.merge_kind_versions_summary,
            partsExplanation = MR.strings.merge_editor_summary,
            versionsExplanation = MR.strings.merge_editor_summary_versions,
            mainKeepsLabel = MR.strings.merge_editor_main_keeps,
            firstTitleLabel = MR.strings.merge_editor_read_first,
            listTitle = MR.strings.merge_editor_preview,
        ),
        goToCurrentChildLabel = MR.strings.action_go_to_current_chapter,
        childNameSettingTitle = MR.strings.name_chapters_by,
        childNumberSettingLabel = MR.strings.show_chapter_number,
        noChildrenFoundLabel = MR.strings.no_chapters_error,
        noLocalChildrenLabel = MR.strings.local_source_no_chapters,
        noChildrenMatchLabel = MR.strings.chapters_no_match,
        otherChildrenLabel = MR.strings.chapter_group_other_chapters,
        noChildrenYetLabel = MR.strings.chapter_group_no_chapters_yet,
        selectGroupChildrenLabel = MR.strings.chapter_group_select_chapters,
        scanlatorLabel = MR.strings.scanlator,
        excludeScanlatorsLabel = MR.strings.exclude_scanlators,
        noScanlatorsFoundLabel = MR.strings.no_scanlators_found,
        scanlatorNotCreditedLabel = MR.strings.scanlator_not_credited,
        noNextChildLabel = MR.strings.no_next_chapter,
        viewerUnavailableLabel = MR.strings.viewer_unavailable_reading,
        settingsTitle = MR.strings.chapter_settings,
        setSettingsAsDefaultLabel = MR.strings.action_set_as_default,
        confirmSetSettingsAsDefaultLabel = MR.strings.confirm_set_chapter_settings,
        alsoSetSettingsForLibraryLabel = MR.strings.also_set_chapter_settings_for_library,
        settingsUpdatedLabel = MR.strings.chapter_settings_updated,
        downloadAmountPlural = MR.plurals.download_amount,
        alsoDeleteDownloadsPlural = MR.plurals.also_delete_downloaded_chapters,
        deletedDownloadsPlural = MR.plurals.downloaded_chapters_are_deleted,
        childrenStayInListPlural = MR.plurals.chapters_stay_in_list,
        downloadsStayForProfilePlural = MR.plurals.downloaded_chapters_stay_for_profile,
        downloadUnconsumedLabel = MR.strings.download_unread,
        newChildrenHeaderLabel = MR.strings.entry_new_chapters_header,
        downloadNewChildrenLabel = MR.strings.download_new_chapters,
        downloadNumberSortLabel = MR.strings.action_order_by_chapter_number,
        releaseEstimate = EntryReleaseEstimateVocabulary(
            expected = MR.strings.manga_interval_expected_update,
            expectedToday = MR.strings.manga_interval_expected_update_today,
            stopped = MR.strings.manga_interval_no_release,
            none = MR.strings.manga_interval_expected_update_null,
        ),
        immersiveOpenLabel = MR.strings.browse_manga_feed_open_in_reader,
        immersiveOpenIcon = MaterialSymbols.AutoMirroredRounded.MenuBook,
        historySubtitle = EntryHistorySubtitlePresentation.NumberAndTimestamp(MR.strings.recent_manga_time),
        partialProgress = EntryPartialProgressPresentation.NumberedPosition(MR.strings.chapter_progress),
        updateNotification = EntryUpdateNotificationVocabulary(
            childGeneric = MR.plurals.notification_chapters_generic,
            childSingle = MR.strings.display_mode_chapter,
            childSingleAndMore = MR.strings.notification_chapters_single_and_more,
            childMultiple = MR.strings.chapters_numbered,
            childMultipleAndMore = MR.plurals.notification_chapters_multiple_and_more,
            viewChildrenLabel = MR.strings.action_view_chapters,
            numberPolicy = EntryNotificationChildNumberPolicy.RECOGNIZED_ONLY,
            maxDisplayedNumbers = 5,
        ),
    )
}
