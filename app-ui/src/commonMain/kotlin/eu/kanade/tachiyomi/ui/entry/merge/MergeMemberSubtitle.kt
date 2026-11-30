package eu.kanade.tachiyomi.ui.entry.merge

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.merge.EntryMergeEditorEntry
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource

/**
 * The line under [this] in a merge sheet: its source and creator, or that [sourceName] no longer lists it. Shared by the
 * Manage merge sheet and Merge with….
 */
internal fun EntryMergeEditorEntry.mergeMemberSubtitle(context: PlatformContext, sourceName: String): String {
    if (unlisted) return context.stringResource(MR.strings.merge_editor_unlisted, sourceName)
    val creator = entry.author?.takeIf { it.isNotBlank() } ?: entry.artist?.takeIf { it.isNotBlank() }
    return if (creator != null &&
        !creator.equals(sourceName, ignoreCase = true)
    ) {
        "$sourceName • $creator"
    } else {
        sourceName
    }
}
