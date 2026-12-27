package app.katari.sync.server.web.page.localsource

import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH

/** Where the pictures of the account's titles are, by their content's SHA-256. */
internal const val LOCAL_PICTURES_PATH = "$LOCAL_SOURCE_PATH/pictures"

internal fun localPicturePath(sha256: String): String = "$LOCAL_PICTURES_PATH/$sha256"

/** Under it, each title has its page. */
internal const val LOCAL_TITLES_PATH = "$LOCAL_SOURCE_PATH/titles"

/** [key] is the title's ([app.katari.sync.server.localtitle.StoredLocalTitle.key]). */
internal fun localTitlePath(key: String): String = "$LOCAL_TITLES_PATH/$key"

internal fun deleteLocalTitlePath(key: String): String = "${localTitlePath(key)}/delete"
