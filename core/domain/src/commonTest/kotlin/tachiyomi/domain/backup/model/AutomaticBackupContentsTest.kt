package tachiyomi.domain.backup.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AutomaticBackupContentsTest {

    @Test
    fun `contents an older version stored with its ninth flag keep their choices and excluded profiles`() {
        AutomaticBackupContents.decode("1,0,1,0,1,0,1,0,1;2,5") shouldBe AutomaticBackupContents(
            options = BackupOptions(
                libraryEntries = true,
                categories = false,
                chapters = true,
                history = false,
                readEntries = true,
                appSettings = false,
                extensionStores = true,
                sourceSettings = false,
            ),
            excludedProfileIds = setOf(2L, 5L),
        )
    }
}
