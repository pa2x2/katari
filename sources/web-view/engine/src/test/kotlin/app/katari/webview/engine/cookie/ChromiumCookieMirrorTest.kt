package app.katari.webview.engine.cookie

import app.katari.core.common.network.cookie.DesktopCookieStore
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds

class ChromiumCookieMirrorTest {

    @TempDir
    lateinit var directory: Path

    private val store by lazy { DesktopCookieStore(directory) }

    // The store writes its file in the background; one still writing as the test ends races the directory's deletion
    @AfterEach
    fun finishWrites() {
        store.flush()
    }

    // Chromium keeps persistent cookies in its profile on disk; were they kept as it starts, a cookie the app's store
    // removed ("Clear cookies", a server's deletion, a logout) would come back from Chromium into the store.
    @Test
    fun `a cookie Chromium kept from an earlier run doesn't come back after the store removed it`() {
        val site = "https://example.org/".toHttpUrl()
        val kept = Cookie.parse(site, "kept=1; Max-Age=3600")!!
        store.save(listOf(kept))
        val chromium = FakeChromiumCookies().apply {
            setByPage(Cookie.parse(site, "cleared=1; Max-Age=3600")!!.toChromiumCookie())
        }
        val mirror = ChromiumCookieMirror(store)

        mirror.attach(chromium).get(5, TimeUnit.SECONDS)

        runBlocking { mirror.cookiesFor(site) } shouldBe listOf(kept)
        chromium.held.map { it.name } shouldBe listOf("kept")
    }

    // Chromium holds the store's cookies without their expiries, so one the store let expire stayed in Chromium while
    // only pages ran, and their requests sent it: an expired Anubis pass sent before the new one repeated the challenge.
    @Test
    fun `a cookie that expires leaves Chromium at the next read`() {
        val pass = Cookie.Builder()
            .name("pass")
            .value("1")
            .hostOnlyDomain("example.org")
            .expiresAt(System.currentTimeMillis() + EXPIRY_MS)
            .build()
        store.save(listOf(pass))
        val chromium = FakeChromiumCookies()
        val mirror = ChromiumCookieMirror(store)
        mirror.attach(chromium).get(5, TimeUnit.SECONDS)
        chromium.held.map { it.name } shouldBe listOf("pass")

        Thread.sleep(EXPIRY_MS + 500)
        mirror.readBack()

        runBlocking { eventually(5.seconds) { chromium.held shouldBe emptyList() } }
    }

    // A read of a Chromium that crashed holds the mirror while it waits for an answer. The app let go of that Chromium
    // only after the read, by when the next one was attached, and let go of that one: it then failed to start.
    @Test
    fun `a Chromium attached while the lost one is still read keeps following the store`() {
        val site = "https://example.org/".toHttpUrl()
        val crashed = CompletableDeferred<Unit>()
        val reading = CompletableDeferred<Unit>()
        val gaveUp = CompletableDeferred<Unit>()
        val lost = object : ChromiumCookieManager by FakeChromiumCookies() {
            override suspend fun read(): List<ChromiumCookie>? {
                if (!crashed.isCompleted) return emptyList()
                reading.complete(Unit)
                gaveUp.await()
                return null
            }
        }
        val next = FakeChromiumCookies()
        val mirror = ChromiumCookieMirror(store)
        mirror.attach(lost).get(5, TimeUnit.SECONDS)
        crashed.complete(Unit)
        mirror.readBack()
        runBlocking { reading.await() }

        mirror.forget()
        val attached = mirror.attach(next)
        Thread.sleep(200)
        gaveUp.complete(Unit)

        attached.get(5, TimeUnit.SECONDS)
        store.save(listOf(Cookie.parse(site, "later=1; Max-Age=3600")!!))
        runBlocking { eventually(5.seconds) { next.held.map { it.name } shouldBe listOf("later") } }
    }

    private companion object {
        const val EXPIRY_MS = 2_000L
    }
}
