package app.katari.entry.interactions.runtime

import dev.zacsweers.metro.MapKey

/**
 * Keys a provider into a `Map<Long, Provider>` multibinding by the id of the only source it works for. Such a provider
 * takes that source's entries over from the provider of their Entry type.
 */
@MapKey
annotation class SourceIdKey(val value: Long)
