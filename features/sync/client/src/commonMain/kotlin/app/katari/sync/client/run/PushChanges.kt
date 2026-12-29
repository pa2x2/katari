package app.katari.sync.client.run

import app.katari.sync.client.apply.IncomingRecords
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.file.transfer.FileUploads
import app.katari.sync.client.record.PendingChanges
import app.katari.sync.client.server.SyncServerClient
import app.katari.sync.protocol.push.PushOutcome
import app.katari.sync.protocol.push.PushRequest
import app.katari.sync.protocol.record.RecordEnvelope
import app.katari.sync.protocol.record.SequencedRecord
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Pushes every change waiting to be sent, kinds with parents first ([PendingChanges.kinds]) and each kind's changes in
 * the order they were stored, in chunks of up to [CHUNK_BYTES] (or one larger change alone) that run on from one kind
 * to the next: an edit that changes a few kinds at once goes in a single push. A change keeps its id until the server
 * acknowledges it, and only an acknowledgement marks it sent, so a push retried after its answer was lost is
 * recognised by the server as the one it took (D022) and nothing is stored twice.
 *
 * Records naming custom covers or fonts go after the rest of their chunk, once the server has their files
 * ([FileUploads]); a record whose file waits for Wi-Fi stays unsent with it, holding back nothing else.
 *
 * A push the server says was all it took since the device's position moves the device past it (D064), so a device
 * doesn't pull back what it just sent, such as its whole library after its first sync.
 */
