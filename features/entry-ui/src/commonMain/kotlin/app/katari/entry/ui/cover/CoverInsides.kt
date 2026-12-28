package app.katari.entry.ui.cover

import androidx.compose.runtime.staticCompositionLocalOf
import app.katari.presentation.kit.surface.CoverInside
import tachiyomi.domain.entry.model.EntryCover as EntryCoverModel

/** What the covers of titles in the library have inside, which one shows as it opens under the pointer in any grid. */
fun interface CoverInsides {
    /** Null where there is nothing to say, such as for a title with no chapters yet, whose cover stays shut. */
    suspend fun of(cover: EntryCoverModel): CoverInside?
}

/** Null while the setting for covers that open is off. */
val LocalCoverInsides = staticCompositionLocalOf<CoverInsides?> { null }
