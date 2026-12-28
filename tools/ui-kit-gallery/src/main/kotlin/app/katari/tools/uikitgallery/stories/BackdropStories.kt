package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.LeadTitle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.surface.ArtworkBackdrop
import app.katari.presentation.kit.surface.ArtworkTone
import app.katari.presentation.kit.surface.ScreentoneBackdrop
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens
import kotlin.math.roundToInt

internal val BackdropStories = listOf(
    specimens("backdrops", "Backdrops of a header", "ArtworkBackdrop", "ScreentoneBackdrop") {
        val tone = rememberSampleTone()
        val flat = remember { ArtworkTone(IntArray(1) { 0x808080 }, 1, 1) }
        BackdropSpecimen("ScreentoneBackdrop of a cover") { modifier, end ->
            ScreentoneBackdrop(tone, modifier, end = end)
        }
        BackdropSpecimen("Of a cover all in one shade") { modifier, end ->
            ScreentoneBackdrop(flat, modifier, end = end)
        }
        BackdropSpecimen("Without a cover") { modifier, end -> ScreentoneBackdrop(null, modifier, end = end) }
        BackdropSpecimen("ArtworkBackdrop") { modifier, end ->
            ArtworkBackdrop(modifier, barHeight = KatariTheme.sizes.touchTarget, end = end) { SampleArt(1, it) }
        }
    },
)

@Composable
private fun BackdropSpecimen(label: String, backdrop: @Composable (Modifier, end: (Int) -> Int) -> Unit) {
    Specimen(label, bleeds = true) {
        var top by remember { mutableFloatStateOf(0f) }
        var titleTop by remember { mutableIntStateOf(0) }
        Box(Modifier.onGloballyPositioned { top = it.positionInRoot().y }) {
            backdrop(Modifier.matchParentSize()) { titleTop }
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    IconButton(MaterialSymbols.Rounded.Download, "Download", onClick = {})
                    IconButton(MaterialSymbols.Rounded.Refresh, "Refresh", onClick = {})
                }
                Row(
                    Modifier.fillMaxWidth().padding(KatariTheme.spacing.l),
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    SampleCover(1, Modifier.width(KatariTheme.sizes.artworkLarge * 2))
                    Column(Modifier.onGloballyPositioned { titleTop = (it.positionInRoot().y - top).roundToInt() }) {
                        LeadTitle("Vinland Saga")
                        Text("Evening Star · Ongoing", role = TextRole.Supporting)
                    }
                }
            }
        }
    }
}

@Composable
internal fun rememberSampleTone(): ArtworkTone {
    val cover = rememberSamplePicture()
    return remember(cover) {
        ArtworkTone(IntArray(cover.width * cover.height).also { cover.readPixels(it) }, cover.width, cover.height)
    }
}
