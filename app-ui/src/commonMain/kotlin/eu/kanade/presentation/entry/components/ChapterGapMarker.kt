package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.katari.presentation.kit.list.MarkerLine
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.theme.KatariPreviewTheme
import app.katari.presentation.kit.theme.KatariTheme
import dev.icerock.moko.resources.PluralsResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource

/** Marks a place in a chapter list with how many chapters it leaves out there, [text] saying why. */
@Composable
internal fun ChapterGapMarker(
    text: PluralsResource,
    count: Int,
    modifier: Modifier = Modifier,
) {
    MarkerLine(
        text = pluralStringResource(text, count = count, count),
        modifier = modifier.padding(
            horizontal = KatariTheme.spacing.contentInset,
            vertical = KatariTheme.spacing.s,
        ),
    )
}

@PreviewLightDark
@Composable
private fun Preview() {
    KatariPreviewTheme {
        Surface {
            ChapterGapMarker(MR.plurals.missing_chapters, count = 42)
        }
    }
}
