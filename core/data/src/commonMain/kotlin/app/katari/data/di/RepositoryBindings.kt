package app.katari.data.di

import app.katari.data.extension.repository.ExtensionStoreRepositoryImpl
import app.katari.domain.extension.repository.ExtensionStoreRepository
import app.katari.entry.viewer.settings.ViewerSettingOverrideRepository
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import eu.kanade.domain.source.feed.FeedStateRepository
import tachiyomi.data.category.CategoryRepositoryImpl
import tachiyomi.data.entry.AddedSubtitleRepositoryImpl
import tachiyomi.data.entry.ChapterGroupExpansionRepositoryImpl
import tachiyomi.data.entry.DownloadPreferencesRepositoryImpl
import tachiyomi.data.entry.EntryChapterGroupRepositoryImpl
import tachiyomi.data.entry.EntryChapterListWalkRepositoryImpl
import tachiyomi.data.entry.EntryChapterRepositoryImpl
import tachiyomi.data.entry.EntryChapterWorkQueueRepositoryImpl
import tachiyomi.data.entry.EntryCoverHashesRepositoryImpl
import tachiyomi.data.entry.EntryLanguageRepositoryImpl
import tachiyomi.data.entry.EntryNewChapterModesRepositoryImpl
import tachiyomi.data.entry.EntryProgressRepositoryImpl
import tachiyomi.data.entry.EntryRepositoryImpl
import tachiyomi.data.entry.EntryTranslationLanguagesRepositoryImpl
import tachiyomi.data.entry.IntroTimesMatchRepositoryImpl
import tachiyomi.data.entry.LocalDownloadQueueRepositoryImpl
import tachiyomi.data.entry.MediaMatchRepositoryImpl
import tachiyomi.data.entry.MergedMemberExpansionRepositoryImpl
import tachiyomi.data.entry.PlaybackPreferencesRepositoryImpl
import tachiyomi.data.entry.SubtitleTimingRepositoryImpl
import tachiyomi.data.entry.ViewerSettingOverrideRepositoryImpl
import tachiyomi.data.history.HistoryRepositoryImpl
import tachiyomi.data.history.activity.HistoryActivityBackupRepositoryImpl
import tachiyomi.data.history.activity.HistoryActivityRepositoryImpl
import tachiyomi.data.library.update.LibraryUpdateReportRepositoryImpl
import tachiyomi.data.library.update.LibraryUpdateRulesRepositoryImpl
import tachiyomi.data.source.SourceRepositoryImpl
import tachiyomi.data.source.StubSourceRepositoryImpl
import tachiyomi.data.source.feed.FeedStateRepositoryImpl
import tachiyomi.data.source.identity.SourceIdentityRepositoryImpl
import tachiyomi.data.statistics.StatisticsRepositoryImpl
import tachiyomi.data.statistics.entry.EntryActivityRepositoryImpl
import tachiyomi.data.statistics.recap.StatisticsRecapRepositoryImpl
import tachiyomi.data.updates.UpdatesRepositoryImpl
import tachiyomi.domain.category.repository.CategoryRepository
import tachiyomi.domain.entry.repository.AddedSubtitleRepository
import tachiyomi.domain.entry.repository.ChapterGroupExpansionRepository
import tachiyomi.domain.entry.repository.DownloadPreferencesRepository
import tachiyomi.domain.entry.repository.EntryChapterGroupRepository
import tachiyomi.domain.entry.repository.EntryChapterListWalkRepository
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository
import tachiyomi.domain.entry.repository.EntryCoverHashesRepository
import tachiyomi.domain.entry.repository.EntryLanguageRepository
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.repository.EntryTranslationLanguagesRepository
import tachiyomi.domain.entry.repository.IntroTimesMatchRepository
import tachiyomi.domain.entry.repository.LocalDownloadQueueRepository
import tachiyomi.domain.entry.repository.MediaMatchRepository
import tachiyomi.domain.entry.repository.MergedMemberExpansionRepository
import tachiyomi.domain.entry.repository.PlaybackPreferencesRepository
import tachiyomi.domain.entry.repository.SubtitleTimingRepository
import tachiyomi.domain.history.repository.HistoryActivityBackupRepository
import tachiyomi.domain.history.repository.HistoryActivityRepository
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.library.update.repository.LibraryUpdateReportRepository
import tachiyomi.domain.library.update.repository.LibraryUpdateRulesRepository
import tachiyomi.domain.source.identity.SourceIdentityRepository
import tachiyomi.domain.source.repository.SourceRepository
import tachiyomi.domain.source.repository.StubSourceRepository
import tachiyomi.domain.statistics.entry.EntryActivityRepository
import tachiyomi.domain.statistics.recap.StatisticsRecapRepository
import tachiyomi.domain.statistics.repository.StatisticsRepository
import tachiyomi.domain.updates.repository.UpdatesRepository

