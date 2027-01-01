package eu.kanade.domain.extension.model

/** The order of the installed extensions; each but [NAME] starts with the most or the latest. */
enum class InstalledExtensionSort {
    NAME,
    LIBRARY_TITLES,
    LAST_READ,
    INSTALL_TIME,
}
