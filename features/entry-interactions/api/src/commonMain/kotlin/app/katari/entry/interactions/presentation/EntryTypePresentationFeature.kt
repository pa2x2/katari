@file:JvmName("EntryTypePresentationModels")

package app.katari.entry.interactions.presentation

import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.OpenInFull
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*

/** Type-owned vocabulary and imagery. These values describe a type; they never authorize product behavior. */
data class EntryTypePresentation(
    val displayNameLabel: StringResource,
    /** Names the titles of this type together, such as Comics. */
    val titlesLabel: StringResource,
    val badgeIcon: ImageVector,
    val markAsConsumedLabel: StringResource,
    val markAsUnconsumedLabel: StringResource,
    val markPreviousAsConsumedLabel: StringResource,
    val markedConsumed: EntryMarkedVocabulary,
    val markedUnconsumed: EntryMarkedVocabulary,
    val consumedIndicatorLabel: StringResource,
    val unconsumedIndicatorLabel: StringResource,
    val unconsumedCountPlural: PluralsResource,
    val bookmarkChildLabel: StringResource,
    val removeBookmarkChildLabel: StringResource,
    val filterUnconsumedLabel: StringResource,
    /** Names a [eu.kanade.tachiyomi.source.entry.ChapterKind.FILLER] child, such as a filler episode or an omake. */
    val fillerChildLabel: StringResource,
    /** Opens one child from its details, such as Play for an episode. */
    val openChildLabel: StringResource,
    /** Opens one finished child from its beginning, such as Watch again for a film. */
    val openChildAgainLabel: StringResource,
    val childListTitle: StringResource,
    val childCountPlural: PluralsResource,
    val completedChildCountPlural: PluralsResource,
    val missingChildCountPlural: PluralsResource,
    val hiddenChildCountPlural: PluralsResource,
    /** Says the merge picker lists only this type, as a merged entry holds one type. */
    val mergeTargetsNoteLabel: StringResource,
    /** Heads the merge picker's list of every library entry of this type. */
    val mergeTargetsAllLabel: StringResource,
    /** Says a search narrowed to this type has no pinned source that offers it. */
    val noPinnedSourcesLabel: StringResource,
    val childNumberDisplayLabel: StringResource,
    val childNumberShortLabel: StringResource,
    /** Marks the title of a versions merge being read or watched, whose copies the list shows first. */
    val currentVersionLabel: StringResource,
    val merge: EntryMergeVocabulary,
    /** Scrolls the child list to the child that reading or watching goes on with. */
    val goToCurrentChildLabel: StringResource,
    val childNameSettingTitle: StringResource,
    val childNumberSettingLabel: StringResource,
    val noChildrenFoundLabel: StringResource,
    /** Says how the folder of a Local source title has to be filled, while it holds no child. */
    val noLocalChildrenLabel: StringResource,
    /** Says the filters it names hide every child. */
    val noChildrenMatchLabel: StringResource,
    /** Heads the children in none of the entry's groups. */
    val otherChildrenLabel: StringResource,
    /** Stands under the header of a group with no children yet. */
    val noChildrenYetLabel: StringResource,
    /** Selects every child of a group, from the group's header. */
    val selectGroupChildrenLabel: StringResource,
    /** Who made a child, such as a manga's scanlator, as the chapter filter names it. */
    val scanlatorLabel: StringResource,
    val excludeScanlatorsLabel: StringResource,
    val noScanlatorsFoundLabel: StringResource,
    /** Marks a hidden scanlator that made none of the entry's children any more. */
    val scanlatorNotCreditedLabel: StringResource,
    val noNextChildLabel: StringResource,
    /** Says a child didn't open because this platform doesn't have the type's reader or player yet. */
    val viewerUnavailableLabel: StringResource,
    val settingsTitle: StringResource,
    val setSettingsAsDefaultLabel: StringResource,
    val confirmSetSettingsAsDefaultLabel: StringResource,
    val alsoSetSettingsForLibraryLabel: StringResource,
    val settingsUpdatedLabel: StringResource,
    val downloadAmountPlural: PluralsResource,
    /** Offers to delete what is downloaded along with something else, such as a title leaving the library. */
    val alsoDeleteDownloadsPlural: PluralsResource,
    /** Says how many downloaded children are about to be deleted. */
    val deletedDownloadsPlural: PluralsResource,
    /** Says that deleting the downloads of children leaves these where they are listed. */
    val childrenStayInListPlural: PluralsResource,
    /** Says how many downloaded children stay for another profile, which it names. */
    val downloadsStayForProfilePlural: PluralsResource,
    val downloadUnconsumedLabel: StringResource,
    /** Heads an entry's choices about what happens when it gets new children, such as whether they download. */
    val newChildrenHeaderLabel: StringResource,
    val downloadNewChildrenLabel: StringResource,
    val downloadNumberSortLabel: StringResource,
    val releaseEstimate: EntryReleaseEstimateVocabulary,
    val immersiveOpenLabel: StringResource,
    val immersiveOpenIcon: ImageVector,
    val historySubtitle: EntryHistorySubtitlePresentation,
    val partialProgress: EntryPartialProgressPresentation,
    val updateNotification: EntryUpdateNotificationVocabulary,
)

