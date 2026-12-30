package app.katari.sync.server.record

import app.katari.sync.protocol.error.SyncErrorCode
import app.katari.sync.protocol.pull.PullPage
import app.katari.sync.protocol.pull.PullRequest
import app.katari.sync.server.activity.AccountActivity
import app.katari.sync.server.device.Device
import app.katari.sync.server.storage.ServerStorage

/**
 * Hands out records after a device's position and records how far the device has synced, that position or the one
 * it says it applied up to ([PullRequest.syncedUpTo]), which is what holds back the removal of deletion markers it has
 * not applied.
 *
 * A position past the account's sequence, or one whose history chain differs from the one the device was handed
 * there, is refused as [SyncErrorCode.CURSOR_UNKNOWN]: the device synced with a server that had given out more, or
 * gave its sequences to other changes, so this one lost data or was restored from an old copy (and other devices may
 * have pushed past it since), and the device must resync in full rather than skip or misread what was written here.
 *
 * A pull that leaves out deletions ([PullRequest.liveOnly]) is a download of the whole account from 0, and still hands
 * out the deletions made after it began: a record an earlier page brought may have been deleted since, and its marker
 * replaced it at a sequence a later page reaches. The download's start is kept with the device, and its position holds
 * those markers back until a page hands them out, like any other device's.
 *
 * A position the history chain is no longer kept for, or a pull whose device needs a deletion marker that was dropped,
 * is refused as [SyncErrorCode.CURSOR_EXPIRED]: the first cannot be checked, and the second would miss that deletion.
 * So is a download past 0 that began before the server kept its start, which may have missed some already. A resync
 * after a lost or restored server ([PullRequest.resync]) is never refused for dropped markers, as its device applied
 * those deletions before.
 */
class RecordPull(
    private val storage: ServerStorage,
    private val pageSize: Int,
    private val activity: AccountActivity,
) {
    // The position is checked and taken under the write lock, and the page is read from a snapshot after it without
    // the lock, so pushes and other devices' pulls don't wait for it. Retention keeps everything after a position a
    // device holds, so what the page needs is still there when it is read.
    fun pull(device: Device, request: PullRequest, protocolVersion: Int): PullOutcome =
        when (val position = storage.transaction { take(device, request) }) {
            is Position.Refused -> PullOutcome.Refused(position.code)
            is Position.Held -> storage.read { page(device.accountId, request, position, protocolVersion) }
                .also { outcome ->
                    if (outcome is PullOutcome.Page) activity.received(device, outcome.page.records.map { it.record })
                }
        }

    private fun take(device: Device, request: PullRequest): Position {
        val accountId = device.accountId
        val sequence = storage.records.sequence(accountId)
        if (request.after > sequence) return Position.Refused(SyncErrorCode.CURSOR_UNKNOWN)
        val chainThere = storage.chainAt(accountId, request.after)
            ?: return Position.Refused(SyncErrorCode.CURSOR_EXPIRED)
        if (request.afterChain.isNotEmpty() && request.afterChain != chainThere.toHexString()) {
            return Position.Refused(SyncErrorCode.CURSOR_UNKNOWN)
        }
        val deletionsAfter = deletionsNeededAfter(device, request, sequence)
            ?: return Position.Refused(SyncErrorCode.CURSOR_EXPIRED)
        if (!request.resync && deletionsAfter < storage.records.markersDroppedThrough(accountId)) {
            return Position.Refused(SyncErrorCode.CURSOR_EXPIRED)
        }
        if (request.liveOnly && request.after == 0L) storage.devices.setDownloadStart(device.id, sequence)
        storage.devices.setSyncedUpTo(device.id, request.syncedUpTo ?: request.after)
        return Position.Held(chainThere, deletionsAfter)
    }

    private fun page(
        accountId: Long,
        request: PullRequest,
        position: Position.Held,
        protocolVersion: Int,
    ): PullOutcome {
        // Wiping the account's synced data in between started its history over, which no position before it survives.
        if (!storage.chainAt(accountId, request.after).contentEquals(position.chain)) {
            return PullOutcome.Refused(SyncErrorCode.CURSOR_EXPIRED)
        }
        val sequence = storage.records.sequence(accountId)
        val limit = request.limit.takeIf { it in 1..pageSize } ?: pageSize
        val found = storage.records.page(
            accountId = accountId,
            after = request.after,
            through = sequence,
            limit = limit + 1,
            markersAfter = position.deletionsAfter,
        )
        val hasMore = found.size > limit
        val records = found.take(limit)
        // Sequences between the last record and the account's are copies since replaced or left out, so a complete
        // page moves the device to the account's sequence.
        val nextCursor = if (hasMore) records.last().sequence else sequence
        return PullOutcome.Page(
            PullPage(
                records = records.map { it.readableAt(protocolVersion) },
                nextCursor = nextCursor,
                hasMore = hasMore,
                server = storage.identityOf(accountId),
                nextChain = checkNotNull(storage.chainAt(accountId, nextCursor)).toHexString(),
                keepsSyncedUpTo = true,
                handsOutKinds = true,
            ),
        )
    }

    /**
     * The position after which [device] needs every deletion: its own, and for a download also where the download
     * began, or null for one begun before the server kept that. A download starting from 0 begins at the account's
     * [sequence], as every record deleted before it is a marker at or before it, which deletes nothing the device takes.
     */
    private fun deletionsNeededAfter(device: Device, request: PullRequest, sequence: Long): Long? = when {
        !request.liveOnly -> request.after
        request.after == 0L -> sequence
        else -> device.downloadStart?.let { maxOf(it, request.after) }
    }
}

/** What taking a device's position came to. */
private sealed interface Position {
    data class Refused(val code: SyncErrorCode) : Position

    /**
     * [chain] is the account's history chain at the position, and [deletionsAfter] where the device needs deletions
     * from ([deletionsNeededAfter]).
     */
    class Held(val chain: ByteArray, val deletionsAfter: Long) : Position
}

sealed interface PullOutcome {
    data class Page(val page: PullPage) : PullOutcome

    data class Refused(val code: SyncErrorCode) : PullOutcome
}
