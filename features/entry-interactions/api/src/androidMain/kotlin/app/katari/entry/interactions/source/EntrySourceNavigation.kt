package app.katari.entry.interactions.source

import android.content.Context
import android.content.Intent
import tachiyomi.core.common.Constants

private const val MAIN_ACTIVITY_CLASS_NAME = "eu.kanade.tachiyomi.ui.main.MainActivity"

/**
 * The main activity's screens a viewer leaves for: its title's details, another title picked at its end, and what fixes
 * a title that can't open.
 */
object EntrySourceNavigation {
    const val ACTION_OPEN_ENTRY = "app.katari.entry.interactions.action.OPEN_ENTRY"
    const val ACTION_OPEN_RELATED_ENTRY = "app.katari.entry.interactions.action.OPEN_RELATED_ENTRY"
    const val ACTION_OPEN_SOURCE_SETTINGS = "app.katari.entry.interactions.action.OPEN_SOURCE_SETTINGS"
    const val EXTRA_SOURCE_ID = "app.katari.entry.interactions.extra.SOURCE_ID"
}

fun Context.openExtensions() {
    startActivity(mainActivityIntent(Constants.SHORTCUT_EXTENSIONS))
}

fun Context.openEntry(entryId: Long) {
    startActivity(mainActivityIntent(EntrySourceNavigation.ACTION_OPEN_ENTRY).putExtra(Constants.ENTRY_EXTRA, entryId))
}

fun Context.openRelatedEntry(entryId: Long) {
    startActivity(
        mainActivityIntent(EntrySourceNavigation.ACTION_OPEN_RELATED_ENTRY).putExtra(Constants.ENTRY_EXTRA, entryId),
    )
}

fun Context.openSourceSettings(sourceId: Long) {
    startActivity(
        mainActivityIntent(EntrySourceNavigation.ACTION_OPEN_SOURCE_SETTINGS)
            .putExtra(EntrySourceNavigation.EXTRA_SOURCE_ID, sourceId),
    )
}

// Clearing the viewer above the main activity, as the app's own shortcuts do.
private fun Context.mainActivityIntent(action: String): Intent = Intent(action)
    .setClassName(packageName, MAIN_ACTIVITY_CLASS_NAME)
    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
