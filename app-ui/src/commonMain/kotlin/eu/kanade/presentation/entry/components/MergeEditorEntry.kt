package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

data class MergeEditorEntry(
    val id: Long,
    val entry: Entry,
    val subtitle: String,
    val isRemovable: Boolean = false,
    val isMember: Boolean = false,
    /** Supplied by the merged entry's source, so it can't be moved, removed or made the root. */
    val locked: Boolean = false,
    /** Joins the merge when it is saved, rather than being in it already. */
    val isNew: Boolean = false,
    /** How many titles a merged library entry holds; 1 for a title on its own. */
    val titleCount: Int = 1,
    val titleOverride: String? = null,
    val coverData: Any? = entry,
) {
    val title: String
        get() = titleOverride ?: entry.displayTitle
}

/** Where a merge candidate comes from, how many titles it holds, and whether it joins or already belongs to a merge. */
@Composable
fun mergeEditorSubtitle(entry: MergeEditorEntry): String = listOfNotNull(
    entry.subtitle,
    pluralStringResource(MR.plurals.merge_target_titles, entry.titleCount, entry.titleCount)
        .takeIf { entry.titleCount > 1 },
    stringResource(MR.strings.label_new).takeIf { entry.isNew },
    stringResource(MR.strings.label_member).takeIf { entry.isMember },
).joinToString(" • ")
