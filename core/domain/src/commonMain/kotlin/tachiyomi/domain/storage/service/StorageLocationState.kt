package tachiyomi.domain.storage.service

/** Whether the app can keep files in the storage location. */
enum class StorageLocationState {
    NotPicked,

    /** The folder isn't there or can't be opened, such as one on a removed SD card. */
    Gone,

    /** The folder is there, but the app may not write into it. */
    ReadOnly,
    Ready,
}