@Inject
class PushChanges(
    private val connection: SyncConnection,
    private val continuity: ServerContinuity,
    private val pending: PendingChanges,
    private val uploads: FileUploads,
    private val incoming: IncomingRecords,
) {
    /**
     * Pushes everything once and returns what it had to leave.
     *
     * A change the server refuses as stale is one to a record another device changed since, so the server's copy is
     * merged and the merged record goes with the next push. The copy comes with the refusal, merged here at once, as no
     * pull may bring it: a deletion marker before the device's position, or one a pull leaving deletions out skipped. A
     * server that predates that leaves it to the pull that follows.
     *
     * A refusal naming no server copy (sequence 0) means the record's last copy was a deletion the server since
     * dropped. On the first push the deletion may not have reached this device yet, which the pull that follows
     * finds out; when it is refused so again after that pull ([afterPull]), the change is pushed as a new record.
     *
     * [onTaken] hears how many records the server took. The files a chunk's records wait for can take far longer to
     * upload than the records themselves, such as a library's custom covers after its server lost them, so
     * [onFiles] hears how many of them are settled, done of total, while they upload.
     */
    suspend fun pushAll(
        client: SyncServerClient,
        afterPull: Boolean,
        onFiles: (done: Long, total: Long) -> Unit = { _, _ -> },
        onTaken: (Int) -> Unit = {},
    ): Left = coroutineScope {
        var stale = false
        var waitsForFiles = false
        // What an answer leaves for the database is done while the next push is on its way, which a first upload
        // otherwise waits on for an eighth of its time; the answer after waits for it, so answers settle in order.
        var settling: Job? = null
        var acknowledged = 0L
        suspend fun push(records: List<RecordEnvelope>) {
            if (records.isEmpty()) return
            val answer = send(client, records, afterPull, acknowledged)
            answer.taken.maxOfOrNull { it.sequence }?.let { acknowledged = maxOf(acknowledged, it) }
            if (answer.stale) stale = true
            onTaken(answer.taken.size)
            settling?.join()
            settling = launch { settle(answer) }
        }
        try {
            val kinds = pending.kinds()
            var last: PendingChanges.Pending? = null
            while (true) {
                val page = nextChunk(kinds, last)
                val chunk = page.map { it.envelope }.throughKindNamingFiles()
                if (chunk.isEmpty()) break
                val (plain, naming) = chunk.partition { it.files.isEmpty() }
                push(plain)
                if (naming.isNotEmpty()) {
                    val files = naming.flatMap { it.files }.distinct()
                    var settled = 0L
                    val waiting = uploads.ensure(client, files) { count ->
                        settled += count
                        onFiles(settled, files.size.toLong())
                    }
                    val ready = naming.filter { it.files.none(waiting::contains) }
                    // Not a file the server is too old for, which no later run could send either
                    if (waiting.any { client.takes(it.category) }) waitsForFiles = true
                    push(ready)
                }
                last = page[chunk.lastIndex]
            }
        } finally {
            // A push that failed still leaves the one before it marked taken, so it isn't sent again
            settling?.join()
        }
        Left(stale, waitsForFiles)
    }

    /**
     * What a push couldn't send: changes refused as [stale], and changes whose files the server doesn't have yet
     * ([waitsForFiles]). Changes recorded while it went on, as those of local titles are, belong to the run asked for
     * with them.
     */
    class Left(val stale: Boolean, val waitsForFiles: Boolean)

    /**
     * These changes through the last of the first kind with one naming a file. Records naming files are pushed after
     * the rest of their chunk, so the chunk ends with their kind; otherwise they would go after kinds that refer to
     * them, such as an entry's chapters.
     */
    private fun List<RecordEnvelope>.throughKindNamingFiles(): List<RecordEnvelope> {
        val kind = firstOrNull { it.files.isNotEmpty() }?.kind ?: return this
        return take(indexOfLast { it.kind == kind } + 1)
    }

    /**
     * The changes of [kinds] after [from] that fit in [CHUNK_BYTES] encoded, and always the first one. They are read
     * [READ_STEP] at a time, so a push reads few that it leaves for the next.
     */
    private suspend fun nextChunk(kinds: List<String>, from: PendingChanges.Pending?): List<PendingChanges.Pending> {
        val chunk = mutableListOf<PendingChanges.Pending>()
        var bytes = 0L
        while (true) {
            val read = pending.after(kinds, chunk.lastOrNull() ?: from, READ_STEP)
            if (read.isEmpty()) return chunk
            read.forEach { change ->
                bytes += change.envelope.encodedSizeAtMost()
                if (bytes > CHUNK_BYTES && chunk.isNotEmpty()) return chunk
                chunk += change
            }
        }
    }

    /**
     * Pushes [records] and moves the device past them when the server took nothing else since its position, before
     * the next push asks from there. That may come before they are marked taken: a run stopped in between pushes them
     * again under the same change ids, which the server answers as taken (D022), or once it forgot those as stale with
     * the copy they made, which merges to nothing new.
     *
     * The answer is checked against the newest copy the server acknowledged earlier in the run ([acknowledged]), which
     * may not be marked taken yet, so a server restored to a copy from before it is still found.
     */
    private suspend fun send(
        client: SyncServerClient,
        records: List<RecordEnvelope>,
        afterPull: Boolean,
        acknowledged: Long,
    ): Answer {
        val state = connection.state()
        val response = client.push(PushRequest(records, after = state.position, afterChain = state.chain))
        continuity.check(response.server, acknowledged)
        val sent = records.associateBy { it.changeId }
        val answer = Answer()
        response.results.forEach { result ->
            val envelope = sent[result.changeId] ?: return@forEach
            when (result.outcome) {
                PushOutcome.ACCEPTED ->
                    answer.taken += PendingChanges.Taken(envelope.key, envelope.changeId, result.sequence)
                PushOutcome.STALE -> {
                    answer.stale = true
                    result.current?.let(answer.current::add)
                    if (afterPull && result.sequence == 0L && envelope.basedOn != 0L) answer.rebase += envelope.key
                }
            }
        }
        if (response.caughtUp) connection.passOwnPush(response.server)
        return answer
    }

    private suspend fun settle(answer: Answer) {
        answer.rebase.forEach { pending.rebase(it) }
        pending.taken(answer.taken)
        if (answer.current.isNotEmpty()) incoming.applyAhead(answer.current)
    }

    /**
     * What one push's answer leaves to do: the changes the server took, the copies it refused changes over, and the
     * changes to push as new records.
     */
    private class Answer {
        val taken = ArrayList<PendingChanges.Taken>()
        val current = ArrayList<SequencedRecord>()
        val rebase = ArrayList<String>()
        var stale = false
    }

    private companion object {
        // Each push is a round trip and a commit on both ends, and a large library's first upload spent most of its
        // time waiting on them at 1,000 records a push. So a push takes as many as fit well under the smallest request
        // limit a server can be given (1 MiB): about 3,000 of a library's usual records, at 200 to 300 bytes each, and
        // up to 8,000 deletions. A lost answer costs little to send again either way.
        const val CHUNK_BYTES = 768L * 1024
        const val READ_STEP = 500L
    }
}
