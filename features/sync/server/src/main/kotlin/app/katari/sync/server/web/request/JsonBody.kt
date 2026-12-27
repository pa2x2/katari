package app.katari.sync.server.web.request

import io.ktor.http.ContentType
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.PayloadTooLargeException
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respondText
import io.ktor.utils.io.readBuffer
import kotlinx.io.readByteArray
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** What the pages' scripts and the server say to each other. Nothing is said of a field that is null. */
internal val WebJson = Json { explicitNulls = false }

/** The JSON a page's script sent, of at most [maxBytes]. */
internal suspend inline fun <reified T> ApplicationCall.receiveJson(maxBytes: Long): T {
    val bytes = receiveChannel().readBuffer(maxBytes + 1).readByteArray()
    if (bytes.size > maxBytes) throw PayloadTooLargeException(maxBytes)
    return try {
        WebJson.decodeFromString<T>(bytes.decodeToString())
    } catch (e: IllegalArgumentException) {
        throw BadRequestException("Malformed ${T::class.simpleName}", e)
    }
}

internal suspend inline fun <reified T> ApplicationCall.respondJson(message: T) {
    respondText(WebJson.encodeToString(message), ContentType.Application.Json)
}
