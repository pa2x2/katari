package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource

/** A title as the merge sheets show it. */
data class MergeEditorEntry(
    val id: Long,
    val entry: Entry,
    /** Its source, or that its source no longer lists it. */
    val subtitle: String,
    /** How many titles a merged library entry holds; 1 for a title on its own. */
    val titleCount: Int = 1,
    val titleOverride: String? = null,
    val coverData: Any? = entry,
) {
    val title: String
        get() = titleOverride ?: entry.displayTitle
}

/** Where a library entry to merge with comes from, and how many titles it holds. */
@Composable
fun mergeEditorSubtitle(entry: MergeEditorEntry): String = listOfNotNull(
    entry.subtitle,
    pluralStringResource(MR.plurals.merge_target_titles, entry.titleCount, entry.titleCount)
        .takeIf { entry.titleCount > 1 },
).joinToLine(" • ")
