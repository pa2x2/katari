package app.katari.android.work

import androidx.work.workDataOf
import app.katari.core.work.workmanager.RetiredWork
import eu.kanade.tachiyomi.data.backup.create.BackupCreateInput
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreInput
import eu.kanade.tachiyomi.data.library.LibraryUpdateInput
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.backup.model.RestoreOptions
import tachiyomi.domain.storage.DocumentUri

class RetiredWorkerInputsTest {

    @Test
    fun `a backup an older version queued keeps its document, options and profiles`() {
        val queued = workDataOf(
            "is_auto_backup" to false,
            "location_uri" to "content://backups/katari.tachibk",
            "destination" to null,
            "options" to booleanArrayOf(true, false, true, false, true, false, true, false, true),
            "profiles" to longArrayOf(2L, 5L),
        )

        val work = RetiredBackupCreateJob.read(queued, emptySet()).shouldNotBeNull()

        work.kind shouldBe "BackupCreator:manual"
        BackupCreateInput.decode(work.input) shouldBe BackupCreateInput(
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
                profileIds = setOf(2L, 5L),
            ),
        )
        // Automatic backups were queued without input at first
        RetiredBackupCreateJob.read(workDataOf(), emptySet()) shouldBe RetiredWork("BackupCreator")
    }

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

        val work = RetiredBackupRestoreJob.read(queued, emptySet()).shouldNotBeNull()

        BackupRestoreInput.decode(work.input) shouldBe BackupRestoreInput(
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

    @Test
    fun `updates an older version queued keep their scope, profile, automatic mark and place`() {
        val retired = RetiredLibraryUpdateJob(mockk<ActiveProfileProvider> { every { activeProfileId } returns 1L })
        fun inputOf(vararg values: Pair<String, Any?>, tags: Set<String>) =
            LibraryUpdateInput.decode(retired.read(workDataOf(*values), tags).shouldNotBeNull().input)

        inputOf(
            "profile" to 2L,
            "category" to 7L,
            "source" to 1234567890123L,
            "entry_type" to "ANIME",
            "selection" to "selection-1",
            "skipped_of_latest" to true,
            tags = setOf("LibraryUpdate", "LibraryUpdate-auto"),
        ) shouldBe LibraryUpdateInput(
            profileId = 2L,
            automatic = true,
            categoryId = 7L,
            sourceId = 1234567890123L,
            entryType = EntryType.ANIME,
            selectionName = "selection-1",
            skippedOfLatest = true,
        )

        // Queued before there were profiles
        inputOf("category" to 7L, tags = setOf("LibraryUpdate")) shouldBe
            LibraryUpdateInput(profileId = 1L, categoryId = 7L)

        val waiting = setOf("LibraryUpdate", "LibraryUpdate-profile-2", "LibraryUpdate-queued-1700000000000")
        LibraryUpdateInput.profileIdOf(retired.queuedInput(waiting)) shouldBe 2L
        retired.queuedAt(waiting) shouldBe 1_700_000_000_000L
    }
}
