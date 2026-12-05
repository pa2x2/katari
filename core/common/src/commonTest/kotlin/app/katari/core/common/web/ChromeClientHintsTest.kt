package app.katari.core.common.web

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChromeClientHintsTest {

    // As Chrome 158 and 157 send them
    @Test
    fun `brands follow the claimed version and the engine's exact version only when it is that Chrome`() {
        val hints = chromeClientHints(userAgent(158), engineVersion = "158.0.8127.42")!!
        assertEquals(
            listOf(
                listOf("Chromium", "158", "158.0.8127.42"),
                listOf("Not.A/Brand", "24", "24.0.0.0"),
                listOf("Google Chrome", "158", "158.0.8127.42"),
            ),
            hints.brands.map { listOf(it.brand, it.majorVersion, it.fullVersion) },
        )

        val olderEngine = chromeClientHints(userAgent(157), engineVersion = "150.0.7871.129")!!
        assertEquals(listOf("Not-A.Brand", "Google Chrome", "Chromium"), olderEngine.brands.map { it.brand })
        assertEquals("157.0.0.0", olderEngine.fullVersion)
    }

    private fun userAgent(major: Int) =
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.0.0 Mobile Safari/537.36"
}
