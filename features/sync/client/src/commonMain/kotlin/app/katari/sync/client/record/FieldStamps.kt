package app.katari.sync.client.record

import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.payload.Stamped
import kotlin.time.Clock

/**
 * The timestamps of the edits the outbox holds for one record: per payload field, the newest edit that touched it.
 * A row inserted or deleted touches every field.
 *
 * With [rewrittenAt], every value the record's row holds counts as an edit made then, whether or not it changed and
 * whatever time the row keeps for it, as an account rollback needs to win over every edit before it. An edit of
 * [EVERY_FIELD_KEPT] sets it too.
 */
class FieldStamps internal constructor(private var rewrittenAt: HybridTimestamp? = null) {
    private val byField = HashMap<Int, HybridTimestamp>()
    private var everyField: HybridTimestamp? = rewrittenAt

    /** The newest edit of the record, or null when the outbox held none for it. */
    var latest: HybridTimestamp? = rewrittenAt
        private set

    internal fun add(fields: Long, stamp: HybridTimestamp) {
        if (fields == EVERY_FIELD || fields == EVERY_FIELD_KEPT) {
            everyField = newer(everyField, stamp)
            if (fields == EVERY_FIELD_KEPT) rewrittenAt = newer(rewrittenAt, stamp)
        } else {
            (1 until Long.SIZE_BITS).filter { fields and (1L shl it) != 0L }.forEach { number ->
                byField[number] = newer(byField[number], stamp)!!
            }
        }
        latest = newer(latest, stamp)
    }

    /**
     * [value] as the record's field [number] now holds it. An unchanged value keeps its timestamp; a changed one
     * takes the newest edit that touched the field, or keeps the old timestamp when no captured edit did (a value
     * every device rewrites alike, such as a migration's).
     */
    fun <T> field(number: Int, value: T, previous: Stamped<T>?): Stamped<T> {
        if (rewrittenAt != null) return Stamped(value, checkNotNull(editedAt(number)))
        if (previous != null && previous.value == value) return previous
        return Stamped(value, editedAt(number) ?: previous?.at ?: Stamped.UNKNOWN_EDIT)
    }

    /**
     * [field] for a row that may lack what the record holds, such as one made here after the record came: a value no
     * captured edit touched is the record's, whatever the row says.
     */
    fun <T> editedField(number: Int, value: T, previous: Stamped<T>?): Stamped<T> =
        if (previous != null && editedAt(number) == null) previous else field(number, value, previous)

    /** The newest edit that touched field [number], whether or not it left the value changed; null for none. */
    fun editedAt(number: Int): HybridTimestamp? = newer(byField[number], everyField)

    /**
     * [field] for a value whose row keeps the time it was last changed, [editedAtMillis] (0 for none), as reading
     * positions do: an edit takes that time instead of the time of the write, so a write that carries an older value
     * along with its time, as a position moved to a renamed chapter or copied by a migration does, doesn't pass for
     * new reading and win over newer reading on other devices. A row with no time takes the write's. A value older
     * than the one the record holds leaves the record's, as merging positions on one device keeps the newer.
     */
    fun <T> fieldEditedAt(
        number: Int,
        value: T,
        previous: Stamped<T>?,
        editedAtMillis: Long,
        device: DeviceId,
    ): Stamped<T> {
        val stamped = field(number, value, previous)
        val captured = editedAt(number)
        if (rewrittenAt != null || captured == null || stamped === previous || editedAtMillis <= 0) return stamped
        val edited = Stamped(value, datedByRow(editedAtMillis, device))
        return if (previous != null && previous.at > edited.at) previous else edited
    }

    /**
     * [fieldEditedAt] for a reading position, which also dates by [editedAtMillis] a position no device saw read
     * while syncing, such as one read before sync was set up: two devices that read in one resource before their first
     * sync keep the position read last, instead of tying. Completion keeps tying there, so that a chapter read on
     * either device stays read ([app.katari.sync.client.merge.latest]).
     */
    fun <T> positionEditedAt(
        number: Int,
        value: T,
        previous: Stamped<T>?,
        editedAtMillis: Long,
        device: DeviceId,
    ): Stamped<T> {
        val stamped = fieldEditedAt(number, value, previous, editedAtMillis, device)
        if (stamped === previous || stamped.at != Stamped.UNKNOWN_EDIT || editedAtMillis <= 0) return stamped
        return Stamped(value, datedByRow(editedAtMillis, device))
    }

    // A time to come, as of reading done while the clock ran ahead, would keep other devices from taking the edit
    private fun datedByRow(editedAtMillis: Long, device: DeviceId) =
        HybridTimestamp(minOf(editedAtMillis, Clock.System.now().toEpochMilliseconds()), 0, device)

    private fun newer(a: HybridTimestamp?, b: HybridTimestamp?): HybridTimestamp? = when {
        a == null -> b
        b == null -> a
        else -> maxOf(a, b)
    }

    companion object {
        /** `sync_outbox.fields` for a row inserted or deleted. */
        const val EVERY_FIELD: Long = -1

        /** `sync_outbox.fields` for a row whose every value counts as an edit, those the record holds already too. */
        const val EVERY_FIELD_KEPT: Long = 1
    }
}
