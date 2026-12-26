package app.katari.sync.client.kind.localtitle

import app.katari.sync.client.payload.SourceReference
import app.katari.sync.records.localtitle.LocalTitleId
import tachiyomi.domain.source.identity.SourceIdScheme
import tachiyomi.source.local.server.LocalTitleKey

/** The local source as records of its entries name it. */
internal val LOCAL_SOURCE_REFERENCE = SourceReference(SourceIdScheme.LOCAL.key, 0)

/** The title as records name it. */
val LocalTitleKey.id: LocalTitleId get() = LocalTitleId(type, folder)

/** The title as the local source names it; null for a type only a later version of the app has. */
val LocalTitleId.key: LocalTitleKey? get() = entryType?.let { LocalTitleKey(it, folder) }
