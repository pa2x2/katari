package app.katari.extension.compat.webkit

import android.net.Uri
import android.webkit.WebView
import app.katari.core.common.web.ExtensionPageFrame
import app.katari.core.common.web.ExtensionPageListener
import app.katari.core.common.web.ExtensionPageMessage
import app.katari.core.common.web.ExtensionPageScript
import app.katari.core.common.web.ExtensionPages
import app.katari.core.common.web.WebOriginRules
import app.katari.extension.compat.AndroidCompatEnvironment
import org.chromium.support_lib_boundary.ExecuteJavaScriptCallbackBoundaryInterface
import org.chromium.support_lib_boundary.WebMessageListenerBoundaryInterface
import java.lang.reflect.InvocationHandler
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.util.concurrent.Callable

/**
 * What Android's web view offers beyond the SDK's classes, which AndroidX's WebKit library and Keiyoushi's own copy of
 * it reach through Chromium's support library: scripts at a document's start or end, isolated worlds, messages between
 * a page and its extension, and headers for some sites' requests. Each side of it calls the other through an
 * [InvocationHandler], as each has a copy of its interfaces of its own, and asks for the [features][FEATURES] first.
 *
 * Its objects have the names and parameters Chromium's interfaces give their methods; one that isn't here fails by its
 * name.
 */
fun webViewProviderFactory(): InvocationHandler = boundary(ProviderFactory())

/** By Chromium's names; what an extension finds missing here it does without, or says the web view is too old for. */
private val FEATURES = arrayOf(
    "DOCUMENT_START_SCRIPT:1",
    "JS_INJECTION_IN_FRAME_AND_WORLD",
    "WEB_MESSAGE_LISTENER",
    // What a listener's messages come as; one that is no text fails in the page
    "WEB_MESSAGE_ARRAY_BUFFER",
    "MULTI_PROFILE",
    "CUSTOM_REQUEST_HEADERS",
)

private class ProviderFactory {
    fun getSupportedFeatures(): Array<String> = FEATURES

    fun createWebView(view: WebView): InvocationHandler = boundary(Provider(view.webViewPage))
}

private class Provider(private val page: WebViewPage) {
    // Worlds go by their names here, so nothing is told apart by the id
    fun getJavaScriptWorld(name: String): Int = 0

    fun addDocumentStartJavaScript(script: String, allowedOriginRules: Array<String>): InvocationHandler =
        addScript(ExtensionPageScript(script, WebOriginRules.of(allowedOriginRules.asList())))

    fun addJavaScriptOnEvent(
        script: String,
        allowedOriginRules: Array<String>,
        event: Int,
        worldName: String,
    ): InvocationHandler = addScript(
        ExtensionPageScript(
            source = script,
            origins = WebOriginRules.of(allowedOriginRules.asList()),
            world = worldName.ifEmpty { null },
            moment = ExtensionPageScript.Moment.entries[event],
        ),
    )

    private fun addScript(script: ExtensionPageScript): InvocationHandler {
        page.addScript(script)
        return boundary(AddedScript())
    }

    fun addWebMessageListener(name: String, allowedOriginRules: Array<String>, listener: InvocationHandler) =
        addWebMessageListener(name, allowedOriginRules, listener, worldName = "")

    fun addWebMessageListener(
        name: String,
        allowedOriginRules: Array<String>,
        listener: InvocationHandler,
        worldName: String,
    ) {
        val listening = listener.proxied<WebMessageListenerBoundaryInterface>()
        val origins = WebOriginRules.of(allowedOriginRules.asList())
        page.addListener(ExtensionPageListener(name, origins, worldName.ifEmpty { null })) { view, message ->
            listening.onPostMessage(
                view,
                boundary(PostedMessage(message)),
                Uri.parse(message.origin),
                message.isFromMainFrame,
                boundary(ReplyProxy(message.frame)),
            )
        }
    }

    fun getProfile(): InvocationHandler = boundary(Profile(AndroidCompatEnvironment.current().webPages))
}

/** A script an extension added, which stays for as long as its web view does: none removes one. */
private class AddedScript

private class PostedMessage(private val message: ExtensionPageMessage) {
    // Ports go with the messages of a channel, which the host doesn't offer
    fun getPorts(): Array<InvocationHandler> = emptyArray()

    fun getMessagePayload(): InvocationHandler = boundary(Text(message.text))

    private class Text(private val text: String) {
        // The first of Chromium's types, a string
        fun getType(): Int = 0

        fun getAsString(): String = text
    }
}

private class ReplyProxy(private val frame: ExtensionPageFrame?) {
    private var peer: Any? = null

    fun postMessage(message: String) = answered().post(message)

    fun executeJavaScript(script: String, callback: InvocationHandler) {
        val listening = callback.proxied<ExecuteJavaScriptCallbackBoundaryInterface>()
        answered().evaluate(script) { value ->
            onMainLooper {
                if (value != null) {
                    listening.onSuccess(value)
                } else {
                    listening.onFailure(0, "The script failed, or its frame shows another document")
                }
            }
        }
    }

    /** AndroidX's own object for this one, kept so that it makes one alone. */
    fun getOrCreatePeer(create: Callable<Any>): Any = peer ?: create.call().also { peer = it }

    // Only an isolated world's scripts are answered; extensions answer no others
    private fun answered(): ExtensionPageFrame = frame ?: throw RuntimeException("Stub!")
}

/** The one profile all of the host's pages share, as an Android app's web views do. */
private class Profile(private val pages: ExtensionPages) {
    // With no value, a header only takes the place of the app's name, which Android's web view sends as
    // X-Requested-With and the host's pages don't
    fun addOriginMatchedHeader(name: String, value: String, originRules: Set<String>) {
        val origins = WebOriginRules.of(originRules)
        if (value.isNotEmpty()) pages.addHeader(name, value, origins)
    }

    fun clearOriginMatchedHeader(name: String, value: String) = pages.clearHeader(name, value)
}

private fun boundary(target: Any) = InvocationHandler { _, method, arguments ->
    try {
        target.implementation(method).invoke(target, *arguments.orEmpty())
    } catch (e: InvocationTargetException) {
        throw e.targetException
    }
}

private fun Any.implementation(method: Method): Method = try {
    javaClass.getMethod(method.name, *method.parameterTypes).apply { isAccessible = true }
} catch (_: NoSuchMethodException) {
    // Worded as the JVM words a missing method, which the host reports as something Android has and it hasn't
    throw NoSuchMethodError("'${method.declaringClass.name}.${method.name}()'")
}

private inline fun <reified T> InvocationHandler.proxied(): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java), this) as T
