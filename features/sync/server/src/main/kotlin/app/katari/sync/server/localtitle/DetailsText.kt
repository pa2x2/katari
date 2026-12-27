package app.katari.sync.server.localtitle

import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.localtitle.details.UnknownDetailsFieldException
import app.katari.localtitle.details.UnreadableDetailsException

/** The [text] of a `details.json`: what it says, or else what is wrong with it. */
internal class DetailsText(text: String) {
    val details: LocalTitleDetails?

    /** Null for one that can be read. */
    val problem: String?

    init {
        var details: LocalTitleDetails? = null
        var problem: String? = null
        try {
            details = LocalTitleDetailsFile.read(text)
        } catch (e: UnreadableDetailsException) {
            problem = e.problem
        } catch (e: UnknownDetailsFieldException) {
            problem = e.message
        }
        this.details = details
        this.problem = problem
    }
}
