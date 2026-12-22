package app.katari.presentation.kit.content

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Fixed geometry of an entry's details screen that the spacing scale has no step for. */
object EntryMetrics {

    /** Preferred width of a page in the preview grid at each preview size; the grid fits as many as the width allows. */
    val previewTileSmall: Dp = 88.dp
    val previewTileMedium: Dp = 112.dp
    val previewTileLarge: Dp = 140.dp
    val previewTileExtraLarge: Dp = 272.dp
}
