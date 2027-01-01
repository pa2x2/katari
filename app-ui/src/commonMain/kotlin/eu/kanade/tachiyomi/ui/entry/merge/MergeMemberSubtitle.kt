package eu.kanade.tachiyomi.ui.entry.merge

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.merge.EntryMergeEditorEntry
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.text.joinToLine

/**
 * The line under [this] in the Titles sheet: its source and creator, or that [sourceName] no longer lists it.
 */
internal fun EntryMergeEditorEntry.mergeMemberSubtitle(context: PlatformContext, sourceName: String): String {
    if (unlisted) return context.stringResource(MR.strings.merge_editor_unlisted, sourceName)
    val creator = entry.author?.takeIf { it.isNotBlank() } ?: entry.artist?.takeIf { it.isNotBlank() }
    return if (creator != null &&
        !creator.equals(sourceName, ignoreCase = true)
    ) {
        listOf(sourceName, creator).joinToLine(" • ")
    } else {
        sourceName
    }
}
