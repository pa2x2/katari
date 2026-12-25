package app.katari.entry.interactions.download

/** What queued downloads wait for before they go on by themselves. */
enum class EntryDownloadWait {
    StorageGone,
    StorageReadOnly,
    Network,

    /** Online, but over a network that doesn't count as Wi-Fi while downloads are limited to Wi-Fi. */
    Wifi,
}
