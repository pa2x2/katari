package app.katari.entry.interactions.viewer.arrival

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/** Decides whether a chapter may come on a network where downloading it costs the person. */
fun interface ChapterDownloadConsent {
    suspend fun isGiven(request: ChapterDownloadRequest): Boolean

    companion object {
        /** The person asked for this download, knowing its size. */
        val GIVEN = ChapterDownloadConsent { true }

        /** Nobody is there to ask, as for a chapter got ready ahead of time. */
        val NOT_ASKED = ChapterDownloadConsent { false }
    }
}

/** A chapter that would have to be downloaded to open. */
data class ChapterDownloadRequest(
    /** The chapter's name, or the title's where it is always one chapter. */
    val name: String,
    val isWholeTitle: Boolean,
    /** In bytes. */
    val size: Long,
)

/** A chapter isn't here, and it only comes once the person agrees to what the download costs them. */
class ChapterDownloadNeededException(val request: ChapterDownloadRequest) :
    Exception("The chapter has to be downloaded first") {
    /** Says so in the chapter's place. */
    val explanation: StringResource get() = MR.strings.local_file_not_here
}
