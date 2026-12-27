package app.katari.sync.server.record

import app.katari.sync.protocol.record.RecordEnvelope
import app.katari.sync.server.storage.ServerStorage

/** Adds records to the end of an account's history, inside the one transaction it is made and [finish]ed in. */
internal class HistoryWriter(private val storage: ServerStorage, private val accountId: Long) {
    private val start = storage.records.sequence(accountId)
    private var chain = checkNotNull(storage.chainAt(accountId, start))

    var sequence = start
        private set

    val wrote: Boolean get() = sequence != start

    /** The sequence [record] is stored with. [replacing] says the account holds a copy of its key already. */
    fun write(record: RecordEnvelope, replacing: Boolean): Long {
        sequence++
        chain = HistoryChain.next(chain, sequence, record.key, record.changeId)
        storage.records.write(accountId, record, sequence, chain, replacing)
        return sequence
    }

    fun finish() {
        if (wrote) storage.records.advanceSequenceTo(accountId, sequence)
    }
}
