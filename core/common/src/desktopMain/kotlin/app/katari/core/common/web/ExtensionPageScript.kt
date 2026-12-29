package app.katari.core.common.web

/**
 * A script of the app's or an extension's that runs in the documents an [ExtensionPage]'s frames load.
 *
 * @property origins the documents it runs in.
 * @property world the isolated world it runs in, by a name of the extension's: it shares the document with the page's
 * own scripts and nothing else, so they see none of its variables. Scripts and [listeners][ExtensionPageListener] of
 * one world share theirs. Null runs it among the page's own.
 */
class ExtensionPageScript(
    val source: String,
    val origins: WebOriginRules = WebOriginRules.EVERY_SITE,
    val world: String? = null,
    val moment: Moment = Moment.DOCUMENT_START,
) {
    enum class Moment {
        /** Before the document's own scripts. */
        DOCUMENT_START,

        /** Once the document is parsed. */
        DOCUMENT_END,
    }
}
