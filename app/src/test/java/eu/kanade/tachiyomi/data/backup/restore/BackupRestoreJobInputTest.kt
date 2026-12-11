package eu.kanade.tachiyomi.data.backup.restore

import androidx.work.workDataOf
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.backup.model.RestoreOptions
import tachiyomi.domain.storage.DocumentUri

class BackupRestoreJobInputTest {

    @Test
    fun `a restore an older version queued keeps its document, options, profiles and new profile`() {
        val queued = workDataOf(
            "location_uri" to "content://backups/katari.tachibk",
            "sync" to true,
            "options" to booleanArrayOf(true, false, true, false, true),
            "profiles" to arrayOf("a1b2", "c3d4"),
            "roll_back_account" to true,
            "new_profile" to 7L,
        )

        backupRestoreInputOf(queued) shouldBe BackupRestoreInput(
            DocumentUri("content://backups/katari.tachibk"),
            RestoreOptions(
                libraryEntries = true,
                categories = false,
                appSettings = true,
                extensionStores = false,
                sourceSettings = true,
                profileUuids = setOf("a1b2", "c3d4"),
                rollBackAccount = true,
                newProfileId = 7L,
            ),
            sync = true,
        )
    }
}
