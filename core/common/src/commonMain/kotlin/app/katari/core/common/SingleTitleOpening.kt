package app.katari.core.common

/** What a tap on a title that is always one chapter opens. */
enum class SingleTitleOpening {
    /** Its reader or player, at once. */
    CONTENT,

    /** Its details page, as a series. */
    DETAILS,
}

internal fun Map<Long, SingleTitleOpening>.toSingleTitleOpeningOverridesPreferenceValue(): String {
    return entries.sortedBy { it.key }.joinToString(";") { (sourceId, opening) -> "$sourceId:${opening.name}" }
}

internal fun String.toSingleTitleOpeningOverrides(): Map<Long, SingleTitleOpening> {
    return split(';').mapNotNull { override ->
        val sourceId = override.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
        val opening = SingleTitleOpening.entries.find { it.name == override.substringAfter(':') }
            ?: return@mapNotNull null
        sourceId to opening
    }.toMap()
}
