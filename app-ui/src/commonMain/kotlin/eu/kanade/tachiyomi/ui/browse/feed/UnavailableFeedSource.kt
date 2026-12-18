package eu.kanade.tachiyomi.ui.browse.feed

import eu.kanade.domain.source.interactor.TurnedOffSource
import tachiyomi.domain.source.model.Source

/** Why a feed is left out of the feed list until its source is back, which Manage feeds says with a way back. */
sealed interface UnavailableFeedSource {
    val source: Source

    /** Turned off on this profile, itself or with its language; turning it on brings the feed back. */
    data class TurnedOff(val turnedOff: TurnedOffSource) : UnavailableFeedSource {
        override val source: Source
            get() = turnedOff.source
    }

    /** Its extension isn't installed. */
    data class NotInstalled(override val source: Source) : UnavailableFeedSource
}
