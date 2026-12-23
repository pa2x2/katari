package eu.kanade.domain.source.interactor

import tachiyomi.domain.source.model.Source

/** A catalogue source left out of the enabled ones: turned off itself ([sourceOff]), with its language, or both. */
data class TurnedOffSource(
    val source: Source,
    val sourceOff: Boolean,
    val languageOff: Boolean,
)
