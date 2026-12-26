package tachiyomi.domain.entry.service

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import tachiyomi.domain.entry.model.EntryChapter
import java.time.LocalDate

private const val DECLARED_RELEASE_DATE = "katari.declared_release_date"

/**
 * The day someone wrote down that the chapter came out, as the local source's `details.json` can; null otherwise. The
 * local source's [EntryChapter.dateUpload] alone doesn't tell, since it may be the day a file was saved.
 */
val EntryChapter.declaredReleaseDate: LocalDate?
    get() = (memo[DECLARED_RELEASE_DATE] as? JsonPrimitive)?.contentOrNull?.let(LocalDate::parse)

/** [this] chapter memo, marked with the declared [date]. */
fun JsonObject.withDeclaredReleaseDate(date: LocalDate): JsonObject =
    JsonObject(this + (DECLARED_RELEASE_DATE to JsonPrimitive(date.toString())))
