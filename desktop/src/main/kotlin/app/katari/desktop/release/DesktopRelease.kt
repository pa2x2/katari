package app.katari.desktop.release

import app.katari.desktop.application.DesktopBuildInfo
import java.security.KeyFactory
import java.security.PublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Where the desktop app is released: as GitHub releases of the app's repository tagged `desktop-v<version>`, beside the
 * Android app's `v<version>` ones, which name the Android app's own versions.
 */
internal object DesktopRelease {
    const val REPOSITORY = "pa2x2/katari"
    const val TAG_PREFIX = "desktop-v"

    /**
     * The keys a release's [SignedReleaseManifest] must be signed with to update the app, as base64 X.509 public keys.
     * The release workflow signs with each key in its `DESKTOP_UPDATE_KEY` secret and refuses one that isn't a line of
     * this list on its own.
     */
    val updateKeys: List<PublicKey> by lazy {
        listOf(
            "MCowBQYDK2VwAyEAeH1VsjGPRPMHen6XdMKSXWttEN4+0W+M6fHRQvfI18o=",
        ).map { key ->
            KeyFactory.getInstance(SignedReleaseManifest.ALGORITHM)
                .generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(key)))
        }
    }

    /** The GitHub release of the running version. */
    val pageUrl: String
        get() = "https://github.com/$REPOSITORY/releases/tag/$TAG_PREFIX${DesktopBuildInfo.VERSION_NAME}"
}
