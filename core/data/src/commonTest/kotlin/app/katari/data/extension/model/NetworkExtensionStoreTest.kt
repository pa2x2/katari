package app.katari.data.extension.model

import app.katari.domain.extension.model.ExtensionStore
import app.katari.domain.extension.model.ExtensionStoreFormat
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NetworkExtensionStoreTest {

    @Test
    fun `repository source metadata tolerates future types and legacy or missing metadata`() {
        val current = extensionList(
            extensionLib = "2.0.0",
            supportedEntryTypes = listOf("MANGA", "FUTURE_TYPE", "anime", "book"),
        ).toAvailableExtensions(store).single()
        val legacy = extensionList(extensionLib = "1.6", supportedEntryTypes = emptyList())
            .toAvailableExtensions(store).single()
        val undeclared = extensionList(extensionLib = "2.0.0", supportedEntryTypes = emptyList())
            .toAvailableExtensions(store).single()

        current.sources.single().supportedEntryTypes shouldBe
            setOf(EntryType.MANGA, EntryType.ANIME, EntryType.BOOK)
        legacy.sources.single().supportedEntryTypes shouldBe setOf(EntryType.MANGA)
        undeclared.sources.single().supportedEntryTypes shouldBe null
    }

    @Test
    fun `an extension built with a pre-release library doesn't fail its repository`() {
        val listed = extensionList(extensionLib = "1.7pr1", supportedEntryTypes = emptyList())
            .toAvailableExtensions(store).single()

        listed.libVersionName shouldBe "1.7pr1"
        listed.sources.single().supportedEntryTypes shouldBe setOf(EntryType.MANGA)
    }

    private fun extensionList(
        extensionLib: String,
        supportedEntryTypes: List<String>,
    ) = NetworkExtensionStore.ExtensionList(
        extensions = listOf(
            NetworkExtensionStore.Extension(
                name = "Example",
                packageName = "example.extension",
                resources = NetworkExtensionStore.Resources(
                    apkUrl = "https://example.invalid/example.apk",
                    iconUrl = "https://example.invalid/example.png",
                ),
                extensionLib = extensionLib,
                versionCode = 1L,
                versionName = "$extensionLib.1",
                contentWarning = NetworkExtensionStore.ContentWarning.SAFE,
                sources = listOf(
                    NetworkExtensionStore.Source(
                        id = 1L,
                        name = "Example",
                        language = "en",
                        supportedEntryTypes = supportedEntryTypes,
                    ),
                ),
            ),
        ),
    )

    private companion object {
        val store = ExtensionStore(
            indexUrl = "https://example.invalid/index.json",
            name = "Example",
            badgeLabel = "Example",
            signingKey = "",
            contact = ExtensionStore.Contact(
                website = "https://example.invalid",
                discord = null,
            ),
            format = ExtensionStoreFormat.V2,
        )
    }
}
