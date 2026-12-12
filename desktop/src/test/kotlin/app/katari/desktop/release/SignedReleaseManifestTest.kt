package app.katari.desktop.release

import app.katari.appupdate.AppUpdateError
import app.katari.appupdate.AppUpdateException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64

class SignedReleaseManifestTest {
    private val releaseKey = keyPair()
    private val nextKey = keyPair()
    private val strangerKey = keyPair()

    @Test
    fun `only a manifest the release key signed for the offered version gives a digest`() {
        val manifest = manifest("1.10.0")
        val genuine = signedFile(manifest, releaseKey)
        sha256(genuine, "1.10.0") shouldBe SHA256

        shouldBeUnsigned { sha256(signedFile(manifest, strangerKey), "1.10.0") }
        // The release key's signature beside another package's digest
        val swapped = genuine.replace(base64(manifest), base64(manifest("1.10.0", sha256 = "cd".repeat(32))))
        shouldBeUnsigned { sha256(swapped, "1.10.0") }
        // The genuine manifest of an older release, republished under a newer tag
        shouldBeUnsigned { sha256(signedFile(manifest("1.9.0"), releaseKey), "1.10.0") }
    }

    @Test
    fun `a release signed with both an old and a new key updates versions that trust either`() {
        val file = signedFile(manifest("1.10.0"), releaseKey, nextKey)

        sha256(file, "1.10.0", trustedKeys = listOf(releaseKey)) shouldBe SHA256
        sha256(file, "1.10.0", trustedKeys = listOf(nextKey)) shouldBe SHA256
    }

    private fun sha256(text: String, version: String, trustedKeys: List<KeyPair> = listOf(releaseKey)): String =
        SignedReleaseManifest.sha256(text, version, APPIMAGE, trustedKeys.map { it.public })

    private fun shouldBeUnsigned(block: () -> String) {
        shouldThrow<AppUpdateException>(block).error shouldBe AppUpdateError.Unsigned
    }

    private fun manifest(version: String, sha256: String = SHA256): String =
        """{"version":"$version","files":[{"name":"$APPIMAGE","sha256":"$sha256"}]}"""

    private fun signedFile(manifest: String, vararg keys: KeyPair): String {
        val bytes = manifest.encodeToByteArray()
        val signatures = keys.joinToString(",") { key ->
            val signature = Signature.getInstance("Ed25519").run {
                initSign(key.private)
                update(bytes)
                sign()
            }
            "\"${Base64.getEncoder().encodeToString(signature)}\""
        }
        return """{"manifest":"${base64(manifest)}","signatures":[$signatures]}"""
    }

    private fun base64(text: String): String = Base64.getEncoder().encodeToString(text.encodeToByteArray())

    private fun keyPair(): KeyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()

    private companion object {
        const val APPIMAGE = "Katari-1.10.0-x86_64.AppImage"
        val SHA256 = "ab".repeat(32)
    }
}
