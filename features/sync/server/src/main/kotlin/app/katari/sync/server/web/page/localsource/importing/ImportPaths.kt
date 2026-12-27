package app.katari.sync.server.web.page.localsource.importing

import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH

/** Shows what can be imported, and takes an [ImportRequest]. */
internal const val IMPORT_TITLES_PATH = "$LOCAL_SOURCE_PATH/import"

/** Answers with the [ImportRow]s of all that was asked for. */
internal const val IMPORT_PROGRESS_PATH = "$IMPORT_TITLES_PATH/progress"

/** What the page is called, on it and where it is opened. */
internal const val IMPORT_TITLES_LABEL = "From the server's folder"

internal const val STOP_IMPORT_PATH = "$IMPORT_TITLES_PATH/stop"
