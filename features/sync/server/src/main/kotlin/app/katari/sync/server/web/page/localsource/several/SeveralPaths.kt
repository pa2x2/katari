package app.katari.sync.server.web.page.localsource.several

import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH

/** Takes [app.katari.sync.server.localtitle.editor.SeveralChanges] and answers with a [SeveralAnswer]. */
internal const val CHANGE_SEVERAL_PATH = "$LOCAL_SOURCE_PATH/several/change"

/** Takes a [SeveralDeletion] and answers with a [SeveralAnswer]. */
internal const val DELETE_SEVERAL_PATH = "$LOCAL_SOURCE_PATH/several/delete"

/** Takes a [SeveralDeletion] and answers with the dialog that asks before it. */
internal const val ASK_TO_DELETE_SEVERAL_PATH = "$DELETE_SEVERAL_PATH/ask"
