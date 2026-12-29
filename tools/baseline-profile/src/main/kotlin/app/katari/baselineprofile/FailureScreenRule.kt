package app.katari.baselineprofile

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.platform.io.PlatformTestStorageRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Leaves a picture of the screen a generator failed on, and the hierarchy UiAutomator sees there: something visible in
 * the picture but missing from the hierarchy was drawn and not found, rather than never shown.
 */
class FailureScreenRule : TestWatcher() {
    override fun failed(e: Throwable, description: Description) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val storage = PlatformTestStorageRegistry.getInstance()
        val name = "${description.testClass.simpleName}-failure"
        storage.openOutputFile("$name.png").use { output ->
            instrumentation.uiAutomation.takeScreenshot()?.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        storage.openOutputFile("$name.xml").use(UiDevice.getInstance(instrumentation)::dumpWindowHierarchy)
    }
}
