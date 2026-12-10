package tachiyomi.domain.entry.model

/**
 * A subtitle the viewer found online and added to an episode.
 *
 * @property service the id of the service it came from, such as "opensubtitles".
 * @property serviceFileId the service's own id for the subtitle.
 * @property release the name of the release it was made for, as the service lists it.
 * @property language its BCP-47 tag.
 * @property format the file's format by its usual extension, such as "srt", which players are told as its MIME type.
 * @property addedAt when it was added, in epoch milliseconds.
 */
data class AddedSubtitle(
    val id: Long,
    val chapterId: Long,
    val service: String,
    val serviceFileId: String,
    val release: String,
    val language: String,
    val format: String,
    val addedAt: Long,
)
