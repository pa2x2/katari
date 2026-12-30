package app.katari.sync.client.server

import app.katari.sync.protocol.version.ProtocolCompatibility
import app.katari.sync.protocol.version.ProtocolVersionRange
import app.katari.sync.protocol.version.SyncProtocolVersion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import okhttp3.HttpUrl
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * The oldest protocol version this app still speaks, to a server not updated yet. Newer versions brought only files of
 * more kinds ([app.katari.sync.protocol.file.FileCategory.since]), which wait until the server is updated, and uploads
 * in parts, which go whole instead.
 */
private const val OLDEST_SPOKEN = 3

/** The version this app speaks with a server that takes these: the newest both know, or null when there is none. */
private fun ProtocolVersionRange.spoken(): Int? =
    minOf(newest, SyncProtocolVersion.CURRENT).takeIf { it >= oldest && it >= OLDEST_SPOKEN }

/** Whether this app and a server that takes these versions can sync, and if not, which of them needs an update. */
internal fun ProtocolVersionRange.compatibility(): ProtocolCompatibility =
    if (spoken() != null) ProtocolCompatibility.SUPPORTED else compatibilityOf(SyncProtocolVersion.CURRENT)

/**
 * The protocol version each server is spoken to in: this app's own, until the server says it is behind. An app updates
 * by itself and a server only when whoever runs it does so, so that is common, and most of what syncs doesn't need the
 * newest version.
 */
internal class SpokenVersions {
    private val behind = MutableStateFlow<Map<HttpUrl, Behind>>(emptyMap())

    fun of(server: HttpUrl): Int = behind.value[server]
        // Asked in the app's own version again now and then, as the server may have been updated
        ?.takeIf { Clock.System.now() - it.heardAt < ASKED_AGAIN_AFTER }
        ?.version
        ?: SyncProtocolVersion.CURRENT

    /** [server] said it takes [range]. */
    fun heard(server: HttpUrl, range: ProtocolVersionRange) {
        val spoken = range.spoken()
        behind.update { known ->
            if (spoken == null || spoken == SyncProtocolVersion.CURRENT) {
                known - server
            } else {
                known + (server to Behind(spoken, Clock.System.now()))
            }
        }
    }

    /** [server] took a call in [version]. */
    fun taken(server: HttpUrl, version: Int) {
        if (version == SyncProtocolVersion.CURRENT && server in behind.value) behind.update { it - server }
    }

    fun isBehind(server: HttpUrl): Flow<Boolean> = behind.map { server in it }.distinctUntilChanged()

    private class Behind(val version: Int, val heardAt: Instant)

    private companion object {
        val ASKED_AGAIN_AFTER = 6.hours
    }
}
