package app.katari.sync.server.localtitle

import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.server.record.RecordStore

/** The keys of the account's local titles, also of one whose files came before its own record. */
internal fun RecordStore.localTitleKeys(accountId: Long): Set<String> =
    groupsOf(accountId, LocalTitleRecords.TITLE.name) + groupsOf(accountId, LocalTitleRecords.FILE.name)
