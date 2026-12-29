package app.katari.core.common.web

/**
 * An object on the `window` of an [ExtensionPage]'s documents, whose `postMessage` hands a text to
 * [ExtensionPageEvents.onMessage]. In an isolated world, messages [posted back][ExtensionPageFrame.post] arrive at the
 * object's `onmessage`.
 *
 * @property origins the documents that get the object.
 * @property world the isolated world whose scripts get it, as an [ExtensionPageScript]'s; null for the page's own.
 */
class ExtensionPageListener(
    val name: String,
    val origins: WebOriginRules,
    val world: String?,
)

/**
 * A [text] a script posted to a [listener].
 *
 * @property origin the origin of the frame it came from, `null` as text for a document of none.
 * @property frame the frame; null where the listener is among the page's own scripts, which nothing is sent back to.
 */
class ExtensionPageMessage(
    val listener: ExtensionPageListener,
    val text: String,
    val origin: String,
    val isFromMainFrame: Boolean,
    val frame: ExtensionPageFrame?,
)

/** The frame a message came from, in the document and the isolated world that posted it. Called from any thread. */
interface ExtensionPageFrame {
    /** Hands [text] to the listener's `onmessage`; nothing once the frame shows another document. */
    fun post(text: String)

    /**
     * Runs [script] in the frame's world and hands [result] its value as JSON, `null` as text where it has none, on a
     * thread of the page's own; null where it threw or the frame shows another document.
     */
    fun evaluate(script: String, result: (String?) -> Unit)
}
