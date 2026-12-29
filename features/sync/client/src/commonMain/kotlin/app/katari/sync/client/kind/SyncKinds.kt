package app.katari.sync.client.kind

import app.katari.sync.client.kind.activity.ActivityCompletionKind
import app.katari.sync.client.kind.activity.ActivitySegmentKind
import app.katari.sync.client.kind.activity.ActivitySessionKind
import app.katari.sync.client.kind.addedsubtitle.AddedSubtitleKind
import app.katari.sync.client.kind.category.CategoryKind
import app.katari.sync.client.kind.category.CategoryMembershipKind
import app.katari.sync.client.kind.category.CategoryUpdateRulesKind
import app.katari.sync.client.kind.chapter.ChapterKind
import app.katari.sync.client.kind.devicechoice.DeviceChoicesKind
import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.kind.entrychoice.ChapterViewKind
import app.katari.sync.client.kind.entrychoice.DownloadPreferencesKind
import app.katari.sync.client.kind.entrychoice.EntryLanguageChoiceKind
import app.katari.sync.client.kind.entrychoice.EntryNewChapterModeKind
import app.katari.sync.client.kind.entrychoice.EntryUpdateModeKind
import app.katari.sync.client.kind.entrychoice.ExcludedScanlatorKind
import app.katari.sync.client.kind.entrychoice.IntroTimesPickKind
import app.katari.sync.client.kind.entrychoice.MediaMatchPickKind
import app.katari.sync.client.kind.entrychoice.PlaybackPreferencesKind
import app.katari.sync.client.kind.entrychoice.PlayerQualityKind
import app.katari.sync.client.kind.entrychoice.SubtitleLookKind
import app.katari.sync.client.kind.entrychoice.TranslationLanguagesKind
import app.katari.sync.client.kind.entrychoice.ViewerSettingKind
import app.katari.sync.client.kind.extension.ExtensionRepositoryKind
import app.katari.sync.client.kind.extension.InstalledExtensionKind
import app.katari.sync.client.kind.feed.FeedStateKind
import app.katari.sync.client.kind.font.ImportedFontKind
import app.katari.sync.client.kind.history.HistoryKind
import app.katari.sync.client.kind.libraryupdate.LibraryUpdateKind
import app.katari.sync.client.kind.localtitle.LocalFileKind
import app.katari.sync.client.kind.localtitle.LocalHoldingKind
import app.katari.sync.client.kind.localtitle.LocalLibraryRequestKind
import app.katari.sync.client.kind.localtitle.LocalTitleKind
import app.katari.sync.client.kind.merge.MergeMemberKind
import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.kind.progress.ProgressKind
import app.katari.sync.client.kind.question.MigrationQuestionKind
import app.katari.sync.client.kind.question.NotesQuestionKind
import app.katari.sync.client.kind.question.ProfileDeletionQuestionKind
import app.katari.sync.client.kind.replacement.EntryReplacementKind
import app.katari.sync.client.kind.setting.ChosenProfileSettingKind
import app.katari.sync.client.kind.setting.ChosenSharedSettingKind
import app.katari.sync.client.kind.setting.ProfileSettingKind
import app.katari.sync.client.kind.setting.SharedSettingKind
import app.katari.sync.client.kind.setting.SourceSettingKind
import app.katari.sync.client.kind.statistics.StatisticsEpochKind
import app.katari.sync.client.kind.statistics.YearRecapOpenedKind
import app.katari.sync.client.kind.subtitletiming.SubtitleTimingKind
import app.katari.sync.client.kind.upscaler.UpscalerModelKind
import app.katari.sync.client.record.SyncedKind

object SyncKinds {
    /**
     * Every kind of record this app version syncs, each after the kinds its records refer to. A device's first upload
     * goes in this order, and so do the first downloads of the devices after it: what a title needs before its chapters
     * comes before them, as chapters are nearly all there is.
     */
    val all: List<SyncedKind<*>> = listOf(
        ProfileKind,
        EntryKind,
        CategoryKind,
        CategoryMembershipKind,
        CategoryUpdateRulesKind,
        EntryUpdateModeKind,
        EntryNewChapterModeKind,
        ExcludedScanlatorKind,
        EntryLanguageChoiceKind,
        ViewerSettingKind,
        ChapterKind,
        ProgressKind,
        SubtitleTimingKind,
        AddedSubtitleKind,
        HistoryKind,
        ActivitySessionKind,
        ActivitySegmentKind,
        ActivityCompletionKind,
        StatisticsEpochKind,
        YearRecapOpenedKind,
        LibraryUpdateKind,
        DownloadPreferencesKind,
        TranslationLanguagesKind,
        IntroTimesPickKind,
        MediaMatchPickKind,
        PlaybackPreferencesKind,
        SubtitleLookKind,
        PlayerQualityKind,
        ChapterViewKind,
        MergeMemberKind,
        EntryReplacementKind,
        ExtensionRepositoryKind,
        InstalledExtensionKind,
        ImportedFontKind,
        UpscalerModelKind,
        ProfileSettingKind,
        SharedSettingKind,
        ChosenProfileSettingKind,
        ChosenSharedSettingKind,
        SourceSettingKind,
        FeedStateKind,
        MigrationQuestionKind,
        NotesQuestionKind,
        ProfileDeletionQuestionKind,
        DeviceChoicesKind,
        LocalTitleKind,
        LocalFileKind,
        LocalHoldingKind,
        LocalLibraryRequestKind,
    )

    /** The kinds that make up the library as it is listed, which a first download takes before the rest. */
    val library: List<String> =
        listOf(ProfileKind, EntryKind, CategoryKind, CategoryMembershipKind, MergeMemberKind).map { it.name }

    private val byName = all.associateBy { it.name }
    private val ranks = all.withIndex().associate { (rank, kind) -> kind.name to rank }

    init {
        require(byName.size == all.size) { "Kind names must be unique" }
    }

    fun named(name: String): SyncedKind<*>? = byName[name]

    /**
     * Where records of the kind [name] go among others, as [all] lists them: a record after those it refers to, such as
     * a chapter after its entry. A kind this version doesn't know goes last.
     */
    fun rank(name: String): Int = ranks[name] ?: all.size
}
