package app.katari.sync.server

/** The version the build stamped into the server's jar; a server run from classes, as in tests, has none. */
internal object ServerVersion {
    /** The release this server is, such as `1.1.2`, or null when it was built from source without a jar. */
    val release: String? = ServerVersion::class.java.`package`?.implementationVersion

    val name: String = release ?: "development"
}
