package app.katari.telemetry

/**
 * A screen that gives telemetry its name rather than its class's, so that a screen each platform shows through a
 * class of its own reports alike on both: Android shows the readers in activities of their own, the desktop app in
 * its window's navigation. An Android activity counts as a shown screen only when it is one; the rest host or pass
 * on to other screens.
 */
interface NamedScreen {
    val shownScreenName: String
}
