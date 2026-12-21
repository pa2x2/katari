package eu.kanade.presentation.reader.appbars

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.katari.entry.interactions.manga.reader.text.ui.MangaReaderTextShortcuts
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.viewer.chrome.ui.bars.ReaderChromeBottomBarAction
import app.katari.entry.viewer.chrome.ui.bars.ReaderChromeBottomBarScope
import app.katari.icons.custommaterialsymbols.CustomMaterialSymbols
import app.katari.icons.custommaterialsymbols.rounded.CropOff
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ViewList
import app.katari.icons.materialsymbols.rounded.AutoAwesome
import app.katari.icons.materialsymbols.rounded.Crop
import app.katari.icons.materialsymbols.rounded.MusicNote
import app.katari.icons.materialsymbols.rounded.MusicOff
import app.katari.icons.materialsymbols.rounded.PlayArrow
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.rounded.Translate
import app.katari.icons.materialsymbols.roundedfilled.Pause
import app.katari.presentation.kit.theme.ContentTone
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The reader's tools in its bottom panel. [showOrientation] is false where Android ignores the rotation the reader
 * asks for, so the button would do nothing.
 */
@Composable
fun ReaderChromeBottomBarScope.ReaderBottomBarActions(
    readingMode: ReadingMode,
    onClickReadingMode: () -> Unit,
    orientation: ReaderOrientation,
    onClickOrientation: () -> Unit,
    showOrientation: Boolean,
    cropEnabled: Boolean,
    onClickCropBorder: () -> Unit,
    showAutoScrollToggle: Boolean,
    autoScrollActive: Boolean,
    onClickAutoScroll: () -> Unit,
    /** Whether the chapter on screen has music, which brings in its button. */
    musicOffered: Boolean,
    musicOn: Boolean,
    onClickMusic: () -> Unit,
    onClickChapterNavigation: () -> Unit,
    textTranslationActive: Boolean,
    /** Null where the platform has no text features, which leaves out their button. */
    onClickTextTranslation: (() -> Unit)?,
    upscalingActive: Boolean,
    /** Whether a page shown now is upscaling, which twinkles the upscaling button's sparkle. */
    upscalingPage: Boolean,
    onClickUpscaling: () -> Unit,
    onClickSettings: () -> Unit,
) {
    val readingModeDescription = stringResource(readingMode.stringRes)
    ReaderChromeBottomBarAction(
        icon = readingMode.icon,
        contentDescription = stringResource(MR.strings.pref_category_reading_mode),
        onClick = onClickReadingMode,
        modifier = Modifier.semantics { stateDescription = readingModeDescription },
    )

    if (showOrientation) {
        val orientationDescription = stringResource(orientation.stringRes)
        ReaderChromeBottomBarAction(
            icon = orientation.icon,
            contentDescription = stringResource(MR.strings.rotation_type),
            onClick = onClickOrientation,
            modifier = Modifier.semantics { stateDescription = orientationDescription },
        )
    }

    ReaderChromeBottomBarAction(
        icon = if (cropEnabled) MaterialSymbols.Rounded.Crop else CustomMaterialSymbols.Rounded.CropOff,
        contentDescription = stringResource(MR.strings.pref_crop_borders),
        onClick = onClickCropBorder,
    )

    if (showAutoScrollToggle) {
        ReaderChromeBottomBarAction(
            icon = if (autoScrollActive) MaterialSymbols.RoundedFilled.Pause else MaterialSymbols.Rounded.PlayArrow,
            contentDescription = stringResource(MR.strings.pref_auto_scroll),
            onClick = onClickAutoScroll,
        )
    }

    if (musicOffered) {
        val musicState = stringResource(if (musicOn) MR.strings.on else MR.strings.off)
        ReaderChromeBottomBarAction(
            icon = if (musicOn) MaterialSymbols.Rounded.MusicNote else MaterialSymbols.Rounded.MusicOff,
            contentDescription = stringResource(MR.strings.pref_chapter_music),
            onClick = onClickMusic,
            modifier = Modifier.semantics { stateDescription = musicState },
            tone = if (musicOn) ContentTone.Primary else ContentTone.Inherit,
        )
    }

    ReaderChromeBottomBarAction(
        icon = MaterialSymbols.AutoMirroredRounded.ViewList,
        contentDescription = stringResource(MR.strings.reader_table_of_contents),
        onClick = onClickChapterNavigation,
    )

    if (onClickTextTranslation != null) {
        val textTranslationState = stringResource(if (textTranslationActive) MR.strings.on else MR.strings.off)
        ReaderChromeBottomBarAction(
            icon = MaterialSymbols.Rounded.Translate,
            contentDescription = stringResource(MR.strings.reader_text_translate),
            onClick = onClickTextTranslation,
            modifier = Modifier.semantics { stateDescription = textTranslationState },
            tone = if (textTranslationActive) ContentTone.Primary else ContentTone.Inherit,
            shortcut = MangaReaderTextShortcuts.Translate,
        )
    }

    val upscalingState = stringResource(if (upscalingActive) MR.strings.on else MR.strings.off)
    ReaderChromeBottomBarAction(
        icon = MaterialSymbols.Rounded.AutoAwesome,
        contentDescription = stringResource(MR.strings.pref_image_upscaling),
        onClick = onClickUpscaling,
        modifier = Modifier.semantics { stateDescription = upscalingState },
        tone = if (upscalingActive) ContentTone.Primary else ContentTone.Inherit,
        // The Appearance tab has it too, so a crowded row leaves it out
        optional = true,
        twinkle = upscalingPage,
    )

    ReaderChromeBottomBarAction(
        icon = MaterialSymbols.Rounded.Settings,
        contentDescription = stringResource(MR.strings.label_settings),
        onClick = onClickSettings,
    )
}
