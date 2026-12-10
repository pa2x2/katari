package app.katari.entry.interactions.reader.settings

import app.katari.entry.viewer.settings.ViewerSettingCodec
import app.katari.entry.viewer.settings.ViewerSettingCodecs
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/** How a reader shows the move to another page that a tap, a key or the wheel asks for, and how a drag moves pages. */
enum class PageTurn(val titleRes: StringResource) {
    /** The page shows at once; a drag still slides the pages. */
    OFF(MR.strings.off),

    SLIDE(MR.strings.page_turn_slide),

    /**
     * The page lifts and turns over as a leaf of a printed book, following a drag. Only pages read left to right or
     * right to left turn so; pages read downwards slide.
     */
    BOOK(MR.strings.page_turn_book),
    ;

    companion object {
        /**
         * Entries keep their override of the switch this choice replaced, under that switch's key, so an override saved
         * as its `true` or `false`, or synced from a device that still has the switch, reads as [SLIDE] or [OFF].
         */
        val codec: ViewerSettingCodec<PageTurn> = ViewerSettingCodecs.codec(
            encode = PageTurn::name,
            decode = { encoded ->
                when (encoded) {
                    "true" -> SLIDE
                    "false" -> OFF
                    else -> entries.firstOrNull { it.name == encoded }
                }
            },
        )
    }
}
