package tachiyomi.domain.entry.model

/** What makes a library title look like the same work as another one. */
sealed interface DuplicateMatchReason {
    data object Title : DuplicateMatchReason

    /** Both go by [name], which at least one of them lists beside its own title. */
    data class OtherName(val name: String) : DuplicateMatchReason

    /** Both are the same page of one site, which the site's sources for two languages each open. */
    data object SamePage : DuplicateMatchReason

    data object Description : DuplicateMatchReason

    data object Author : DuplicateMatchReason
}
