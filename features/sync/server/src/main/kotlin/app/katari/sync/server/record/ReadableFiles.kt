package app.katari.sync.server.record

import app.katari.sync.protocol.record.SequencedRecord

/**
 * The record with only the files an app on [protocolVersion] can read. kotlinx protobuf refuses an enum entry it
 * doesn't know, so one reference to a newer file category would fail the app's whole page; a category comes with the
 * kind of record that names it, which such an app keeps unread anyway.
 */
internal fun SequencedRecord.readableAt(protocolVersion: Int): SequencedRecord =
    if (record.files.all { it.category.since <= protocolVersion }) {
        this
    } else {
        copy(record = record.copy(files = record.files.filter { it.category.since <= protocolVersion }))
    }
