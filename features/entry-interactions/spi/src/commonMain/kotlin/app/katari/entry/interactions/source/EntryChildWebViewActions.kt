package app.katari.entry.interactions.source

import app.katari.core.platform.PlatformContext
import app.katari.core.platform.link.LinkOpener
import app.katari.core.platform.share.LinkSharing

/**
 * The actions a reader or player offers for the web page of the chapter or episode it shows, and what each does.
 * [openWebView] opens the app's web view where the host shows it, with the source's headers and site storage; it is
 * null where the app has no web view, which hides that action. Sharing is offered only where there is a share sheet.
 */
class EntryChildWebViewActions(
    private val linkOpener: LinkOpener,
    private val linkSharing: LinkSharing,
    private val openWebView: ((url: String, title: String?, sourceId: Long) -> Unit)?,
) {
    val offered: List<EntryChildWebViewAction> = buildList {
        if (openWebView != null) add(EntryChildWebViewAction.OPEN_IN_WEB_VIEW)
        add(EntryChildWebViewAction.OPEN_IN_BROWSER)
        if (linkSharing.isAvailable) add(EntryChildWebViewAction.SHARE)
    }

    /** Throws when the web view can't be opened; the browser and the share sheet report their own failures. */
    fun perform(
        context: PlatformContext,
        action: EntryChildWebViewAction,
        resolution: EntryChildWebViewResolution.Available,
        title: String?,
    ) {
        when (action) {
            EntryChildWebViewAction.OPEN_IN_WEB_VIEW ->
                checkNotNull(openWebView) { "This host has no web view" }(resolution.url, title, resolution.sourceId)
            EntryChildWebViewAction.OPEN_IN_BROWSER -> linkOpener.open(context, resolution.url)
            EntryChildWebViewAction.SHARE -> linkSharing.share(context, resolution.url)
        }
    }

    /**
     * Opens a source's sign-in page in the web view; null where the app has none, as a browser's sign-in doesn't reach
     * the app.
     */
    val signInOpener: ((EntrySignInPage) -> Unit)? =
        openWebView?.let { open -> { signIn -> open(signIn.page.url, signIn.sourceName, signIn.page.sourceId) } }

    /** Opens the page in the web view, or in the browser where the app has none. Throws as [perform] does. */
    fun openPage(context: PlatformContext, resolution: EntryChildWebViewResolution.Available, title: String?) {
        val action = if (openWebView != null) {
            EntryChildWebViewAction.OPEN_IN_WEB_VIEW
        } else {
            EntryChildWebViewAction.OPEN_IN_BROWSER
        }
        perform(context, action, resolution, title)
    }
}
