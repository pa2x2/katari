package app.katari.entry.interactions.book.reader

import app.katari.core.platform.clipboard.TextClipboard
import app.katari.core.platform.link.LinkOpener
import app.katari.core.platform.picture.PictureExport
import app.katari.core.platform.power.PowerSource
import app.katari.core.platform.share.ShareSheet
import app.katari.core.platform.time.SystemClockFormat
import app.katari.entry.interactions.book.document.reader.font.BookDocumentReaderFontStore
import app.katari.entry.interactions.book.document.reader.settings.BookDocumentReaderSettingsProvider
import app.katari.entry.interactions.book.document.resource.BookDocumentResourceDecoding
import app.katari.entry.interactions.book.document.resource.BookRemoteResourceConsentPreferences
import app.katari.entry.interactions.book.navigation.BookChapterNavigationResolver
import app.katari.entry.interactions.book.reader.failure.BookReaderChapterHeadingLoader
import app.katari.entry.interactions.child.EntryChildListFeature
import app.katari.entry.interactions.download.EntryDownloadActionFeature
import app.katari.entry.interactions.media.handoff.EntryProgressOffers
import app.katari.entry.interactions.reader.eink.EInkPanel
import app.katari.entry.interactions.reader.eink.ReaderEInkPreferences
import app.katari.entry.interactions.runtime.usage.ReadingSessionReports
import app.katari.entry.interactions.source.EntryChildUnlocking
import app.katari.entry.interactions.source.EntryWebViewFeature
import app.katari.entry.interactions.state.EntryBookmarkFeature
import app.katari.entry.interactions.translation.EntryTranslationLanguagesFeature
import app.katari.entry.interactions.viewer.single.ViewedSingleTitles
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingsRegistry
import app.katari.entry.viewer.settings.ui.device.ViewerDeviceControls
import app.katari.translation.api.TranslationFeature
import app.katari.translation.api.host.TranslationHostActions
import app.katari.tts.api.TtsFeature
import app.katari.tts.api.host.TtsHostActions
import dev.zacsweers.metro.Inject
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.repository.EntryChapterGroupRepository

/**
 * Each service is created on first use, so opening a reader doesn't build the translation and speech engines it may
 * never need.
 */
@Inject
internal class BookReaderDependencies(
    hostResolver: Lazy<BookReaderHostResolver>,
    sessionFactory: Lazy<BookReaderSessionFactory>,
    sessionRegistry: Lazy<BookReaderSessionRegistry>,
    chapterNavigationResolver: Lazy<BookChapterNavigationResolver>,
    settingsProvider: Lazy<BookDocumentReaderSettingsProvider>,
    viewerSettingBinder: Lazy<ViewerSettingBinder>,
    remoteResourceConsentPreferences: Lazy<BookRemoteResourceConsentPreferences>,
    getEntryWithChapters: Lazy<GetEntryWithChapters>,
    chapterGroupRepository: Lazy<EntryChapterGroupRepository>,
    childListFeature: Lazy<EntryChildListFeature>,
    bookmarkFeature: Lazy<EntryBookmarkFeature>,
    webViewFeature: Lazy<EntryWebViewFeature>,
    childUnlocking: Lazy<EntryChildUnlocking>,
    translationFeature: Lazy<TranslationFeature>,
    translationHostActions: Lazy<TranslationHostActions>,
    translationLanguagesFeature: Lazy<EntryTranslationLanguagesFeature>,
    ttsFeature: Lazy<TtsFeature>,
    ttsHostActions: Lazy<TtsHostActions>,
    chapterHeadingLoader: Lazy<BookReaderChapterHeadingLoader>,
    fontStore: Lazy<BookDocumentReaderFontStore>,
    textClipboard: Lazy<TextClipboard>,
    resourceDecoding: Lazy<BookDocumentResourceDecoding>,
    pictureExport: Lazy<PictureExport>,
    storageFiles: Lazy<StorageFileResolver>,
    powerSource: Lazy<PowerSource>,
    clockFormat: Lazy<SystemClockFormat>,
    linkOpener: Lazy<LinkOpener>,
    sharedSettingsRegistry: Lazy<ReaderSharedSettingsRegistry>,
    deviceControls: Lazy<ViewerDeviceControls>,
    eInkPreferences: Lazy<ReaderEInkPreferences>,
    progressOffers: Lazy<EntryProgressOffers>,
    readingSessionReports: Lazy<ReadingSessionReports>,
    singleTitles: Lazy<ViewedSingleTitles>,
    downloadActions: Lazy<EntryDownloadActionFeature>,
    val eInkPanel: EInkPanel? = null,
    val shareSheet: ShareSheet? = null,
) {
    val hostResolver by hostResolver
    val sessionFactory by sessionFactory
    val sessionRegistry by sessionRegistry
    val chapterNavigationResolver by chapterNavigationResolver
    val settingsProvider by settingsProvider
    val viewerSettingBinder by viewerSettingBinder
    val remoteResourceConsentPreferences by remoteResourceConsentPreferences
    val getEntryWithChapters by getEntryWithChapters
    val chapterGroupRepository by chapterGroupRepository
    val childListFeature by childListFeature
    val bookmarkFeature by bookmarkFeature
    val webViewFeature by webViewFeature
    val childUnlocking by childUnlocking
    val translationFeature by translationFeature
    val translationHostActions by translationHostActions
    val translationLanguagesFeature by translationLanguagesFeature
    val ttsFeature by ttsFeature
    val ttsHostActions by ttsHostActions
    val chapterHeadingLoader by chapterHeadingLoader
    val fontStore by fontStore
    val textClipboard by textClipboard
    val resourceDecoding by resourceDecoding
    val pictureExport by pictureExport
    val storageFiles by storageFiles
    val powerSource by powerSource
    val clockFormat by clockFormat
    val linkOpener by linkOpener
    val sharedSettingsRegistry by sharedSettingsRegistry
    val deviceControls by deviceControls
    val eInkPreferences by eInkPreferences
    val progressOffers by progressOffers
    val readingSessionReports by readingSessionReports
    val singleTitles by singleTitles
    val downloadActions by downloadActions
}
