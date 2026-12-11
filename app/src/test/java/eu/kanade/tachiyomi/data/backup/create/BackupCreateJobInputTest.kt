package eu.kanade.tachiyomi.data.backup.create

import androidx.work.workDataOf
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.storage.DocumentUri

class BackupCreateJobInputTest {

    @Test
    fun `a backup an older version queued keeps its document, options and profiles`() {
        val queued = workDataOf(
            "is_auto_backup" to false,
            "location_uri" to "content://backups/katari.tachibk",
            "destination" to null,
            "options" to booleanArrayOf(true, false, true, false, true, false, true, false, true),
            "profiles" to longArrayOf(2L, 5L),
        )

        backupCreateInputOf(queued) shouldBe BackupCreateInput(
            BackupTarget.Document(DocumentUri("content://backups/katari.tachibk")),
            BackupOptions(
                libraryEntries = true,
                categories = false,
                chapters = true,
                history = false,
                readEntries = true,
                appSettings = false,
                extensionStores = true,
                sourceSettings = false,
                privateSettings = true,
                profileIds = setOf(2L, 5L),
            ),
        )
    }
}
