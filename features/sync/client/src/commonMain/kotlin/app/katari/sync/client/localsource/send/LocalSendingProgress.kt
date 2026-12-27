package app.katari.sync.client.localsource.send

import app.katari.sync.client.file.transfer.FileTransferRule
import app.katari.sync.client.localsource.LocalLibraryTitles
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import tachiyomi.data.DatabaseHandler

/** Files of a title the server didn't take. */
data class RefusedFiles(
    /** That don't fit in what the account can store. */
    val withoutRoom: Int,
    /** The size of the smallest of [withoutRoom], the first to fit once there is room; null when there are none. */
    val smallestWithoutRoom: Long?,
    /** That the server, or a proxy in front of it, takes no file as large as. */
    val tooLarge: Int,
    val bytes: Long,
)

/** How far this device got sending the files of its titles, since it last had none to send. */
data class LocalSending(
    /** With files still to send. */
    val titles: Int,
    val sentBytes: Long,
    /** What was sent and what is left. */
    val totalBytes: Long,
    /** Whether what is left stands still until the device is on Wi-Fi ([FileTransferRule.allowsLocalTitles]). */
    val waitsForWifi: Boolean,
    val held: Map<LocalTitleId, RefusedFiles>,
) {
    val isDone: Boolean get() = titles == 0

    val fraction: Float get() = if (totalBytes == 0L) 1f else (sentBytes.toFloat() / totalBytes).coerceAtMost(1f)

    val percent: Int get() = (fraction * PERCENT).toInt()

    private companion object {
        const val PERCENT = 100
    }
}

/** How far sending got, kept while the app runs: what a file already sent of itself is found again by asking. */
@Inject
@SingleIn(AppScope::class)
class LocalSendingProgress(
    private val handler: DatabaseHandler,
    private val titles: LocalLibraryTitles,
    private val rule: FileTransferRule,
) {
    private val sentBefore = MutableStateFlow(0L)
    private val sentOfCurrent = MutableStateFlow(0L)
    private val held = MutableStateFlow<Map<LocalTitleId, RefusedFiles>>(emptyMap())

    fun changes(): Flow<LocalSending> = combine(
        handler.subscribeToList { sync_local_sourceQueries.unsentTitles() },
        titles.changes(),
        combine(sentBefore, sentOfCurrent, ::Pair),
        rule.allowsLocalTitles(),
        held,
    ) { unsent, titles, (sentWhole, sentOfNow), mayGo, held ->
        val sentTitles = titles.filter { it.isSent }.mapTo(HashSet()) { it.id }
        val left = unsent.filter { LocalTitleId(it.type, it.folder) in sentTitles }
            .associate { LocalTitleId(it.type, it.folder) to it.bytes - (held[it.id]?.bytes ?: 0) }
            .filterValues { it > 0 }
        LocalSending(
            titles = left.size,
            sentBytes = sentWhole + sentOfNow,
            totalBytes = sentWhole + left.values.sum(),
            waitsForWifi = left.isNotEmpty() && !mayGo,
            held = held.filterKeys { it in sentTitles },
        )
    }.distinctUntilChanged()

    /** The files the server didn't take, by title. */
    fun held(): Flow<Map<LocalTitleId, RefusedFiles>> = changes().map { it.held }.distinctUntilChanged()

    internal fun sending(bytes: Long) {
        sentOfCurrent.value = bytes
    }

    internal fun sent(bytes: Long) {
        sentOfCurrent.value = 0
        sentBefore.update { it + bytes }
    }

    /** The titles with a file that fits in [room] now, though it didn't when it was tried. */
    internal fun fitting(room: Long): Set<LocalTitleId> =
        held.value.filterValues { files -> files.smallestWithoutRoom?.let { it <= room } == true }.keys

    internal fun lacksRoom(): Boolean = held.value.values.any { it.withoutRoom > 0 }

    internal fun hold(title: LocalTitleId, files: RefusedFiles?) =
        held.update { if (files == null) it - title else it + (title to files) }

    /** Nothing is left: what is sent from now on counts from the start. */
    internal fun finished() {
        sentBefore.value = 0
        sentOfCurrent.value = 0
    }
}

private val app.katari.sync.data.UnsentTitles.id get() = LocalTitleId(type, folder)
