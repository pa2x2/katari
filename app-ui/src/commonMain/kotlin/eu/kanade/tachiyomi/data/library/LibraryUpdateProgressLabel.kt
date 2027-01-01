package eu.kanade.tachiyomi.data.library

import app.katari.core.platform.PlatformContext
import tachiyomi.domain.library.update.model.LibraryUpdateProgress
import tachiyomi.domain.library.update.model.LibraryUpdateScope
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.text.joinToLine

/** "Updating Reading · 12 / 37 · 3 skipped by rules", worded the same in the library and the shade. */
fun LibraryUpdateProgress.label(context: PlatformContext): String {
    val scopeLabel = scopeName?.let { context.stringResource(MR.strings.updating_named, it) }
        ?: context.stringResource(
            if (scope == LibraryUpdateScope.Selection) {
                MR.strings.updating_selection
            } else {
                MR.strings.updating_library
            },
        )
    return listOfNotNull(
        if (total > 0) {
            joinToLine(scopeLabel, "$completed / $total")
        } else {
            scopeLabel
        },
        skipped.takeIf { it > 0 }?.let {
            context.pluralStringResource(MR.plurals.library_update_skipped_by_rules, it, it)
        },
    )
        .joinToLine()
}
