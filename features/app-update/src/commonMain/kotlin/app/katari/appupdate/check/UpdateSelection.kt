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
            if (release.draft || !release.tagName.startsWith(tagPrefix)) return@mapNotNull null
            val versionName = release.tagName.removePrefix(tagPrefix)
            val version = ReleaseVersion.parse(versionName) ?: return@mapNotNull null
            val prerelease = release.prerelease || version.isPrerelease
            if (prerelease && channel == AppUpdateChannel.STABLE) return@mapNotNull null
            if (version <= installed) return@mapNotNull null
            Candidate(release, versionName, version, prerelease)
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

private data class Candidate(
    val release: GithubRelease,
    val versionName: String,
    val version: ReleaseVersion,
    val prerelease: Boolean,
)