@BindingContainer
interface RepositoryBindings {
    @Binds
    val CategoryRepositoryImpl.categoryRepository: CategoryRepository

    @Binds
    val LibraryUpdateRulesRepositoryImpl.libraryUpdateRulesRepository: LibraryUpdateRulesRepository

    @Binds
    val LibraryUpdateReportRepositoryImpl.libraryUpdateReportRepository: LibraryUpdateReportRepository

    @Binds
    val EntryRepositoryImpl.entryRepository: EntryRepository

    @Binds
    val EntryChapterRepositoryImpl.entryChapterRepository: EntryChapterRepository

    @Binds
    val EntryProgressRepositoryImpl.entryProgressRepository: EntryProgressRepository

    @Binds
    val PlaybackPreferencesRepositoryImpl.playbackPreferencesRepository: PlaybackPreferencesRepository

    @Binds
    val IntroTimesMatchRepositoryImpl.introTimesMatchRepository: IntroTimesMatchRepository

    @Binds
    val MediaMatchRepositoryImpl.mediaMatchRepository: MediaMatchRepository

    @Binds
    val SubtitleTimingRepositoryImpl.subtitleTimingRepository: SubtitleTimingRepository

    @Binds
    val AddedSubtitleRepositoryImpl.addedSubtitleRepository: AddedSubtitleRepository

    @Binds
    val EntryTranslationLanguagesRepositoryImpl.entryTranslationLanguagesRepository: EntryTranslationLanguagesRepository

    @Binds
    val EntryLanguageRepositoryImpl.entryLanguageRepository: EntryLanguageRepository

    @Binds
    val EntryNewChapterModesRepositoryImpl.entryNewChapterModesRepository: EntryNewChapterModesRepository

    @Binds
    val EntryChapterWorkQueueRepositoryImpl.entryChapterWorkQueueRepository: EntryChapterWorkQueueRepository

    @Binds
    val LocalDownloadQueueRepositoryImpl.localDownloadQueueRepository: LocalDownloadQueueRepository

    @Binds
    val ViewerSettingOverrideRepositoryImpl.viewerSettingOverrideRepository: ViewerSettingOverrideRepository

    @Binds
    val DownloadPreferencesRepositoryImpl.downloadPreferencesRepository: DownloadPreferencesRepository

    @Binds
    val EntryCoverHashesRepositoryImpl.entryCoverHashesRepository: EntryCoverHashesRepository

    @Binds
    val MergedMemberExpansionRepositoryImpl.mergedMemberExpansionRepository: MergedMemberExpansionRepository

    @Binds
    val EntryChapterGroupRepositoryImpl.entryChapterGroupRepository: EntryChapterGroupRepository

    @Binds
    val EntryChapterListWalkRepositoryImpl.entryChapterListWalkRepository: EntryChapterListWalkRepository

    @Binds
    val ChapterGroupExpansionRepositoryImpl.chapterGroupExpansionRepository: ChapterGroupExpansionRepository

    @Binds
    val HistoryRepositoryImpl.historyRepository: HistoryRepository

    @Binds
    val HistoryActivityBackupRepositoryImpl.historyActivityBackupRepository: HistoryActivityBackupRepository

    @Binds
    val HistoryActivityRepositoryImpl.historyActivityRepository: HistoryActivityRepository

    @Binds
    val StatisticsRepositoryImpl.statisticsRepository: StatisticsRepository

    @Binds
    val StatisticsRecapRepositoryImpl.statisticsRecapRepository: StatisticsRecapRepository

    @Binds
    val FeedStateRepositoryImpl.feedStateRepository: FeedStateRepository

    @Binds
    val EntryActivityRepositoryImpl.entryActivityRepository: EntryActivityRepository

    @Binds
    val UpdatesRepositoryImpl.updatesRepository: UpdatesRepository

    @Binds
    val SourceRepositoryImpl.sourceRepository: SourceRepository

    @Binds
    val StubSourceRepositoryImpl.stubSourceRepository: StubSourceRepository

    @Binds
    val SourceIdentityRepositoryImpl.sourceIdentityRepository: SourceIdentityRepository

    @Binds
    val ExtensionStoreRepositoryImpl.extensionStoreRepository: ExtensionStoreRepository
}