/** Says how a merged entry puts its titles' children together. */
data class EntryMergeVocabulary(
    val versionsSummary: StringResource,
    val partsExplanation: StringResource,
    val versionsExplanation: StringResource,
    /** Says what the merged entry keeps when another title becomes its main one. */
    val mainKeepsLabel: StringResource,
    /** Marks the title that reading or watching the merged entry starts with. */
    val firstTitleLabel: StringResource,
    /** Heads the preview of the merged child list. */
    val listTitle: StringResource,
)

/** Says when an entry's next child is expected. */
data class EntryReleaseEstimateVocabulary(
    /** Takes the days until then and the days between releases. */
    val expected: StringResource,
    /** Takes the days between releases. */
    val expectedToday: StringResource,
    /** Takes the day of the last release, for an entry that stopped releasing. */
    val stopped: StringResource,
    val none: StringResource,
)

/** Says how many children, or whole titles, were just marked. */
data class EntryMarkedVocabulary(
    val childrenPlural: PluralsResource,
    val titlesPlural: PluralsResource,
)

sealed interface EntryHistorySubtitlePresentation {
    data class NumberAndTimestamp(val label: StringResource) : EntryHistorySubtitlePresentation
    data object NameTimestampAndDuration : EntryHistorySubtitlePresentation
    data object NameAndTimestamp : EntryHistorySubtitlePresentation
}

sealed interface EntryPartialProgressPresentation {
    data class NumberedPosition(val label: StringResource) : EntryPartialProgressPresentation
    data class Fixed(val label: StringResource) : EntryPartialProgressPresentation
}

/**
 * Vocabulary that names new chapters, for library-update notifications and a feed's releases; routing, identity,
 * actions, and applicability remain notification-owned.
 */
data class EntryUpdateNotificationVocabulary(
    val childGeneric: PluralsResource,
    val childSingle: StringResource,
    val childSingleAndMore: StringResource,
    val childMultiple: StringResource,
    val childMultipleAndMore: PluralsResource,
    val viewChildrenLabel: StringResource,
    val numberPolicy: EntryNotificationChildNumberPolicy,
    val maxDisplayedNumbers: Int,
)

enum class EntryNotificationChildNumberPolicy {
    RECOGNIZED_ONLY,
    NON_NEGATIVE,
    ;

    /** Whether [chapter]'s number is one to name it by. */
    fun admits(chapter: EntryChapter): Boolean = when (this) {
        RECOGNIZED_ONLY -> chapter.isRecognizedNumber
        NON_NEGATIVE -> chapter.chapterNumber >= 0.0
    }
}

sealed interface EntryTypePresentationResult {
    val presentation: EntryTypePresentation

    data class Contributed(
        val type: EntryType,
        override val presentation: EntryTypePresentation,
    ) : EntryTypePresentationResult

    /** Explicit emergency vocabulary. The requested type is retained so absence remains observable. */
    data class Generic(
        val type: EntryType?,
        override val presentation: EntryTypePresentation,
    ) : EntryTypePresentationResult
}

/** Application-facing projection boundary. Provider presence selects presentation and no behavioral capability. */
interface EntryTypePresentationFeature {
    val genericPresentation: EntryTypePresentation

    fun presentation(type: EntryType?): EntryTypePresentationResult
}

