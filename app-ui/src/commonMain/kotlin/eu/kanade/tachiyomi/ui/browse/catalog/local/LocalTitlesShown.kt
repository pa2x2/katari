package eu.kanade.tachiyomi.ui.browse.catalog.local

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.source.local.server.LocalTitlePlace

/** Which titles Local source's list shows, by where their files are. */
enum class LocalTitlesShown(val label: StringResource) {
    ALL(MR.strings.all),
    ON_SERVER(MR.strings.place_on_server),
    ON_THIS_DEVICE(MR.strings.place_on_this_device),
    ;

    /** [place] is null for a title the server doesn't have. */
    fun includes(place: LocalTitlePlace?): Boolean = when (this) {
        ALL -> true
        ON_SERVER -> place != null
        ON_THIS_DEVICE -> place == null || place.hasFolderHere
    }
}
