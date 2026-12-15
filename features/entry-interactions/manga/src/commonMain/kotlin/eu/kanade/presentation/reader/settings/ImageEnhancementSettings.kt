package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import app.katari.core.image.draw.runtimeShadersSupported
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.enhancement.ui.panel.PictureEnhancementPanelRows
import app.katari.enhancement.ui.status.EnhancementStatusRow
import app.katari.enhancement.ui.user.UserUpscalerPickerDialogs
import app.katari.enhancement.ui.user.rememberUserUpscalerPicker
import app.katari.entry.interactions.manga.reader.image.enhancement.ReaderPageEnhancement
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The series' upscaling, with what it waits for, the user's answers included, then its scaling filter and sharpening
 * where runtime shaders run. With [bringIntoView], as the reader bar's upscaling button opens it, the panel scrolls to
 * the upscaling.
 */
@Composable
internal fun ImageEnhancementSettings(
    settings: MangaReaderSettingsBindings,
    enhancement: ReaderPageEnhancement,
    bringIntoView: Boolean,
) {
    val status by enhancement.status.collectAsState()
    val enhancingPage by enhancement.enhancingPage.collectAsState()
    val hold by enhancement.holds.hold.collectAsState()
    val requester = remember { BringIntoViewRequester() }
    if (bringIntoView) LaunchedEffect(Unit) { requester.bringIntoView() }
    val scope = rememberCoroutineScope()
    val picker = rememberUserUpscalerPicker(enhancement.userUpscalers, enhancement.files)
    UserUpscalerPickerDialogs(picker)
    PictureEnhancementPanelRows(
        catalog = enhancement.catalog,
        work = ImageSteps::class,
        settings = settings.pictureEnhancement,
        status = status,
        filtersRun = runtimeShadersSupported,
        statusRows = {
            EnhancementStatusRow(
                status = status,
                enhancing = if (enhancingPage) stringResource(MR.strings.image_enhancement_enhancing_page) else null,
                onDownload = enhancement::download,
                onAddModel = picker::launch,
                onSetUp = { scope.launch { enhancement.catalog.openServerSetup(it) } },
                hold = hold,
                onResolve = enhancement.holds::resolve,
            )
        },
        modifier = Modifier.bringIntoViewRequester(requester),
    )
}
