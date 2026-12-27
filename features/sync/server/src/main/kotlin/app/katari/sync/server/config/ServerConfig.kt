package app.katari.sync.server.config

import java.nio.file.Path
import kotlin.io.path.Path

/** What the person running the server sets, from environment variables so a container is configured the usual way. */
data class ServerConfig(
    val dataDirectory: Path,
    val host: String,
    val port: Int,
    /** The largest protobuf body the server reads, after decompression. */
    val maxRequestBytes: Long,
    /** [NO_LIMIT] when files of any size are taken. */
    val maxFileBytes: Long,
    /** The largest backup a device or the web page can upload, [NO_LIMIT] when any size is taken. */
    val maxBackupBytes: Long,
    /** The most records one pull page holds; a device asking for more, or for 0, gets this many. */
    val pullPageSize: Int,
    /**
     * How many reverse proxies in front of the server append to X-Forwarded-For; 0 when clients connect directly, so
     * the header, which a client can forge, is ignored.
     */
    val trustedProxies: Int,
    /**
     * The folder admins import titles of their own from, null for none. It may not be there: the image names one that
     * is only once it is mounted.
     */
    val importDirectory: Path?,
    /** Whether the server asks GitHub once a day for a newer release, to tell admins on its web page and in its log. */
    val checkForUpdates: Boolean,
    /** Whether people can look their own titles up on other sites, which the server then sends their words to. */
    val lookUpTitles: Boolean,
) {
    val databaseFile: Path
        get() = dataDirectory.resolve("katari-sync.db")

    companion object {
        /** Every size is within it, but adding to it overflows. */
        const val NO_LIMIT = Long.MAX_VALUE

        const val DATA_DIRECTORY = "KATARI_SYNC_DATA_DIR"
        const val HOST = "KATARI_SYNC_HOST"
        const val PORT = "KATARI_SYNC_PORT"
        const val MAX_REQUEST_BYTES = "KATARI_SYNC_MAX_REQUEST_BYTES"
        const val MAX_FILE_BYTES = "KATARI_SYNC_MAX_FILE_BYTES"
        const val MAX_BACKUP_BYTES = "KATARI_SYNC_MAX_BACKUP_BYTES"
        const val PULL_PAGE_SIZE = "KATARI_SYNC_PULL_PAGE_SIZE"
        const val TRUSTED_PROXIES = "KATARI_SYNC_TRUSTED_PROXIES"
        const val IMPORT_DIRECTORY = "KATARI_SYNC_IMPORT_DIR"
        const val CHECK_FOR_UPDATES = "KATARI_SYNC_CHECK_FOR_UPDATES"
        const val LOOK_UP_TITLES = "KATARI_SYNC_LOOK_UP_TITLES"

        val NAMES = listOf(
            DATA_DIRECTORY,
            HOST,
            PORT,
            MAX_REQUEST_BYTES,
            MAX_FILE_BYTES,
            MAX_BACKUP_BYTES,
            PULL_PAGE_SIZE,
            TRUSTED_PROXIES,
            IMPORT_DIRECTORY,
            CHECK_FOR_UPDATES,
            LOOK_UP_TITLES,
        )

        private const val MEBIBYTE = 1024L * 1024

        /** Fails with a message naming the variable when one is set to something unusable. */
        fun fromEnvironment(environment: Map<String, String> = System.getenv()): ServerConfig {
            fun value(name: String): String? = environment[name]?.trim()?.takeIf(String::isNotEmpty)

            fun number(name: String, default: Long, range: LongRange): Long {
                val text = value(name) ?: return default
                val parsed = text.toLongOrNull()
                require(parsed != null && parsed in range) { "$name must be a whole number in $range, not \"$text\"" }
                return parsed
            }

            fun uploadLimit(name: String, default: Long): Long =
                number(name, default, range = 0L..Long.MAX_VALUE).let { if (it == 0L) NO_LIMIT else it }

            fun switch(name: String, default: Boolean): Boolean {
                val text = value(name) ?: return default
                return requireNotNull(text.toBooleanStrictOrNull()) { "$name must be true or false, not \"$text\"" }
            }

            return ServerConfig(
                dataDirectory = Path(value(DATA_DIRECTORY) ?: "/data"),
                host = value(HOST) ?: "0.0.0.0",
                port = number(PORT, default = 8080, range = 1L..65535).toInt(),
                maxRequestBytes = number(MAX_REQUEST_BYTES, default = 32 * MEBIBYTE, range = MEBIBYTE..Int.MAX_VALUE),
                // An episode or a volume of a local source has no usual size; an account's storage limit bounds them all
                maxFileBytes = uploadLimit(MAX_FILE_BYTES, default = 0),
                // A large library's backup passes the file limit; 512 MiB leaves room for one many times larger.
                maxBackupBytes = uploadLimit(MAX_BACKUP_BYTES, default = 512 * MEBIBYTE),
                // A device applies each page in one transaction, which rewrites every index page its records touch, and
                // a first sync's records are spread over the whole of those indexes: larger pages write each page once
                // for more records, which halved what a device downloading a library wrote.
                pullPageSize = number(PULL_PAGE_SIZE, default = 2000, range = 1L..10_000).toInt(),
                trustedProxies = number(TRUSTED_PROXIES, default = 0, range = 0L..10).toInt(),
                importDirectory = value(IMPORT_DIRECTORY)?.let(::Path),
                checkForUpdates = switch(CHECK_FOR_UPDATES, default = true),
                lookUpTitles = switch(LOOK_UP_TITLES, default = true),
            )
        }
    }
}
