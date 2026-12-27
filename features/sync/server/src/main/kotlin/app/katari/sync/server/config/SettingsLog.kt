package app.katari.sync.server.config

import io.ktor.util.logging.KtorSimpleLogger

private const val PREFIX = "KATARI_SYNC_"

/**
 * Logs which settings [environment] sets, so the log of a problem says how the server ran, and warns about every
 * variable that looks like a setting but isn't one, which would otherwise be ignored without a word.
 */
internal fun logSettings(environment: Map<String, String>) {
    val log = KtorSimpleLogger("app.katari.sync.server")
    val variables = environment.filterKeys { it.startsWith(PREFIX) }
    // The image sets these itself, and the startup lines name them.
    val byImage = setOf(ServerConfig.DATA_DIRECTORY, ServerConfig.IMPORT_DIRECTORY)
    val set = variables.filterKeys { it in ServerConfig.NAMES && it !in byImage }
    if (set.isNotEmpty()) log.info("Settings: " + set.entries.joinToString { (name, value) -> "$name=$value" })
    for (name in variables.keys - ServerConfig.NAMES.toSet()) {
        log.warn(
            "$name is not a setting of this server and is ignored. The settings are ${ServerConfig.NAMES.joinToString()}.",
        )
    }
}
