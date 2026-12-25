package eu.kanade.presentation.reader.appbars

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.manga.reader.text.ui.MangaReaderTextShortcuts
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.interactions.reader.tools.MangaReaderTool
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolState
import app.katari.entry.viewer.chrome.ui.tools.libraryToolItem
import app.katari.icons.custommaterialsymbols.CustomMaterialSymbols
import app.katari.icons.custommaterialsymbols.rounded.CropOff
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ViewList
import app.katari.icons.materialsymbols.rounded.AutoAwesome
import app.katari.icons.materialsymbols.rounded.Bookmark
import app.katari.icons.materialsymbols.rounded.Crop
import app.katari.icons.materialsymbols.rounded.MusicNote
import app.katari.icons.materialsymbols.rounded.MusicOff
import app.katari.icons.materialsymbols.rounded.PlayArrow
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.rounded.SwapHoriz
import app.katari.icons.materialsymbols.rounded.Translate
import app.katari.icons.materialsymbols.roundedfilled.Bookmark
import app.katari.icons.materialsymbols.roundedfilled.Pause
import app.katari.presentation.kit.theme.ContentTone
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The manga reader's tools as they are now. Rotation is left out where Android ignores the rotation the reader asks
 * for ([showOrientation]), Translate text where the platform has no text features, and each web page action the
 * platform can't carry out, so none of them shows anywhere, arranging included.
 */
