package app.katari.sync.server.localtitle.editor

import app.katari.localtitle.details.LocalTitleDetails
import app.katari.sync.server.localtitle.DeletionOutcome
import app.katari.sync.server.localtitle.LocalTitles
import app.katari.sync.server.localtitle.StoredLocalTitle
import kotlinx.serialization.Serializable

/** What the web page changes of several titles at once. */
@Serializable
internal class SeveralChanges(
    val keys: List<String>,
    /** What each is to say from now on; what is null here stays as it is, and the genres are added to those it has. */
    val details: LocalTitleDetails = LocalTitleDetails(),
    val library: List<LibraryChange> = emptyList(),
)

/** Changes and deletes several titles, each by itself, so one that can't be doesn't keep the others from it. */
class SeveralTitles internal constructor(private val titles: LocalTitles, private val saving: TitleSaving) {
    /** What became of each title that is still there. */
    internal fun change(accountId: Long, changes: SeveralChanges): Map<StoredLocalTitle, SaveOutcome> =
        changes.keys.mapNotNull { titles.find(accountId, it) }.associateWith { title ->
            if (title.detailsProblem != null) return@associateWith SaveOutcome.UnreadableDetails
            saving.save(
                accountId,
                TitleChanges(
                    key = title.key,
                    type = title.type,
                    details = title.detailsWith(changes.details),
                    detailsBefore = title.detailsFile?.file?.sha256,
                    library = changes.library,
                ),
            )
        }

    /** The titles that stay, as a newer app changed them. */
    internal fun delete(accountId: Long, keys: List<String>, ownFilesToo: Boolean): List<StoredLocalTitle> =
        keys.mapNotNull { titles.find(accountId, it) }
            .filter { titles.delete(accountId, it.key, ownFilesToo) == DeletionOutcome.MADE_BY_NEWER_APP }

    private fun StoredLocalTitle.detailsWith(changed: LocalTitleDetails): LocalTitleDetails {
        val now = details ?: LocalTitleDetails()
        return now.copy(
            author = changed.author ?: now.author,
            genre = changed.genre?.let { added -> withAll(now.genre ?: inside?.genre.orEmpty(), added) } ?: now.genre,
            status = changed.status ?: now.status,
            language = changed.language ?: now.language,
        )
    }

    private fun withAll(genres: List<String>, added: List<String>): List<String> =
        genres + added.filter { new -> genres.none { it.equals(new, ignoreCase = true) } }
}
