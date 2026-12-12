package app.katari.desktop.release

import app.katari.appupdate.AppUpdateError
import app.katari.appupdate.AppUpdateException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.GeneralSecurityException
import java.security.PublicKey
import java.security.Signature
import java.util.Base64

/**
 * A desktop release's `katari-desktop-<version>.update.json`, written by the release workflow's signing job: the
 * SHA-256 of each of the release's package files, signed with a key only that job holds. GitHub's digest of a file
 * proves it arrived intact, not who published it; a release anyone else publishes carries no valid signature.
 *
 * The file holds the signed manifest base64-encoded, so its bytes are checked exactly as they were signed, beside one
 * Ed25519 signature per key the release is signed with. Signing with an old and a new key alike lets a release update
 * versions that trust either.
 */
internal object SignedReleaseManifest {
    const val ALGORITHM = "Ed25519"

    fun fileName(version: String): String = "katari-desktop-$version.update.json"

    /**
     * The SHA-256 the release of [version] signs for its package [file], read from the manifest's [text]. Throws
     * [AppUpdateError.Unsigned] unless one of [trustedKeys] signed it for that very version, so the genuine manifest of
     * an older release, republished under a newer tag, is refused too.
     */
    fun sha256(text: String, version: String, file: String, trustedKeys: List<PublicKey>): String {
        val manifest = try {
            val signed = json.decodeFromString<SignedFile>(text)
            val bytes = Base64.getDecoder().decode(signed.manifest)
            val trusted = trustedKeys.any { key -> signed.signatures.any { isSignedBy(bytes, it, key) } }
            if (trusted) json.decodeFromString<Manifest>(bytes.decodeToString()) else null
        } catch (_: IllegalArgumentException) {
            null
        }
        return manifest
            ?.takeIf { it.version == version }
            ?.files
            ?.find { it.name == file }
            ?.sha256
            ?: throw AppUpdateException(AppUpdateError.Unsigned)
    }

    private fun isSignedBy(bytes: ByteArray, signature: String, key: PublicKey): Boolean = try {
        Signature.getInstance(ALGORITHM).run {
            initVerify(key)
            update(bytes)
            verify(Base64.getDecoder().decode(signature))
        }
    } catch (_: GeneralSecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private class SignedFile(val manifest: String, val signatures: List<String>)

    @Serializable
    private class Manifest(val version: String, val files: List<PackageFile>)

    @Serializable
    private class PackageFile(val name: String, val sha256: String)
}
