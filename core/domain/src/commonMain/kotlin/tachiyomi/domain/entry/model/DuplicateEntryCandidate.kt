package tachiyomi.domain.entry.model

import androidx.compose.runtime.Immutable

@Immutable
data class DuplicateEntryCandidate(
    val entry: Entry,
    val count: Long,
    val reasons: List<DuplicateMatchReason>,
)
