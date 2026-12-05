package eu.kanade.tachiyomi.data.backup.models

import app.katari.domain.extension.model.ExtensionStore
import app.katari.domain.extension.model.ExtensionStoreFormat
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

@Serializable
class BackupExtensionStore(
    @ProtoNumber(1) var indexUrl: String,
    @ProtoNumber(2) var name: String,
    @ProtoNumber(3) var badgeLabel: String?,
    @ProtoNumber(5) var signingKey: String?,
    @ProtoNumber(4) var contactWebsite: String,
    @ProtoNumber(6) var contactDiscord: String?,
    // Written for app versions before formats, which read only this
    @ProtoNumber(7) var isLegacy: Boolean?,
    @ProtoNumber(8) var extensionListUrl: String?,
    // Absent in backups from before formats, whose isLegacy says it
    @ProtoNumber(9) var format: String? = null,
    @ProtoNumber(10) var iconUrl: String? = null,
)

val backupExtensionStoreMapper = { store: ExtensionStore ->
    BackupExtensionStore(
        indexUrl = store.indexUrl,
        name = store.name,
        badgeLabel = store.badgeLabel,
        signingKey = store.signingKey,
        contactWebsite = store.contact.website,
        contactDiscord = store.contact.discord,
        isLegacy = store.format == ExtensionStoreFormat.LEGACY,
        extensionListUrl = store.extensionListUrl,
        format = store.format.key,
        iconUrl = store.iconUrl,
    )
}

/** The store as restoring it adds it: a backup from before formats says only whether it was a legacy one. */
fun BackupExtensionStore.toExtensionStore() = ExtensionStore(
    indexUrl = indexUrl,
    name = name,
    badgeLabel = badgeLabel ?: name,
    signingKey = signingKey,
    contact = ExtensionStore.Contact(website = contactWebsite, discord = contactDiscord),
    format = format?.let(::ExtensionStoreFormat) ?: when (isLegacy) {
        false -> ExtensionStoreFormat.V2
        else -> ExtensionStoreFormat.LEGACY
    },
    extensionListUrl = extensionListUrl,
    iconUrl = iconUrl,
)
