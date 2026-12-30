package app.katari.sync.server.backup

import app.katari.sync.protocol.backup.AccountBackup
import app.katari.sync.protocol.backup.BackupKind
import app.katari.sync.server.TestServer
import app.katari.sync.server.activity.DeviceRemover
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class BackupTransfersTest {

    @Test
    fun `a new backup deletes only its own device's oldest past what it keeps, and a removed device's set stays`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val phone = server.device(account)
            val desktop = server.device(account)
            val backups = server.services.backups
            val uploaded = runBlocking { backups.upload(account, ByteReadChannel("uploaded")) }
                .shouldBeInstanceOf<BackupOutcome.Added>().backup
            val desktopOld = server.backUp(account, desktop, madeAt = 1, keep = 2)
            val phoneOldest = server.backUp(account, phone, madeAt = 2, keep = 2)
            val phoneOlder = server.backUp(account, phone, madeAt = 3, keep = 2)
            val phoneNewest = server.backUp(account, phone, madeAt = 4, keep = 2)

            backups.list(account).map { it.id } shouldContainExactly
                listOf(uploaded.id, phoneNewest.id, phoneOlder.id, desktopOld.id)
            backups.download(account, phoneOldest.id).shouldBeNull()

            // Signing in fails once the device is removed
            val phoneId = phone.device.id
            server.services.devices.revoke(account, phoneId, DeviceRemover.OnWeb("admin"))
            backups.list(account).filter { it.device == phoneId }.map { it.id to it.deviceRemoved } shouldBe
                listOf(phoneNewest.id to true, phoneOlder.id to true)
        }
    }

    @Test
    fun `a backup made after the device's clock was put right stays over those made while it was ahead`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val phone = server.device(account)
            val _ = server.backUp(account, phone, madeAt = 100, keep = 2)
            val ahead = server.backUp(account, phone, madeAt = 101, keep = 2)
            val right = server.backUp(account, phone, madeAt = 5, keep = 2)

            server.services.backups.list(account).map { it.id } shouldContainExactly listOf(ahead.id, right.id)
        }
    }

    @Test
    fun `an account never lists, downloads or deletes another account's backups`(@TempDir dataDirectory: Path) {
        TestServer(dataDirectory).use { server ->
            val owner = server.account("owner")
            val backup = server.backUp(owner, server.device(owner), madeAt = 1, keep = 4)
            val other = server.account("other")
            val backups = server.services.backups

            backups.list(other) shouldBe emptyList()
            backups.download(other, backup.id).shouldBeNull()
            backups.delete(other, backup.id) shouldBe false
            backups.download(owner, backup.id).shouldNotBeNull()
        }
    }

    @Test
    fun `a backup that doesn't fit leaves the ones before it, and one that fits by what it replaces is taken`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val phone = server.device(account)
            val old = server.backUp(account, phone, madeAt = 1, keep = 1)
            server.services.storage.accounts.setStorageLimit(account, old.size + 1)

            server.tryBackUp(account, phone, madeAt = 2, keep = 2) shouldBe BackupOutcome.StorageFull
            server.services.backups.list(account).map { it.id } shouldBe listOf(old.id)

            val new = server.backUp(account, phone, madeAt = 3, keep = 1)
            server.services.backups.list(account).map { it.id } shouldBe listOf(new.id)
        }
    }

    @Test
    fun `a backup cut off midway leaves the one it would have replaced`(@TempDir dataDirectory: Path) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val phone = server.device(account)
            val whole = server.backUp(account, phone, madeAt = 1, keep = 1)

            server.tryBackUp(account, phone, madeAt = 2, keep = 1, announcedBytes = 100) shouldBe BackupOutcome.CutOff
            server.services.backups.list(account).map { it.id } shouldBe listOf(whole.id)
        }
    }

    private fun TestServer.backUp(
        account: Long,
        device: TestServer.LinkedTestDevice,
        madeAt: Long,
        keep: Int,
    ): AccountBackup = tryBackUp(account, device, madeAt, keep).shouldBeInstanceOf<BackupOutcome.Added>().backup

    private fun TestServer.tryBackUp(
        account: Long,
        device: TestServer.LinkedTestDevice,
        madeAt: Long,
        keep: Int,
        announcedBytes: Long? = null,
    ): BackupOutcome = runBlocking {
        services.backups.add(
            accountId = account,
            device = device.device.id,
            kind = BackupKind.AUTOMATIC,
            madeAtMillis = madeAt,
            profiles = 1,
            keep = keep,
            announcedBytes = announcedBytes,
            bytes = ByteReadChannel("backup $madeAt"),
        )
    }
}
