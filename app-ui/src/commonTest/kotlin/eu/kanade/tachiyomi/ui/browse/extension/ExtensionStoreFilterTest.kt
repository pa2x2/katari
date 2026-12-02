package eu.kanade.tachiyomi.ui.browse.extension

import app.katari.domain.extension.model.ContentWarning
import app.katari.domain.extension.model.ExtensionStore
import app.katari.domain.extension.model.ExtensionStoreFormat
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstalledForm
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ExtensionStoreFilterTest {

    @Test
    fun `disabled stores that are no longer configured do not activate filter`() {
        val configuredStore = extensionStore("configured")
        val filter = ExtensionStoreFilter(
            stores = listOf(configuredStore),
            disabledStoreUrls = setOf("https://removed.invalid/index.json"),
        )

        filter.isActive shouldBe false
        filter.matches(untrustedExtension()) shouldBe true
    }

    // Removing a store left its extensions Untrusted, but any store filter then hid them along with their trust action
    @Test
    fun `an active filter keeps installed extensions that no added store lists`() {
        val shown = extensionStore("shown")
        val hidden = extensionStore("hidden")
        val filter = ExtensionStoreFilter(stores = listOf(shown, hidden), disabledStoreUrls = setOf(hidden.indexUrl))

        filter.isActive shouldBe true
        filter.matches(untrustedExtension()) shouldBe true
        filter.matches(untrustedExtension().copy(store = hidden)) shouldBe false
    }

    // Store chips start from "All": picking one store there must show only it, not hide it as a plain toggle would
    @Test
    fun `picking a store while all show narrows to it, and leaving none shows all again`() {
        val first = extensionStore("first")
        val second = extensionStore("second")
        val third = extensionStore("third")
        val all = ExtensionStoreFilter(stores = listOf(first, second, third))

        val onlyFirst = all.copy(disabledStoreUrls = all.disabledAfterToggling(first))
        onlyFirst.disabledStoreUrls shouldBe setOf(second.indexUrl, third.indexUrl)

        onlyFirst.disabledAfterToggling(first) shouldBe emptySet()
    }

    private fun untrustedExtension() = Extension.NotLoaded(
        name = "Untrusted",
        pkgName = "untrusted.extension",
        versionName = "1.0",
        versionCode = 1L,
        form = InstalledForm.Package(isShared = true, signatures = listOf("signature")),
        contentWarning = ContentWarning.SAFE,
        libVersion = 2.0,
        reason = Extension.NotLoaded.Reason.Untrusted("signature"),
    )

    private fun extensionStore(name: String) = ExtensionStore(
        indexUrl = "https://$name.invalid/index.json",
        name = name,
        badgeLabel = name,
        signingKey = "",
        contact = ExtensionStore.Contact(
            website = "https://$name.invalid",
            discord = null,
        ),
        format = ExtensionStoreFormat.V2,
    )
}
