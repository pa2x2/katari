package eu.kanade.tachiyomi.ui.reader.navigation

/**
 * A control couldn't open the chapter it goes to, so the reader stays where it is. [message] names the chapter and says
 * why. [retry] makes the same move again; it is null when trying again can't help.
 */
internal class ChapterOpenException(
    override val message: String,
    cause: Throwable,
    val retry: (suspend () -> Int?)?,
) : RuntimeException(message, cause)
