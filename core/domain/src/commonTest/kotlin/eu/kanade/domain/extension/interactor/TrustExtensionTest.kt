package eu.kanade.domain.extension.interactor

import app.katari.domain.extension.model.ContentWarning
import app.katari.domain.extension.model.ExtensionStore
import app.katari.domain.extension.model.ExtensionStoreFormat
import app.katari.domain.extension.repository.ExtensionStoreRepository
import eu.kanade.domain.source.service.GlobalSourcePreferences
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstalledForm
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore

class TrustExtensionTest {

    private val added = mutableListOf(ExtensionStore("url", "Store", "S", "key", contact, ExtensionStoreFormat.V2))
    private val repository = mockk<ExtensionStoreRepository> { coEvery { getAll() } answers { added.toList() } }
    private val trust = TrustExtension(GlobalSourcePreferences(InMemoryPreferenceStore()), repository)

    private fun isTrusted(versionCode: Long, key: String = "key") =
        trust.isTrusted("pkg", versionCode, listOf(key), added)

    // Trusting too much here runs code nobody vouched for, and shows nothing
    @Test
    fun `a deleted store leaves only the installed version trusted, not a later one`() = runTest {
        trust.rememberStoreTrust(listOf(installed(versionCode = 1)))
        added.clear()
        trust.rememberStoreTrust(listOf(installed(versionCode = 1)))

        isTrusted(versionCode = 1) shouldBe true
        isTrusted(versionCode = 2) shouldBe false
        isTrusted(versionCode = 1, key = "other") shouldBe false

        // An update from elsewhere
        trust.rememberStoreTrust(listOf(installed(versionCode = 2)))
        isTrusted(versionCode = 1) shouldBe false
        isTrusted(versionCode = 2) shouldBe false
    }

    @Test
    fun `revoking isn't undone by the next load`() = runTest {
        trust.rememberStoreTrust(listOf(installed(versionCode = 1)))
        added.clear()
        trust.revokeAll()
        trust.rememberStoreTrust(listOf(installed(versionCode = 1)))

        isTrusted(versionCode = 1) shouldBe false
    }

    private fun installed(versionCode: Long) = Extension.NotLoaded(
        name = "Extension",
        pkgName = "pkg",
        versionName = "1",
        versionCode = versionCode,
        form = InstalledForm.Package(isShared = false, signatures = listOf("key")),
        contentWarning = ContentWarning.SAFE,
        reason = Extension.NotLoaded.Reason.Filtered,
    )

    private companion object {
        val contact = ExtensionStore.Contact(website = "", discord = null)
    }
}
