package eu.kanade.presentation.more.onboarding

import androidx.compose.runtime.Composable
import app.katari.core.common.platform.OptionalPlatformFacility
import dev.icerock.moko.resources.StringResource

/**
 * The system permissions the first-run guide asks the user to grant, such as Android's to install extensions, post
 * notifications and run without battery optimisation.
 */
@OptionalPlatformFacility
interface OnboardingPermissions {
    /** The permissions in the order the guide lists them, as they stand now. */
    @Composable
    fun rememberRequests(): List<PermissionRequest>
}

data class PermissionRequest(
    val title: StringResource,
    val description: StringResource,
    val granted: Boolean,
    /** Opens the system's prompt or screen that grants the permission. */
    val request: () -> Unit,
)
