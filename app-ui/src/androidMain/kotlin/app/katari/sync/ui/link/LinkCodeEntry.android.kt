package app.katari.sync.ui.link

import cafe.adriel.voyager.core.screen.Screen

internal actual val linkCodeScanning: Boolean = true

internal actual fun linkCodeEntryScreen(address: String?): Screen = ScanCodeScreen(typedAddress = address)
