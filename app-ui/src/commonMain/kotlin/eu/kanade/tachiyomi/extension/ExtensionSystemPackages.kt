package eu.kanade.tachiyomi.extension

import androidx.compose.runtime.Composable
import app.katari.core.common.platform.OptionalPlatformFacility
import app.katari.core.platform.PlatformContext
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.extension.model.Extension

/**
 * What the system itself does for extensions it installs as its own apps, as Android does with apks: their page in the
 * system settings, its permission to install them and its own uninstall prompt.
 */
@OptionalPlatformFacility
interface ExtensionSystemPackages {
    /** Whether the system settings have a page of [extension]'s, which its details then link to. */
    fun hasAppInfo(extension: Extension.Installed): Boolean

    /** Only called while [hasAppInfo]. */
    fun openAppInfo(context: PlatformContext, extension: Extension.Installed)

    /** Whether uninstalling [extension] is up to the system, which asks the user itself; otherwise the app asks first. */
    fun asksBeforeUninstall(extension: Extension.Installed): Boolean

    /**
     * True while the chosen way of installing extensions needs the system's permission to install apps and the app
     * doesn't have it, checked again each time the screen resumes.
     */
    @Composable
    fun isInstallPermissionMissing(): Boolean

    /** Says that the permission is missing, and that pressing the warning asks for it. */
    val installPermissionWarning: StringResource

    /** Only called while [isInstallPermissionMissing]. */
    fun requestInstallPermission(context: PlatformContext)
}
