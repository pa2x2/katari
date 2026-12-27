package app.katari.appupdate.check

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class UpdateNotesTest {

    @Test
    fun `releases merge into one list per kind in the changelog's order, with an area's lines together`() {
        // Newest first. The newest release has no Changed, so Changed must still land between Added and Fixed.
        val notes = combineReleaseNotes(
            listOf(
                "> Before updating: back up first.\n\n### Added\n\n- **Sync:** Newest sync.\n\n" +
                    "### Fixed\n\n- **Library:** Newest library fix.\n- **Sync:** Newest sync fix.",
                "### Added\n\n- **Library:** Older library.\n\n### Changed\n\n- **Sync:** Older change.\n\n" +
                    "### Fixed\n\n- **Video player:** Older player fix.\n- **Library:** Older library fix.",
            ),
        )

        notes.warnings shouldBe listOf("Before updating: back up first.")
        notes.kinds.map { it.heading } shouldBe listOf("Added", "Changed", "Fixed")
        notes.kinds.last().changes shouldBe listOf(
            Change("Library", "Newest library fix."),
            Change("Library", "Older library fix."),
            Change("Sync", "Newest sync fix."),
            Change("Video player", "Older player fix."),
        )
    }
}
