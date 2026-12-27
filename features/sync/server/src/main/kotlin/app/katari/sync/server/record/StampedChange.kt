package app.katari.sync.server.record

import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.records.payload.Stamped

/** This field set to [value] at [now], or as it is where it has that value already, so that nothing counts as edited. */
internal fun <T> Stamped<T>?.changedTo(value: T, now: HybridTimestamp): Stamped<T> =
    if (this != null && this.value == value) this else Stamped(value, now)
