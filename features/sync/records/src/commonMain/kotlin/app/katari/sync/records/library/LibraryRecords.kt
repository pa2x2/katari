package app.katari.sync.records.library

import app.katari.sync.records.RecordFormat

/** The records of how the account's libraries are divided. */
object LibraryRecords {
    /** A profile, keyed by its uuid. */
    val PROFILE = RecordFormat("profile", 1, ProfilePayload.serializer())

    /** A category a person made, with a random key; a profile's Default category has no record. */
    val CATEGORY = RecordFormat("category", 1, CategoryPayload.serializer())
}
