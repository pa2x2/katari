package app.katari.sync.server.web.route

import io.ktor.http.ContentDisposition
import io.ktor.http.HttpHeaders
import io.ktor.http.encodeURLParameter
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.header

/** Has the browser save the answer as [fileName] instead of showing it. */
internal fun ApplicationCall.saveAs(fileName: String) {
    // Of the two parameters that name a file, only this one takes names outside of ASCII. Ktor would leave its charset
    // out of the simplest names, without which browsers ignore it.
    val named = "UTF-8''${fileName.encodeURLParameter()}"
    response.header(
        HttpHeaders.ContentDisposition,
        ContentDisposition.Attachment
            .withParameter(ContentDisposition.Parameters.FileNameAsterisk, named)
            .toString(),
    )
}
