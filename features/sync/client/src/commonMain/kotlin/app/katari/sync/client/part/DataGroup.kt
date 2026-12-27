package app.katari.sync.client.part

/**
 * The data a device can choose not to sync, each a set of record kinds. Library and reading progress have none: every
 * other record belongs to a title, so they always sync.
 *
 * A group is synced until the person turns it off, unless it is [offAtFirst]. Devices store their choices by these
 * names and tell them to the account, whose server reads [LOCAL_SOURCE]
 * ([app.katari.sync.records.devicechoice.PublishedChoices.syncsLocalSource]), so a name never changes.
 */
enum class DataGroup(val offAtFirst: Boolean = false) {
    HISTORY,
    STATISTICS,

    /**
     * The choices made for one title: its reader, player, download, translation, scanlator and intro choices, and the
     * subtitles added to its episodes, files included.
     */
    TITLE_CHOICES,
    EXTENSION_REPOSITORIES,

    /** Which extensions each device installed and uninstalled, which the others are offered to do too. */
    INSTALLED_EXTENSIONS,
    FONTS,
    COVERS,

    /** The upscaling models the person added, files included. */
    UPSCALERS,

    /** Categories, what is in them, and the settings that name them. */
    CATEGORIES,

    /**
     * The titles of the local source, with everything recorded of them. Off until turned on: it sends whole files, and
     * without the group a local title is this device's own.
     */
    LOCAL_SOURCE(offAtFirst = true),
}
