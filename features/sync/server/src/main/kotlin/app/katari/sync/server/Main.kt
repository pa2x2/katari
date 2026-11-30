package app.katari.sync.server

import app.katari.sync.server.account.PasswordHasher
import app.katari.sync.server.config.ServerConfig
import app.katari.sync.server.config.logSettings
import app.katari.sync.server.recovery.PasswordReset
import app.katari.sync.server.recovery.PasswordResetOutcome
import app.katari.sync.server.storage.DataDirectoryProblem
import app.katari.sync.server.storage.sqlite.SqliteServerStorage
import java.security.SecureRandom
import kotlin.io.path.exists
import kotlin.system.exitProcess

private val USAGE = """Usage:
  katari-sync-server [serve]                 Serve the sync API
  katari-sync-server reset-password <user>   Give an account a new random password and enable it

Configured by the environment variables ${ServerConfig.NAMES.joinToString()}."""

fun main(args: Array<String>) {
    val environment = System.getenv()
    val config = try {
        ServerConfig.fromEnvironment(environment)
    } catch (e: IllegalArgumentException) {
        exit(e.message.orEmpty())
    }
    try {
        when {
            args.isEmpty() || args.contentEquals(arrayOf("serve")) -> {
                logSettings(environment)
                serve(config)
            }
            args.size == 2 && args[0] == "reset-password" -> resetPassword(config, args[1])
            else -> exit(USAGE)
        }
    } catch (e: DataDirectoryProblem) {
        exit(e.message.orEmpty())
    }
}

private fun resetPassword(config: ServerConfig, username: String) {
    if (!config.databaseFile.exists()) exit("No server database at ${config.databaseFile}")
    val random = SecureRandom()
    val outcome = SqliteServerStorage.open(config.databaseFile).use { storage ->
        PasswordReset(storage, PasswordHasher(random = random), random).reset(username)
    }
    when (outcome) {
        is PasswordResetOutcome.Reset -> println("The new password of $username is ${outcome.password}")
        is PasswordResetOutcome.NoSuchAccount -> exit(
            "No account is named $username. " + when (outcome.admins.size) {
                0 -> "The server has no accounts yet: create the admin account on its web page."
                1 -> "The admin account is ${outcome.admins.single()}."
                else -> "The admin accounts are ${outcome.admins.joinToString()}."
            },
        )
    }
}

private fun exit(message: String): Nothing {
    System.err.println(message)
    exitProcess(2)
}
