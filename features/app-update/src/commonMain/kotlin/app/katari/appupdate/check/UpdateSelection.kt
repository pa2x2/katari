package app.katari.appupdate.check

/**
 * The newest published release of one app on [channel] that is newer than [installedVersion] and carries a file
 * [selectAsset] picks for this build, or null when there is none.
 *
 * The Android and desktop apps release from one repository, so only tags starting with [tagPrefix] belong to the app;
 * the version is the rest of the tag. Drafts never count (GitHub also hides them from anonymous calls). On the stable
 * channel a release is skipped when GitHub flags it as a pre-release or its tag carries a pre-release version, since the
 * release workflow can publish either.
 */
fun selectUpdate(
    releases: List<GithubRelease>,
    tagPrefix: String,
    channel: AppUpdateChannel,
    installedVersion: String,
    selectAsset: (List<GithubAsset>) -> GithubAsset?,
): AvailableUpdate? {
    val installed = ReleaseVersion.parse(installedVersion) ?: return null
    val newer = releases
        .mapNotNull { release ->
            if (release.draft) return@mapNotNull null
            val version = release.versionOf(tagPrefix) ?: return@mapNotNull null
            val prerelease = release.prerelease || version.isPrerelease
            if (!channel.offers(prerelease)) return@mapNotNull null
            if (version <= installed) return@mapNotNull null
            Candidate(release, release.tagName.removePrefix(tagPrefix), version, prerelease)
        }
        .sortedByDescending { it.version }

    val (target, asset) = newer.firstNotNullOfOrNull { candidate ->
        selectAsset(candidate.release.assets)?.let { candidate to it }
    } ?: return null

    return AvailableUpdate(
        release = target.release,
        version = target.versionName,
        prerelease = target.prerelease,
        asset = asset.toUpdateAsset(),
        notes = combineReleaseNotes(
            newer
                .filter { it.version <= target.version }
                .map { cleanReleaseNotes(it.release.body.orEmpty()) },
        ),
    )
}

/**
 * Whether this release is the installed version of the app or an older one. GitHub lists each app's releases newest
 * first, so a list that has one of these has everything [selectUpdate] needs.
 */
fun GithubRelease.isInstalledOrOlder(tagPrefix: String, installedVersion: String): Boolean {
    // Nothing is newer than a version that can't be read, so there is nothing to look further for.
    val installed = ReleaseVersion.parse(installedVersion) ?: return true
    val version = versionOf(tagPrefix) ?: return false
    return version <= installed
}

/** Null for a release of something other than the app. */
private fun GithubRelease.versionOf(tagPrefix: String): ReleaseVersion? =
    if (tagName.startsWith(tagPrefix)) ReleaseVersion.parse(tagName.removePrefix(tagPrefix)) else null

private data class Candidate(
    val release: GithubRelease,
    val versionName: String,
    val version: ReleaseVersion,
    val prerelease: Boolean,
)
