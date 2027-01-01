package eu.kanade.tachiyomi.ui.browse.extension.uninstall

import app.katari.sync.client.extension.OtherDeviceExtensions
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.extension.ExtensionManagement
import eu.kanade.tachiyomi.extension.model.Extension
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Uninstalls one extension from the screen that holds this, after [question] where there is something to ask: whether
 * it is to go on the person's other devices too, or whether to uninstall it at all.
 */
@Inject
class ExtensionUninstalls(
    private val extensions: ExtensionManagement,
    private val otherDevices: OtherDeviceExtensions,
) {
    private val _question = MutableStateFlow<UninstallQuestion?>(null)

    /** What [ExtensionUninstallDialog] asks now. */
    val question: StateFlow<UninstallQuestion?> = _question.asStateFlow()

    /** [confirm] is for where nothing else asks first. */
    suspend fun start(extension: Extension.Installed, confirm: Boolean) {
        val devices = otherDevices.devicesWith(extension.pkgName)
        if (confirm || devices.isNotEmpty()) {
            _question.value = UninstallQuestion(extension, devices)
        } else {
            extensions.uninstall(extension)
        }
    }

    suspend fun uninstall(question: UninstallQuestion, everywhere: Boolean) {
        dismiss()
        if (everywhere) otherDevices.removeEverywhere(listOf(question.extension.pkgName))
        extensions.uninstall(question.extension)
    }

    fun dismiss() {
        _question.value = null
    }
}

data class UninstallQuestion(
    val extension: Extension.Installed,
    /** The names of the other devices it can go on too. */
    val otherDevices: List<String>,
)
