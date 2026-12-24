package app.katari.entry.interactions.download.host

/** The profiles besides the open one, which may have the same titles and so use the same downloads. */
interface EntryOtherProfiles {
    suspend fun get(): List<EntryOtherProfile>
}

/** @property isLocked whether an unlock protects the profile, so nothing may be said about what it has. */
data class EntryOtherProfile(val id: Long, val name: String, val isLocked: Boolean)
