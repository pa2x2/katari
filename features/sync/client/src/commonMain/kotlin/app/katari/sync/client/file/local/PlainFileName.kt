package app.katari.sync.client.file.local

/**
 * Whether a name another device sent can name a file here as it stands: one that the app keeps a file under, never a
 * path that reaches outside the folder holding it.
 */
internal fun isPlainFileName(name: String): Boolean = name.isNotBlank() &&
    name.none { it == '/' || it == '\\' || it.code < 0x20 } &&
    name != "." && name != ".."
