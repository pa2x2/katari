package app.katari.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import app.katari.baselineprofile.library.CoverServer
import app.katari.baselineprofile.library.SampleLibrary
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @get:Rule
    val failureScreen = FailureScreenRule()

    @get:Rule
    val noErrorDialogs = NoErrorDialogsRule()

    @Test
    fun generate() {
        CoverServer().use {
            SampleLibrary.restore(UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()), TARGET_PACKAGE_NAME)
            rule.collect(TARGET_PACKAGE_NAME) {
                pressHome()
                startActivityAndWait()

                SampleLibrary.browse(device)

                device.waitAndClick(homeTab("updates"))
                device.waitForIdle()

                device.waitAndClick(homeTab("history"))
                device.waitForIdle()

                device.waitAndClick(homeTab("browse"))
                device.waitForIdle()
                device.waitAndClick(By.text("Extensions"))
                device.waitForIdle()

                device.waitAndClick(homeTab("more"))
                device.waitForIdle()
            }
        }
    }
}

// The dock labels only the selected tab, so the others are found by the test tag HomeNavigation gives each tab.
private fun homeTab(name: String): BySelector = By.res("home_tab_$name")
