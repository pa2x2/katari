package tachiyomi.domain.entry.service.nextupdate

import kotlin.time.Instant

/** What a title's release schedule says about its next release. */
sealed interface ExpectedRelease {
    /** @param at the start of the expected day. */
    data class On(val at: Instant) : ExpectedRelease

    /** Several expected releases never came, so no day is named until there is a new one. */
    data class Stopped(val lastReleaseAt: Instant) : ExpectedRelease
}
