package app.katari.desktop.extension

import app.katari.desktop.di.createDesktopGraph
import app.katari.desktop.storage.DesktopDirectories
import app.katari.desktop.system.desktopSystem

/**
 * The app's own graph over [directories], with the profiles loaded and the extension host started as the app starts
 * them, but no window, display or image loader: for developer tools that run extensions on folders of their own.
 */
suspend fun startHeadlessExtensionHost(directories: DesktopDirectories): ExtensionHostGraph {
    val graph = createDesktopGraph(desktopSystem(), directories)
    val _ = graph.profileManager.loadStartupSnapshot()
    graph.startExtensionHost()
    return graph
}
