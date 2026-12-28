package eu.kanade.tachiyomi.ui.stats.recap.cover

import androidx.compose.runtime.Immutable
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.toBitmap
import com.materialkolor.hct.Hct
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.score.Score
import eu.kanade.tachiyomi.data.coil.argbPixels
import eu.kanade.tachiyomi.data.coil.readableOnCpu
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entry.model.EntryCover

/**
 * What a cover's colours are used for in a recap, as ARGB ints.
 *
 * @param page the colours worth building a page around, the most characteristic first. Empty for a cover without any,
 *   such as a greyscale scan, or one with only a faint tint, such as grey cloth or aged paper, which a page's palette
 *   would have to exaggerate into a colour the cover doesn't have.
 * @param book the colour the cover is closest to as a whole, for the book drawn in it; it may well be a grey.
 */
@Immutable
data class RecapCoverColors(val page: List<Int>, val book: Int)

/** The colours of [cover], or null when it can't be loaded. */
suspend fun PlatformContext.recapCoverColors(cover: EntryCover): RecapCoverColors? = withIOContext {
    val request = ImageRequest.Builder(this@recapCoverColors)
        .data(cover)
        .size(SAMPLE_SIZE)
        .readableOnCpu()
        .build()
    val bitmap = SingletonImageLoader.get(this@recapCoverColors).execute(request).image?.toBitmap()
        ?: return@withIOContext null
    val amounts = QuantizerCelebi.quantize(bitmap.argbPixels(), MAX_COLORS)
    val scored = Score.score(amounts, desired = PAGE_COLORS, fallbackColorArgb = null)
    RecapCoverColors(
        page = scored.filter { Hct.fromInt(it).chroma >= MIN_CHROMA },
        book = scored.firstOrNull() ?: amounts.maxByOrNull { it.value }?.key ?: return@withIOContext null,
    )
}

private const val SAMPLE_SIZE = 96
private const val MAX_COLORS = 128
private const val PAGE_COLORS = 4
private const val MIN_CHROMA = 16.0
