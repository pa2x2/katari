package eu.kanade.tachiyomi.ui.reader.screen

import app.katari.core.platform.PlatformContext
import app.katari.core.platform.clipboard.TextClipboard
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingsRegistry
import app.katari.entry.viewer.settings.ui.device.ViewerDeviceControls

/** What the reader's screen gets from the window it is in: what the platform can do, and the ways out of the screen. */
internal class MangaReaderScreenHost(
    /** The window that saves, shares and copies page images. */
    val context: PlatformContext,
    val sharedSettingsRegistry: ReaderSharedSettingsRegistry,
    /** What the chapter's web menu offers, which leaves out what the platform can't do, such as sharing on desktop. */
    val webViewActions: List<EntryChildWebViewAction>,
    /** Which of the device's controls the settings sheet offers rows for. */
    val deviceControls: ViewerDeviceControls,
    /** Where the translations over the pages are copied to. */
    val clipboard: TextClipboard,
    val onClose: () -> Unit,
    val onOpenEntry: () -> Unit,
    /** Leaves the reader for another title, picked at the end of the one it shows. */
    val onOpenRelated: (entryId: Long) -> Unit,
    val onOpenWebView: (EntryChildWebViewAction, EntryChildWebViewResolution.Available) -> Unit,
    val onOpenLink: (url: String) -> Unit,
    /** The reader's own settings screen, from the settings sheet's menu. */
    val onOpenDefaultSettings: () -> Unit,
)
