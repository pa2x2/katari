package app.katari.icons.mascot

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Pon, Katari's mascot, as the app draws it. The drawings are generated from `assets/mascot`, one object per folder
 * there, and each drawing comes in tones: [PonTones] for a figure or bust, [PonFaceTones] for a head or icon.
 *
 * A drawing keeps the groups the art names for the parts that move in it (`pon-all`, the whole figure, `pon-wave`, …),
 * each with the pivot the art gives it.
 */
object PonFull

/** Pon from the head down to the shoulders. */
object PonBust

/** Pon's head, one for each face. */
object PonHead

/** Pon's head simplified for small sizes: `Pon40` and `Pon24` are named for the size in dp they're drawn for. */
object PonIcon

class PonDrawing(
    val vector: ImageVector,
    /**
     * The band, in [vector]'s viewport units from the top, over which the drawing fades from shown to gone, as a bust
     * does below the chin; null for a drawing that doesn't fade.
     */
    val fade: ClosedFloatingPointRange<Float>?,
)

/** One drawing in the tones for a light and a dark surface, and their grey forms for the Monochrome theme. */
class PonTones(
    private val light: () -> PonDrawing,
    private val dark: () -> PonDrawing,
    private val greyLight: () -> PonDrawing,
    private val greyDark: () -> PonDrawing,
) {
    fun drawing(darkSurface: Boolean, monochrome: Boolean): PonDrawing = when {
        monochrome && darkSurface -> greyDark()
        monochrome -> greyLight()
        darkSurface -> dark()
        else -> light()
    }
}

/** A head in colour, and grey for the Monochrome theme. Heads keep their colours on any surface. */
class PonFaceTones(private val colour: () -> PonDrawing, private val grey: () -> PonDrawing) {
    fun drawing(monochrome: Boolean): PonDrawing = if (monochrome) grey() else colour()
}
