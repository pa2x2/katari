package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import app.katari.enhancement.api.preset.PlayerShaders
import app.katari.enhancement.ui.panel.PictureEnhancementPanelRows
import app.katari.enhancement.ui.preset.EnhancementPresetStatus
import app.katari.enhancement.ui.status.EnhancementStatusRow
import app.katari.enhancement.ui.user.UserUpscalerPickerDialogs
import app.katari.enhancement.ui.user.rememberUserUpscalerPicker
import app.katari.entry.interactions.settings.PictureEnhancementBindings
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.MessageRow
import app.katari.presentation.kit.theme.ContentTone
import eu.kanade.tachiyomi.ui.video.player.engine.EnhancementBlock
import eu.kanade.tachiyomi.ui.video.player.picture.VideoPictureEnhancement
import eu.kanade.tachiyomi.ui.video.player.picture.VideoShownSize
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.i18n.locale.formatLocale
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat
import kotlin.math.roundToInt

/**
 * The series' upscaling, scaling filter and sharpening in the Picture tab, each change showing as the video plays.
 * Under the upscaling, what it waits for and the scale the video is shown at, known once the video's size is ([shown]);
 * upscaling made for a larger scale than that says so. While [blocked], they show why they can't run.
 */
@Composable
internal fun VideoPlayerPictureEnhancementRows(
    enhancement: VideoPictureEnhancement,
    settings: PictureEnhancementBindings,
    blocked: EnhancementBlock?,
    shown: VideoShownSize?,
) {
    val status by remember(settings) { enhancement.status(settings) }.collectAsState(EnhancementPresetStatus.Off)
    val scope = rememberCoroutineScope()
    val picker = rememberUserUpscalerPicker(enhancement.userUpscalers, enhancement.files)
    UserUpscalerPickerDialogs(picker)
    PictureEnhancementPanelRows(
        catalog = enhancement.catalog,
        work = PlayerShaders::class,
        settings = settings,
        status = status,
        filtersRun = true,
        statusRows = {
            EnhancementStatusRow(
                status = status,
                enhancing = null,
                onDownload = enhancement::download,
                onAddModel = picker.launch,
                onSetUp = { scope.launch { enhancement.catalog.openServerSetup(it) } },
            )
            val shaders = (status as? EnhancementPresetStatus.Models)?.preset?.work as? PlayerShaders
            if (blocked == null && shaders != null && shown != null) ShownScaleRow(shown, shaders.madeForScale)
        },
        unavailable = blocked?.let { stringResource(it.reason) },
    )
}

/** "720p shown at 1080p · ×1.5", or, below the scale the upscaling is made for, a warning that says both. */
@Composable
private fun ShownScaleRow(shown: VideoShownSize, madeForScale: Float) {
    val format = remember { NumberFormat.getNumberInstance(formatLocale()).apply { maximumFractionDigits = 1 } }
    // Rounded as shown, so a scale that reads as the one made for never warns
    val scale = (shown.shownHeight * SCALE_STEPS / shown.videoHeight.toFloat()).roundToInt() / SCALE_STEPS
    val scaleText = "×${format.format(scale)}"
    // Shaders made for any scale run whatever it is, a picture shown smaller than the video's own size included
    val below = madeForScale > 1f && scale < madeForScale
    val text = if (below) {
        stringResource(MR.strings.video_enhancement_below_made_for_scale, "×${format.format(madeForScale)}", scaleText)
    } else {
        val video = "${shown.videoHeight}p"
        joinToLine(
            stringResource(MR.strings.video_enhancement_shown_at, video, "${shown.shownHeight}p"),
            scaleText,
        )
    }
    MessageRow(
        message = { Text(text, tone = if (below) ContentTone.Warning else ContentTone.Inherit) },
        modifier = Modifier.fillMaxWidth(),
    )
}

private const val SCALE_STEPS = 10f
