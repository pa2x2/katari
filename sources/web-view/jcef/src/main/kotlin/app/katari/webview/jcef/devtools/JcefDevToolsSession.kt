package app.katari.webview.jcef.devtools

import app.katari.webview.engine.devtools.DevToolsSession
import com.jetbrains.cef.remote.browser.RemoteBrowser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.future.await
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import logcat.LogPriority
import org.cef.browser.CefBrowser
import org.cef.browser.CefDevToolsClient.DevToolsException
import org.cef.browser.CefDevToolsMessageObserver
import tachiyomi.core.common.util.system.logcat
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * A [DevToolsSession] with a JCEF browser, which must have been created.
 *
 * It takes the place of JCEF's own `CefDevToolsClient`, which loses an answer that comes before the number Chromium gave
 * the method does, and leaves whoever waits for it waiting forever. The two come on threads of their own, so any answer
 * may be first. The browser's class is one the runtime's `jcef` module keeps to itself, so the app starts with an option
 * that exports it (`JCEF_JVM_OPTIONS` in build-logic).
 */
internal class JcefDevToolsSession(browser: CefBrowser) : DevToolsSession {
    // Chromium only ever runs in a process of its own (`CefApp.setIsRemoteEnabled`)
    private val browser = browser as RemoteBrowser
    private val answers = ConcurrentHashMap<Int, CompletableFuture<String>>()
    private val listeners = CopyOnWriteArrayList<(method: String, parameters: JsonObject) -> Unit>()

    private val registration = this.browser.addDevToolsMessageObserver(
        object : CefDevToolsMessageObserver {
            override fun onDevToolsMethodResult(browser: CefBrowser?, id: Int, success: Boolean, result: String?) {
                if (success) {
                    answer(id).complete(result)
                } else {
                    answer(id).completeExceptionally(DevToolsException("Chromium refused the method", result))
                }
            }

            override fun onDevToolsEvent(browser: CefBrowser?, method: String, parameters: String) {
                val event = runCatching { Json.parseToJsonElement(parameters).jsonObject }.getOrNull() ?: return
                listeners.forEach { it(method, event) }
            }
        },
    )

    override fun send(method: String, parameters: JsonObject) {
        val _ = execute(method, parameters)
    }

    override suspend fun call(method: String, parameters: JsonObject): JsonObject? {
        val response = try {
            execute(method, parameters).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Chromium didn't answer $method" }
            return null
        }
        return runCatching { Json.parseToJsonElement(response).jsonObject }.getOrNull()
    }

    override fun onEvent(listener: (method: String, parameters: JsonObject) -> Unit) {
        listeners += listener
    }

    override fun close() {
        listeners.clear()
        // JCEF gives none for a browser that is closing
        registration?.dispose()
    }

    private fun execute(method: String, parameters: JsonObject): CompletableFuture<String> =
        browser.executeDevToolsMethod(method, parameters.toString())
            .thenCompose { id -> answer(id).whenComplete { _, _ -> answers.remove(id) } }

    // Made by whichever comes first, the method's number or its answer
    private fun answer(id: Int): CompletableFuture<String> = answers.computeIfAbsent(id) { CompletableFuture() }
}
