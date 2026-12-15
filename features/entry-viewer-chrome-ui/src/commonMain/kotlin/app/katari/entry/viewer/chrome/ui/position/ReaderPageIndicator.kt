package app.katari.entry.viewer.chrome.ui.position

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.AutoAwesome
import app.katari.presentation.kit.content.OutlinedMediaText
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The page's number over the pages, led by a twinkling sparkle while the page [upscales]. Without [showsNumber] only that
 * sparkle shows, so upscaling stays visible while page numbers are turned off.
 */
@Composable
fun ReaderPageIndicator(
    currentPage: Int,
    totalPages: Int,
    modifier: Modifier = Modifier,
    upscales: Boolean = false,
    showsNumber: Boolean = true,
) {
    if (currentPage <= 0 || totalPages <= 0) return
    val number = if (showsNumber) "$currentPage / $totalPages" else ""
    if (number.isEmpty() && !upscales) return
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        OutlinedMediaText(
            text = number,
            icon = if (upscales) MaterialSymbols.Rounded.AutoAwesome else null,
            iconDescription = stringResource(MR.strings.image_enhancement_enhancing_page),
            twinkle = upscales,
        )
    }
}

/** Progress text drawn straight over pages, outlined so it reads on any page. */
@Composable
fun ReaderProgressIndicator(
    text: String,
    modifier: Modifier = Modifier,
) {
    if (text.isBlank()) return

    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        OutlinedMediaText(text = text)
    }
}
