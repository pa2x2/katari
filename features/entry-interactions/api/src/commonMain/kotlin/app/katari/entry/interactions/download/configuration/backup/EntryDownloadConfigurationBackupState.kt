package app.katari.entry.interactions.download.configuration.backup

import kotlinx.serialization.Serializable

const val ENTRY_DOWNLOAD_CONFIGURATION_BACKUP_STATE_ID = "entry.download.configuration.backup"
const val ENTRY_DOWNLOAD_CONFIGURATION_BACKUP_SCHEMA_VERSION = 1

@Serializable
data class EntryDownloadConfigurationBackupState(
    val dubKey: String? = null,
    val serverKey: String? = null,
    val streamKey: String? = null,
    val subtitleKey: String? = null,
    val audioKey: String? = null,
    val qualityMode: EntryDownloadConfigurationQualityMode = EntryDownloadConfigurationQualityMode.BALANCED,
    /** The height picked, which stands before [qualityMode]; versions that don't read it restore that. */
    val qualityHeight: Int? = null,
    val updatedAt: Long = 0,
)

@Serializable
enum class EntryDownloadConfigurationQualityMode {
    BEST,
    BALANCED,
    DATA_SAVING,
}
