package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.enhancement.api.provider.runs
import app.katari.enhancement.ui.preset.EnhancementPresetStatus
import app.katari.enhancement.ui.preset.displayName
import app.katari.enhancement.ui.status.ImageEnhancementStatusRow
import app.katari.enhancement.ui.user.UserUpscalerPickerDialogs
import app.katari.enhancement.ui.user.rememberUserUpscalerPicker
import app.katari.entry.interactions.manga.reader.image.enhancement.ReaderPageEnhancement
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The series' upscaling, with what it waits for, the user's answers included. An added model or a server's upscaler
 * this device lacks keeps its chip, chosen but greyed out. With [bringIntoView], as the reader bar's upscaling button opens it, the panel
 * scrolls to it.
 */
@Composable
internal fun ImageEnhancementSettings(
    settings: MangaReaderSettingsBindings,
    enhancement: ReaderPageEnhancement,
    bringIntoView: Boolean,
) {
    val catalog = enhancement.catalog
    val status by enhancement.status.collectAsState()
    val enhancingPage by enhancement.enhancingPage.collectAsState()
    val hold by enhancement.holds.hold.collectAsState()
    val requester = remember { BringIntoViewRequester() }
    if (bringIntoView) LaunchedEffect(Unit) { requester.bringIntoView() }

    val all by catalog.presets.collectAsState()
    val presets = remember(all) { all.filter { it.work is ImageSteps && catalog.runs(it) } }
    val missing = (status as? EnhancementPresetStatus.Unavailable)?.takeIf { it.missing != null }
    val scope = rememberCoroutineScope()
    val off = stringResource(MR.strings.off)
    val picker = rememberUserUpscalerPicker(enhancement.userUpscalers, enhancement.files)
    UserUpscalerPickerDialogs(picker)
    Column(Modifier.bringIntoViewRequester(requester)) {
        ViewerSettingChipsRow(
            title = stringResource(MR.strings.pref_image_upscaling),
            binding = settings.imageEnhancementPreset,
            values = listOf("") + presets.map { it.id.value } + listOfNotNull(missing?.preset),
            label = { id ->
                presets.firstOrNull { it.id.value == id }?.displayName()
                    ?: missing?.missing?.name?.takeIf { id == missing.preset }
                    ?: off
            },
            enabled = { id -> id != missing?.preset },
        )
        ImageEnhancementStatusRow(
            status = status,
            enhancing = if (enhancingPage) stringResource(MR.strings.image_enhancement_enhancing_page) else null,
            onDownload = enhancement::download,
            onAddModel = picker::launch,
            onSetUp = { scope.launch { catalog.openServerSetup(it) } },
            hold = hold,
            onResolve = enhancement.holds::resolve,
        )
    }
}
