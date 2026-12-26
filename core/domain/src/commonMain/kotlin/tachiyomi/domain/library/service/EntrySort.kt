package tachiyomi.domain.library.service

import tachiyomi.core.common.util.lang.compareToWithCollator
import tachiyomi.domain.util.orderedPresentIds

/** Sorts by [sorting]; items it leaves equal are in their source's order, in the same direction. */
fun <T> entrySortComparator(
    sorting: Long,
    sortDescending: Boolean,
    sortingNumberFlag: Long,
    sortingUploadDateFlag: Long,
    sortingAlphabetFlag: Long,
    numberSelector: (T) -> Double,
    dateUploadSelector: (T) -> Long,
    nameSelector: (T) -> String,
    urlSelector: (T) -> String,
    sourceOrderSelector: (T) -> Long,
): Comparator<T> {
    // Sources list newest first, so the newest has source order 0
    val newestFirst = compareBy(sourceOrderSelector)
    val inSourceOrder = if (sortDescending) newestFirst else newestFirst.reversed()

    return when (sorting) {
        sortingNumberFlag -> Comparator { a, b ->
            val numA = numberSelector(a)
            val numB = numberSelector(b)
            val recognizedA = numA >= 0.0
            val recognizedB = numB >= 0.0
            if (recognizedA != recognizedB) {
                return@Comparator if (recognizedA) -1 else 1
            }

            val numCompare = if (sortDescending) {
                numB.compareTo(numA)
            } else {
                numA.compareTo(numB)
            }
            if (numCompare != 0) numCompare else inSourceOrder.compare(a, b)
        }
        sortingUploadDateFlag -> Comparator { a, b ->
            val dateA = dateUploadSelector(a)
            val dateB = dateUploadSelector(b)
            val hasDateA = dateA > 0L
            val hasDateB = dateB > 0L
            if (hasDateA != hasDateB) {
                return@Comparator if (hasDateA) -1 else 1
            }

            val dateCompare = if (sortDescending) {
                dateB.compareTo(dateA)
            } else {
                dateA.compareTo(dateB)
            }
            if (dateCompare != 0) dateCompare else inSourceOrder.compare(a, b)
        }
        sortingAlphabetFlag -> Comparator { a, b ->
            val nameA = nameSelector(a).ifBlank { urlSelector(a) }
            val nameB = nameSelector(b).ifBlank { urlSelector(b) }
            val nameCompare = if (sortDescending) {
                nameB.compareToWithCollator(nameA)
            } else {
                nameA.compareToWithCollator(nameB)
            }
            if (nameCompare != 0) nameCompare else inSourceOrder.compare(a, b)
        }
        else -> inSourceOrder
    }
}

fun <T> List<T>.groupedByMergedMember(
    mergedIds: List<Long>,
    idSelector: (T) -> Long,
): List<Pair<Long, List<T>>> {
    return mergedIds.orderedPresentIds(this, idSelector)
        .mapNotNull { id ->
            val memberItems = filter { idSelector(it) == id }
            memberItems.takeIf { it.isNotEmpty() }?.let { id to it }
        }
}