/** Explicit neutral vocabulary for mixed/no-type surfaces; never a fallback for a concrete contributed type. */
val genericEntryTypePresentation = EntryTypePresentation(
    displayNameLabel = MR.strings.entry_type_generic,
    titlesLabel = MR.strings.items,
    badgeIcon = MaterialSymbols.Rounded.Info,
    markAsConsumedLabel = MR.strings.action_mark_as_read,
    markAsUnconsumedLabel = MR.strings.action_mark_as_unread,
    markPreviousAsConsumedLabel = MR.strings.action_mark_previous_as_read,
    markedConsumed = EntryMarkedVocabulary(
        childrenPlural = MR.plurals.marked_items_read,
        titlesPlural = MR.plurals.marked_titles_read,
    ),
    markedUnconsumed = EntryMarkedVocabulary(
        childrenPlural = MR.plurals.marked_items_unread,
        titlesPlural = MR.plurals.marked_titles_unread,
    ),
    consumedIndicatorLabel = MR.strings.state_read,
    unconsumedIndicatorLabel = MR.strings.unread,
    unconsumedCountPlural = MR.plurals.unread_count,
    bookmarkChildLabel = MR.strings.action_bookmark_item,
    removeBookmarkChildLabel = MR.strings.action_remove_bookmark_item,
    filterUnconsumedLabel = MR.strings.action_filter_unread,
    fillerChildLabel = MR.strings.chapter_kind_filler,
    openChildLabel = MR.strings.action_open,
    openChildAgainLabel = MR.strings.action_open_again,
    childListTitle = MR.strings.items,
    childCountPlural = MR.plurals.entry_num_items,
    completedChildCountPlural = MR.plurals.activity_completed_items,
    missingChildCountPlural = MR.plurals.missing_items,
    hiddenChildCountPlural = MR.plurals.hidden_items,
    mergeTargetsNoteLabel = MR.strings.merge_targets_note_generic,
    mergeTargetsAllLabel = MR.strings.merge_targets_all_generic,
    noPinnedSourcesLabel = MR.strings.no_pinned_sources_generic,
    childNumberDisplayLabel = MR.strings.display_mode_item,
    childNumberShortLabel = MR.strings.display_mode_item_short,
    currentVersionLabel = MR.strings.merge_version_reading,
    merge = EntryMergeVocabulary(
        versionsSummary = MR.strings.merge_kind_versions_summary_items,
        partsExplanation = MR.strings.merge_editor_summary_items,
        versionsExplanation = MR.strings.merge_editor_summary_versions_items,
        mainKeepsLabel = MR.strings.merge_editor_main_keeps_items,
        firstTitleLabel = MR.strings.merge_editor_read_first,
        listTitle = MR.strings.merge_editor_preview_items,
    ),
    goToCurrentChildLabel = MR.strings.action_go_to_current_item,
    childNameSettingTitle = MR.strings.name_items_by,
    childNumberSettingLabel = MR.strings.show_item_number,
    noChildrenFoundLabel = MR.strings.no_items_error,
    noLocalChildrenLabel = MR.strings.no_items_error,
    noChildrenMatchLabel = MR.strings.items_no_match,
    otherChildrenLabel = MR.strings.chapter_group_other_items,
    noChildrenYetLabel = MR.strings.chapter_group_no_items_yet,
    selectGroupChildrenLabel = MR.strings.chapter_group_select_items,
    scanlatorLabel = MR.strings.scanlator,
    excludeScanlatorsLabel = MR.strings.exclude_scanlators,
    noScanlatorsFoundLabel = MR.strings.no_scanlators_found,
    scanlatorNotCreditedLabel = MR.strings.scanlator_not_credited_items,
    noNextChildLabel = MR.strings.no_next_item,
    viewerUnavailableLabel = MR.strings.viewer_unavailable_items,
    settingsTitle = MR.strings.item_settings,
    setSettingsAsDefaultLabel = MR.strings.action_set_as_default,
    confirmSetSettingsAsDefaultLabel = MR.strings.confirm_set_item_settings,
    alsoSetSettingsForLibraryLabel = MR.strings.also_set_item_settings_for_library,
    settingsUpdatedLabel = MR.strings.item_settings_updated,
    downloadAmountPlural = MR.plurals.download_amount_items,
    alsoDeleteDownloadsPlural = MR.plurals.also_delete_downloaded_items,
    deletedDownloadsPlural = MR.plurals.downloaded_items_are_deleted,
    childrenStayInListPlural = MR.plurals.items_stay_in_list,
    downloadsStayForProfilePlural = MR.plurals.downloaded_items_stay_for_profile,
    downloadUnconsumedLabel = MR.strings.download_unread,
    newChildrenHeaderLabel = MR.strings.entry_new_items_header,
    downloadNewChildrenLabel = MR.strings.pref_download_new,
    downloadNumberSortLabel = MR.strings.action_order_by_item_number,
    releaseEstimate = EntryReleaseEstimateVocabulary(
        expected = MR.strings.item_interval_expected_update,
        expectedToday = MR.strings.item_interval_expected_update_today,
        stopped = MR.strings.item_interval_no_release,
        none = MR.strings.item_interval_expected_update_null,
    ),
    immersiveOpenLabel = MR.strings.action_open,
    immersiveOpenIcon = MaterialSymbols.Rounded.OpenInFull,
    historySubtitle = EntryHistorySubtitlePresentation.NameAndTimestamp,
    partialProgress = EntryPartialProgressPresentation.Fixed(MR.strings.label_started),
    updateNotification = EntryUpdateNotificationVocabulary(
        childGeneric = MR.plurals.notification_items_generic,
        childSingle = MR.strings.display_mode_item,
        childSingleAndMore = MR.strings.notification_items_single_and_more,
        childMultiple = MR.strings.items_numbered,
        childMultipleAndMore = MR.plurals.notification_items_multiple_and_more,
        viewChildrenLabel = MR.strings.action_view_items,
        numberPolicy = EntryNotificationChildNumberPolicy.NON_NEGATIVE,
        maxDisplayedNumbers = 5,
    ),
)
