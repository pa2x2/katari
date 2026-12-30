package app.katari.desktop.viewer

import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator

/** A screen that fills the window with what the user reads or watches, which nothing unasked may cover. */
internal interface ViewerScreen : Screen

/** Whether a viewer is open, also under a screen it opened. */
internal val Navigator.hasViewerOpen: Boolean get() = items.any { it is ViewerScreen }
