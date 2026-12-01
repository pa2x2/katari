package app.katari.sync.server.device

import app.katari.sync.protocol.version.ProtocolCompatibility
import app.katari.sync.protocol.version.ProtocolVersionRange
import app.katari.sync.server.storage.ServerStorage
import app.katari.sync.server.token.BearerTokens
import io.ktor.util.logging.KtorSimpleLogger
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Devices the server turns away because it doesn't speak their app's sync protocol (D017), which the person running
 * the server otherwise only hears of from the people whose devices stopped syncing. A refusal is tied to a device when
 * the call carries its token: the admin's Accounts page names it until it syncs again, and the log gets one line per
 * device and day. A call without a linked device's token, such as a sign-in, is logged once per protocol version.
 */
class VersionRefusals(
    private val storage: ServerStorage,
    private val supported: ProtocolVersionRange,
    private val clock: Clock,
) {
    private val log = KtorSimpleLogger("app.katari.sync.server.device")

    /** Bounded, since any client can send any number. */
    private val loggedVersions: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    fun note(token: String?, protocol: Int, compatibility: ProtocolCompatibility) {
        val refused = token?.let(BearerTokens::hash)?.let { hash ->
            storage.read {
                storage.devices.byTokenHash(hash)?.takeUnless(Device::isRevoked)?.let { device ->
                    storage.accounts.byId(device.accountId)?.let { device to it.username }
                }
            }
        }
        if (refused == null) {
            if (loggedVersions.size < MAX_LOGGED_VERSIONS && loggedVersions.add(protocol)) {
                log.warn("Refused a device that speaks ${whatToUpdate(protocol, compatibility)}")
            }
            return
        }
        val (device, username) = refused
        val now = clock.now().toEpochMilliseconds()
        val previous = device.versionRefusedAtMillis
        storage.transaction { storage.devices.noteVersionRefused(device.id, protocol, now) }
        if (previous == null || previous / DAY_MILLIS != now / DAY_MILLIS) {
            val description = device.description
            log.warn(
                "Refused $username's device \"${description.name}\" (${description.platform}, " +
                    "${description.appVersion}), which speaks ${whatToUpdate(protocol, compatibility)}",
            )
        }
    }

    /** Devices refused in the last week that haven't synced since. */
    fun recent(): List<VersionRefusedDevice> = storage.read {
        storage.devices.versionRefusedSince(clock.now().toEpochMilliseconds() - RECENT.inWholeMilliseconds)
    }

    private fun whatToUpdate(protocol: Int, compatibility: ProtocolCompatibility): String {
        val update = if (compatibility ==
            ProtocolCompatibility.SERVER_TOO_OLD
        ) {
            "the server"
        } else {
            "Katari on that device"
        }
        return "sync protocol $protocol; this server speaks ${supported.oldest} to ${supported.newest}. Update $update."
    }

    private companion object {
        const val MAX_LOGGED_VERSIONS = 20
        val DAY_MILLIS = 1.days.inWholeMilliseconds
        val RECENT = 7.days
    }
}

/** A device the server refused for its app's sync [protocol], as the admin's Accounts page names it. */
data class VersionRefusedDevice(
    val username: String,
    val name: String,
    val platform: String,
    val protocol: Int,
    val refusedAtMillis: Long,
)