@Composable
internal fun mangaReaderToolItems(
    /** The title being read while it is always one chapter; null for a series. */
    singleTitle: Entry?,
    onToggleLibrary: () -> Unit,
    bookmarked: Boolean,
    onToggleBookmarked: () -> Unit,
    readingMode: ReadingMode,
    onClickReadingMode: () -> Unit,
    orientation: ReaderOrientation,
    onClickOrientation: () -> Unit,
    showOrientation: Boolean,
    cropEnabled: Boolean,
    onClickCropBorder: () -> Unit,
    /** Whether auto-scroll is turned on in the settings and the reading mode scrolls. */
    autoScrollAvailable: Boolean,
    autoScrollActive: Boolean,
    onClickAutoScroll: () -> Unit,
    /** Whether the chapter on screen has music. */
    musicOffered: Boolean,
    musicOn: Boolean,
    onClickMusic: () -> Unit,
    onClickChapterNavigation: () -> Unit,
    textTranslationActive: Boolean,
    /** Null where the platform has no text features. */
    onClickTextTranslation: (() -> Unit)?,
    upscalingActive: Boolean,
    /** Whether a page shown now is upscaling, which twinkles the upscaling tool's sparkle. */
    upscalingPage: Boolean,
    onClickUpscaling: () -> Unit,
    onClickSettings: () -> Unit,
    /** Null while one page shows at a time. */
    onShiftPages: (() -> Unit)?,
    childWebView: EntryChildWebViewResolution.Available?,
    /** The web page actions the platform can carry out. */
    webViewActions: List<EntryChildWebViewAction>,
    onChildWebViewAction: (EntryChildWebViewAction, EntryChildWebViewResolution.Available) -> Unit,
): List<ViewerToolItem<MangaReaderTool>> = buildList {
    add(libraryToolItem(MangaReaderTool.Library, singleTitle, onToggleLibrary))
    add(
        ViewerToolItem(
            tool = MangaReaderTool.Bookmark,
            icon = if (bookmarked) MaterialSymbols.RoundedFilled.Bookmark else MaterialSymbols.Rounded.Bookmark,
            name = stringResource(MangaReaderTool.Bookmark.title),
            onClick = onToggleBookmarked,
            state = ViewerToolState.Switch(bookmarked),
        ),
    )
    add(
        ViewerToolItem(
            tool = MangaReaderTool.ReadingMode,
            icon = readingMode.icon,
            name = stringResource(MangaReaderTool.ReadingMode.title),
            onClick = onClickReadingMode,
            state = ViewerToolState.Choice(stringResource(readingMode.stringRes)),
        ),
    )
    add(
        ViewerToolItem(
            tool = MangaReaderTool.AutoScroll,
            icon = if (autoScrollActive) MaterialSymbols.RoundedFilled.Pause else MaterialSymbols.Rounded.PlayArrow,
            name = stringResource(MangaReaderTool.AutoScroll.title),
            onClick = onClickAutoScroll,
            state = ViewerToolState.Switch(autoScrollActive),
            available = autoScrollAvailable,
        ),
    )
    add(
        ViewerToolItem(
            tool = MangaReaderTool.Music,
            icon = if (musicOn) MaterialSymbols.Rounded.MusicNote else MaterialSymbols.Rounded.MusicOff,
            name = stringResource(MangaReaderTool.Music.title),
            onClick = onClickMusic,
            state = ViewerToolState.Switch(musicOn),
            tone = if (musicOn) ContentTone.Primary else ContentTone.Inherit,
            available = musicOffered,
        ),
    )
    add(
        ViewerToolItem(
            tool = MangaReaderTool.TableOfContents,
            icon = MaterialSymbols.AutoMirroredRounded.ViewList,
            name = stringResource(MangaReaderTool.TableOfContents.title),
            onClick = onClickChapterNavigation,
            available = singleTitle == null,
        ),
    )
    if (onClickTextTranslation != null) {
        add(
            ViewerToolItem(
                tool = MangaReaderTool.TranslateText,
                icon = MaterialSymbols.Rounded.Translate,
                name = stringResource(MangaReaderTool.TranslateText.title),
                onClick = onClickTextTranslation,
                state = ViewerToolState.Switch(textTranslationActive),
                tone = if (textTranslationActive) ContentTone.Primary else ContentTone.Inherit,
                shortcut = MangaReaderTextShortcuts.Translate,
            ),
        )
    }
    add(
        ViewerToolItem(
            tool = MangaReaderTool.CropBorders,
            icon = if (cropEnabled) MaterialSymbols.Rounded.Crop else CustomMaterialSymbols.Rounded.CropOff,
            name = stringResource(MangaReaderTool.CropBorders.title),
            onClick = onClickCropBorder,
            state = ViewerToolState.Switch(cropEnabled),
        ),
    )
    if (showOrientation) {
        add(
            ViewerToolItem(
                tool = MangaReaderTool.Rotation,
                icon = orientation.icon,
                name = stringResource(MangaReaderTool.Rotation.title),
                onClick = onClickOrientation,
                state = ViewerToolState.Choice(stringResource(orientation.stringRes)),
            ),
        )
    }
    add(
        ViewerToolItem(
            tool = MangaReaderTool.Upscaling,
            icon = MaterialSymbols.Rounded.AutoAwesome,
            name = stringResource(MangaReaderTool.Upscaling.title),
            onClick = onClickUpscaling,
            // It opens the upscaling settings rather than switching, so the menu names its state as a choice
            state = ViewerToolState.Choice(stringResource(if (upscalingActive) MR.strings.on else MR.strings.off)),
            tone = if (upscalingActive) ContentTone.Primary else ContentTone.Inherit,
            twinkle = upscalingPage,
        ),
    )
    add(
        ViewerToolItem(
            tool = MangaReaderTool.Settings,
            icon = MaterialSymbols.Rounded.Settings,
            name = stringResource(MangaReaderTool.Settings.title),
            onClick = onClickSettings,
        ),
    )
    add(
        ViewerToolItem(
            tool = MangaReaderTool.ShiftPages,
            icon = MaterialSymbols.Rounded.SwapHoriz,
            name = stringResource(MangaReaderTool.ShiftPages.title),
            onClick = { onShiftPages?.invoke() },
            available = onShiftPages != null,
        ),
    )
    webViewActions.forEach { action ->
        val tool = when (action) {
            EntryChildWebViewAction.OPEN_IN_WEB_VIEW -> MangaReaderTool.OpenInWebView
            EntryChildWebViewAction.OPEN_IN_BROWSER -> MangaReaderTool.OpenInBrowser
            EntryChildWebViewAction.SHARE -> MangaReaderTool.Share
        }
        add(
            ViewerToolItem(
                tool = tool,
                icon = action.icon,
                name = stringResource(tool.title),
                onClick = { childWebView?.let { onChildWebViewAction(action, it) } },
                available = childWebView != null,
            ),
        )
    }
}
