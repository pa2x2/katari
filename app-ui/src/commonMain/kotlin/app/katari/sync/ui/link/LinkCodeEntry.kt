package app.katari.sync.ui.link

import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Keyboard
import app.katari.icons.materialsymbols.rounded.QrCodeScanner
import cafe.adriel.voyager.core.screen.Screen
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/** Whether this platform reads a linked device's code with the camera; elsewhere it is typed (D051). */
internal expect val linkCodeScanning: Boolean

/**
 * Where a new device takes a linked device's code: the camera's scanner, or the screen it is typed on, with the
 * server [address] the code is likely for filled in where it is typed.
 */
internal expect fun linkCodeEntryScreen(address: String? = null): Screen

/** The way in with a code, named for how this platform takes it. */
internal val linkCodeEntryLabel: StringResource
    get() = if (linkCodeScanning) MR.strings.sync_action_scan_code else MR.strings.sync_action_enter_code

internal val linkCodeEntryIcon: ImageVector
    get() = if (linkCodeScanning) MaterialSymbols.Rounded.QrCodeScanner else MaterialSymbols.Rounded.Keyboard
