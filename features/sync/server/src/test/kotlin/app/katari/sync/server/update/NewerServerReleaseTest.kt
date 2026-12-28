package app.katari.sync.server.update

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NewerServerReleaseTest {

    @Test
    fun `only a nightly hears of nightlies, also once its own release is deleted`() {
        val releases = listOf(
            release("v3.18.0"),
            release("sync-server-v1.7.0-nightly.20120", prerelease = true),
            // Published without GitHub's flag
            release("sync-server-v1.7.0-nightly.20119"),
            release("sync-server-v1.6.1"),
            release("sync-server-v1.6.0"),
        )
        fun offeredTo(runningVersion: String) = newerServerRelease(releases, runningVersion)?.version

        offeredTo("1.6.0") shouldBe "1.6.1"
        offeredTo("1.6.1") shouldBe null
        offeredTo("1.7.0-nightly.9999") shouldBe "1.7.0-nightly.20120"
        offeredTo("1.7.0-nightly.20120") shouldBe null
        newerServerRelease(releases + release("sync-server-v1.7.0"), "1.7.0-nightly.20120")?.version shouldBe "1.7.0"
    }

    private fun release(tag: String, prerelease: Boolean = false) =
        GitHubRelease(tag = tag, draft = false, prerelease = prerelease, page = "https://example.com/$tag")
}
