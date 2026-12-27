package app.katari.sync.server.record

import app.katari.sync.records.RecordFormat
import app.katari.sync.server.storage.ServerStorage

/**
 * What the account's live records written as [format] hold, by their keys. One in a version only newer apps write is
 * left out.
 */
internal fun <P : Any> ServerStorage.payloads(accountId: Long, format: RecordFormat<P>): Map<String, P> =
    records.live(accountId, format.name)
        .filter { format.reads(it.kindVersion) }
        .associate { it.key to format.decode(it.payload) }
