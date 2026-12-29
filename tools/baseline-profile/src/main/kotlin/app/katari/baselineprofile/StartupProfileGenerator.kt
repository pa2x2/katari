package app.katari.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import app.katari.baselineprofile.library.CoverServer
import app.katari.baselineprofile.library.SampleLibrary
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class StartupProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @get:Rule
    val failureScreen = FailureScreenRule()

    @get:Rule
    val noErrorDialogs = NoErrorDialogsRule()

    @Test
    fun generate() {
        // Startup opens the library, so it starts on a full one
        CoverServer().use {
            SampleLibrary.restore(UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()), TARGET_PACKAGE_NAME)
            rule.collect(
                packageName = TARGET_PACKAGE_NAME,
                includeInStartupProfile = true,
            ) {
                pressHome()
                startActivityAndWait()
            }
        }
    }
}
