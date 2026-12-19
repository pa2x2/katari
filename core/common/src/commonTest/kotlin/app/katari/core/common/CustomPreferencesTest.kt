package app.katari.core.common

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class CustomPreferencesTest {

    @Test
    fun `legacy browse long press choice becomes first priority and missing actions are appended`() {
        "MANGA_PREVIEW".toBrowseLongPressActionPriority() shouldBe listOf(
            CustomPreferences.BrowseLongPressAction.PREVIEW,
            CustomPreferences.BrowseLongPressAction.OPEN_SERIES,
            CustomPreferences.BrowseLongPressAction.LIBRARY_ACTION,
            CustomPreferences.BrowseLongPressAction.IMMERSIVE,
        )
    }

    @Test
    fun `an action added since the priority was saved comes before the always available library action`() {
        "LIBRARY_ACTION,PREVIEW,IMMERSIVE".toBrowseLongPressActionPriority() shouldBe listOf(
            CustomPreferences.BrowseLongPressAction.OPEN_SERIES,
            CustomPreferences.BrowseLongPressAction.LIBRARY_ACTION,
            CustomPreferences.BrowseLongPressAction.PREVIEW,
            CustomPreferences.BrowseLongPressAction.IMMERSIVE,
        )
    }

    @Test
    fun `browse long press source overrides ignore malformed stored values`() {
        "invalid:IMMERSIVE;30:UNKNOWN;40:PREVIEW".toBrowseLongPressActionOverrides() shouldBe mapOf(
            40L to listOf(
                CustomPreferences.BrowseLongPressAction.PREVIEW,
                CustomPreferences.BrowseLongPressAction.OPEN_SERIES,
                CustomPreferences.BrowseLongPressAction.LIBRARY_ACTION,
                CustomPreferences.BrowseLongPressAction.IMMERSIVE,
            ),
        )
    }
}
