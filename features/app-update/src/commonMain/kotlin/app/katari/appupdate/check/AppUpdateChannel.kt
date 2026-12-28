package app.katari.appupdate.check

enum class AppUpdateChannel {
    /** Releases flagged as pre-releases on GitHub, or tagged with a pre-release version, are never offered. */
    STABLE,

    /** Shown as Nightly. The name is what the setting stores. */
    PRERELEASE,
    ;

    fun offers(prerelease: Boolean): Boolean = this == PRERELEASE || !prerelease
}
