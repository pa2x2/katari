package app.katari.entry.interactions.settings

import androidx.compose.runtime.Composable

/**
 * The Settings page that sets the default subtitle look, over a sample picture. The anime player owns how subtitles
 * look and are drawn, so it provides the whole page; Settings only opens it. [syncHeader] goes above the look's rows: the
 * app's header naming the look with the mark that chooses whether it syncs, which the look's settings do as one.
 */
interface DefaultSubtitleLookPage {
    @Composable
    fun Content(navigateUp: () -> Unit, syncHeader: @Composable () -> Unit)
}
