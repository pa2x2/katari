package app.katari.profiles.sourcepreferences

/**
 * Each profile's settings of each source, by the ID the extension itself knows the source by ([sourceIdOf]), whatever
 * local key Katari stores it under. A value is a `String`, `Int`, `Long`, `Float`, `Boolean` or `Set<String>`.
 */
interface SourceSettings {

    fun values(profileId: Long, sourceId: Long): Map<String, *>

    /** Stores [value] under [key], or removes it when [value] is null. */
    fun write(profileId: Long, sourceId: Long, key: String, value: Any?)

    /** Deletes [profileId]'s settings of the source; other profiles keep theirs. */
    fun clear(profileId: Long, sourceId: Long)

    /** The sources [profileId] has settings of. */
    fun sourceIdsOf(profileId: Long): List<Long>

    /** The ID the source stored under [localKey] knows itself by. */
    suspend fun sourceIdOf(localKey: Long): Long

    fun deleteProfile(profileId: Long)

    /**
     * Calls [listener] with every write to any profile's source settings, from every writer, as each happens, until
     * the returned handle is closed.
     */
    fun watchWrites(listener: (SourceSettingWrite) -> Unit): AutoCloseable
}
