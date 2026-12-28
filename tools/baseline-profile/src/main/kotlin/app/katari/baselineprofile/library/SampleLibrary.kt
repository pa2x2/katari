package app.katari.baselineprofile.library

import android.content.ComponentName
import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import app.katari.baselineprofile.waitAndClick
import app.katari.baselineprofile.withoutAnimations
import java.util.regex.Pattern

/**
 * Fills the app under test's library with [SampleLibraryBackup] by opening the backup in it and restoring it, as a
 * person restoring a backup file would. Profiles recorded on an empty library leave the library's code out.
 */
internal object SampleLibrary {
    private const val RESTORE_TIMEOUT_MS = 180_000L

    // The button's label counts as enabled even while the button isn't, as it is until the app has read the backup
    private val restoreButton = By.clickable(true).enabled(true).hasDescendant(By.text("Restore"))

    private val anyTitle: Pattern =
        Pattern.compile(SampleLibraryBackup.titles().joinToString("|") { Pattern.quote(it) })

    /** Restores the sample library, whose covers load from [CoverServer], which must be running while it's shown. */
    fun restore(device: UiDevice, packageName: String) {
        val context = InstrumentationRegistry.getInstrumentation().context
        SampleLibraryProvider.backupFile(context)
            .writeBytes(SampleLibraryBackup(CoverServer::url).encode(System.currentTimeMillis()))
        // Restoring reports its end in a notification
        device.executeShellCommand("pm grant $packageName android.permission.POST_NOTIFICATIONS")
        // The library's progress card moves for as long as the restore takes, which can double it without a GPU
        device.withoutAnimations {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, SampleLibraryProvider.uri)
                    .setComponent(ComponentName(packageName, "eu.kanade.tachiyomi.ui.main.MainActivity"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
            )
            device.waitAndClick(restoreButton)
            device.openNotification()
            try {
                checkNotNull(device.wait(Until.findObject(By.text("Restore completed")), RESTORE_TIMEOUT_MS)) {
                    "The sample library didn't finish restoring"
                }
            } finally {
                // Left open, it would hide the app from the next generator
                device.pressBack()
            }
        }
    }

    /** Waits for the library to show sample titles, then scrolls it and switches categories. */
    fun browse(device: UiDevice) {
        // A cover gives its title as its description, for screen readers
        checkNotNull(device.wait(Until.findObject(By.desc(anyTitle)), 30_000)) { "The library shows no sample title" }
        device.flingLibrary()
        device.waitAndClick(By.text("Reading"))
        device.flingLibrary()
        device.waitAndClick(By.text("Finished"))
        device.waitForIdle()
    }

    private fun UiDevice.flingLibrary() {
        // The category row scrolls too; the grid is the tallest
        val grid = findObjects(By.scrollable(true)).maxByOrNull { it.visibleBounds.height() } ?: return
        // Only down: at the top, a fling up pulls to refresh the library
        repeat(3) { grid.fling(Direction.DOWN) }
        waitForIdle()
    }
}
