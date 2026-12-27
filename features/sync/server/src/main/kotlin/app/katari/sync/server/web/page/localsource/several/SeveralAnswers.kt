package app.katari.sync.server.web.page.localsource.several

import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.localtitle.editor.SaveOutcome
import app.katari.sync.server.web.page.localsource.editor.SaveProblem
import kotlinx.serialization.Serializable

/** The titles the person has the page delete. */
@Serializable
internal class SeveralDeletion(val keys: List<String>, val ownFilesToo: Boolean = false)

/** The titles nothing was changed of, and why. */
@Serializable
internal class SeveralAnswer(val failed: List<FailedTitle>) {
    companion object {
        fun of(outcomes: Map<StoredLocalTitle, SaveOutcome>) = SeveralAnswer(
            outcomes.mapNotNull { (title, outcome) ->
                SaveProblem.of(outcome)?.let { FailedTitle(title.name, it.message) }
            },
        )

        fun ofStaying(titles: List<StoredLocalTitle>) = SeveralAnswer(
            titles.map { FailedTitle(it.name, "A newer version of Katari changed it. Update this server first.") },
        )
    }
}

@Serializable
internal class FailedTitle(val name: String, val problem: String)
