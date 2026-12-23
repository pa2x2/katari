package app.katari.entry.interactions.download

data class EntryDownloadOption(
    val key: String,
    val label: String,
    /** Set beside [label], such as which option the title is watched with. */
    val note: String? = null,
    /** About how much one chapter or episode takes with this option; null when the source doesn't tell. */
    val sizeBytes: Long? = null,
)

data class EntryDownloadOptionGroup(
    val key: String,
    val label: String,
    val options: List<EntryDownloadOption>,
    val selectedKey: String? = null,
    /** The option a null [selectedKey] stands for, when nothing picked means an option chosen automatically. */
    val automaticKey: String? = null,
    val defaultLabel: String? = null,
    val required: Boolean = false,
    /** Asks for a pick while a [required] group has none. */
    val missingLabel: String? = null,
    /** Picking another option lists the groups after this one again, with what the picked option offers. */
    val reloadsOptions: Boolean = false,
)

data class EntryDownloadOptions(
    val groups: List<EntryDownloadOptionGroup>,
    /** The source couldn't list the episode's options, so only the groups that don't come from it are offered. */
    val listingFailed: Boolean = false,
    /** Sizes are still being asked for, so one that is missing may yet come. */
    val measuring: Boolean = false,
    /** The room left where downloads go; null when that isn't known. */
    val freeBytes: Long? = null,
)

data class EntryDownloadOptionSelection(
    val values: Map<String, String?>,
)
