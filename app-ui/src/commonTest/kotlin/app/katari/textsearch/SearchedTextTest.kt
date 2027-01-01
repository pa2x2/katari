package app.katari.textsearch

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SearchedTextTest {

    @Test
    fun `words written apart are found joined, but not together with a part of the next word`() {
        SearchedText("Only on Wi-Fi").match("wifi", allowTypos = false) shouldBe WordMatch.WordStart
        SearchedText("Show it in the menu").match("theme", allowTypos = false) shouldBe null
    }

    @Test
    fun `accents don't matter, but marks that tell words apart in other scripts do`() {
        "Bibliothèque główny İndirmeler".searchWords() shouldBe listOf("bibliotheque", "glowny", "indirmeler")
        "إعدادات مُنزَّلة أخرى".searchWords() shouldBe "اعدادات منزله اخري".searchWords()
        "हिन्दी".searchWords().size shouldBe 1
        SearchedText("ガス").match("カス".searchWords().single(), allowTypos = false) shouldBe null
    }
}
