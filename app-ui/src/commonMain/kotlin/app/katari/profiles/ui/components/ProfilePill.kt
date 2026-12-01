package app.katari.profiles.ui.components

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.surface.AvatarSize
import app.katari.presentation.kit.surface.Pill
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.TextRole
import app.katari.profiles.core.Profile

/**
 * Names the [profile] a setting belongs to after the setting's title, with its avatar, as Settings does for the active
 * profile's settings and Changed on other devices does for each change.
 */
@Composable
fun ProfilePill(profile: Profile) {
    Pill(
        text = profile.name,
        container = SurfaceContainer.SecondaryContainer,
        role = TextRole.Badge,
        leading = { ProfileAvatar(colorSeed = profile.colorSeed, size = AvatarSize.Inline) },
    )
}
