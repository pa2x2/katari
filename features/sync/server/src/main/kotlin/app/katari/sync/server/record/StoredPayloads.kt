package app.katari.sync.server.record

import app.katari.sync.records.RecordFormat
import app.katari.sync.server.storage.ServerStorage

/** What the account's live records written as [format] hold, by their keys. */
internal fun <P : Any> ServerStorage.payloads(accountId: Long, format: RecordFormat<P>): Map<String, P> =
    records.live(accountId, format.name).payloads(format)

/** What those of these that are written as [format] hold, by their keys, but for versions only newer apps write. */
internal fun <P : Any> List<StoredPayload>.payloads(format: RecordFormat<P>): Map<String, P> =
    filter { it.kind == format.name && format.reads(it.kindVersion) }.associate { it.key to format.decode(it.payload) }
