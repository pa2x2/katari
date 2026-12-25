package app.katari.appupdate.check

/**
 * Picks the release APK that installs over this build: the one for its distribution and the device's primary ABI,
 * else that distribution's universal APK. Devices whose primary ABI is not built get none, as no APK installs there.
 *
 * Release asset names, as the release workflow publishes them:
 * - `katari-<tag>.apk` and `katari-<abi>-<tag>.apk` for the standard build;
 * - `katari-<tag>-foss.apk` and `katari_foss_<abi>-<tag>.apk` for the FOSS build. Per-ABI FOSS names contain neither
 *   `-foss` nor `-<abi>`, which is how earlier app versions recognise assets, so those versions keep choosing the
 *   universal FOSS APK and the standard per-ABI APKs.
 */
internal fun selectReleaseApk(assets: List<GithubAsset>, isFoss: Boolean, primaryAbi: String): GithubAsset? {
    if (!isReleasedFor(primaryAbi)) return null
    // A release also carries other files, such as the mpv add-on's requirement, which the universal fallback would take.
    val (fossAssets, standardAssets) = assets.filter { it.name.endsWith(".apk") }.partition { it.isFoss() }
    return if (isFoss) {
        fossAssets.find { "$FOSS_ABI_MARKER$primaryAbi-" in it.name }
            ?: fossAssets.find { it.name.endsWith(FOSS_UNIVERSAL_SUFFIX) }
    } else {
        standardAssets.find { "-$primaryAbi-" in it.name }
            ?: standardAssets.find { asset -> ABIS.none { "-$it-" in asset.name } }
    }
}

/** Whether releases carry an APK that installs on a device of [primaryAbi]. */
internal fun isReleasedFor(primaryAbi: String): Boolean = primaryAbi in ABIS

private fun GithubAsset.isFoss() = name.endsWith(FOSS_UNIVERSAL_SUFFIX) || FOSS_ABI_MARKER in name

private const val FOSS_UNIVERSAL_SUFFIX = "-foss.apk"
private const val FOSS_ABI_MARKER = "_foss_"

/** The ABIs of the published APKs; see releasedAbis in app/build.gradle.kts. */
private val ABIS = listOf("arm64-v8a", "armeabi-v7a")
