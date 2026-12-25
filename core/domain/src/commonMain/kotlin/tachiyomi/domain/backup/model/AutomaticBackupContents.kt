package tachiyomi.domain.backup.model

/**
 * What automatic backups hold: the parts [options] picks, of every profile but the [excludedProfileIds]. Profiles are
 * left out rather than picked, so a profile added later is backed up until the person unchecks it (D010).
 * [options]' own profile ids are unused.
 */
data class AutomaticBackupContents(
    val options: BackupOptions = BackupOptions(),
    val excludedProfileIds: Set<Long> = emptySet(),
) {
    /** The options for a backup now, when the device has the profiles [profileIds]. */
    fun options(profileIds: Collection<Long>): BackupOptions = options.copy(
        profileIds = if (excludedProfileIds.isEmpty()) null else profileIds.toSet() - excludedProfileIds,
    )

    fun encode(): String = options.asBooleanArray().joinToString(",") { if (it) "1" else "0" } + ";" +
        excludedProfileIds.joinToString(",")

    companion object {
        fun decode(value: String): AutomaticBackupContents {
            val (flags, excluded) = value.split(';', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            val array = flags.split(',').map { it == "1" }.toBooleanArray()
            // More flags than there are options is what older versions stored, not a damaged value
            if (array.size < BackupOptions().asBooleanArray().size) return AutomaticBackupContents()
            return AutomaticBackupContents(
                options = BackupOptions.fromBooleanArray(array, null),
                excludedProfileIds = excluded.split(',').mapNotNull(String::toLongOrNull).toSet(),
            )
        }
    }
}
