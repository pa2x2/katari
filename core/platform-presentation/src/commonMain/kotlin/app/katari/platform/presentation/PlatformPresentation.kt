package app.katari.platform.presentation

/**
 * The wording and imagery that differ with what the app runs on and is used with. Shared code reads them here instead
 * of naming a phrase or picture that fits one platform only. A platform picks the set that fits it for each.
 */
class PlatformPresentation(
    val device: DeviceLook,
    val pointer: PointerWording,
    val network: NetworkWording,
)

expect val platformPresentation: PlatformPresentation
