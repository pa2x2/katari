package app.katari.appupdate.check

/** The newest release the app can update to, with the notes of every release since the installed version combined. */
data class AvailableUpdate(
    val release: GithubRelease,
    /** The tag without its prefix, e.g. `1.13.0` or `1.13.0-beta1`. */
    val version: String,
    val prerelease: Boolean,
    val asset: UpdateAsset,
    val notes: UpdateNotes,
) {
    val pageUrl: String get() = release.pageUrl
}
