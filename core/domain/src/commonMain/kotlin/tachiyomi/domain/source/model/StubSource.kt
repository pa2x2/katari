package tachiyomi.domain.source.model

/** What is known of a source that isn't installed. */
data class StubSource(
    val id: Long,
    val lang: String,
    val name: String,
) {
    private val isInvalid: Boolean = name.isBlank() || lang.isBlank()

    override fun toString(): String =
        if (!isInvalid) "$name (${lang.uppercase()})" else id.toString()

    companion object {
        /** Whether [name] names a source: some backups store the ID as the name, and some no name at all. */
        fun isKnownName(name: String): Boolean = name.isNotBlank() && name.toLongOrNull() == null
    }
}

class SourceNotInstalledException : Exception()
