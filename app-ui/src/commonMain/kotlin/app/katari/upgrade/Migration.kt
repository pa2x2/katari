package app.katari.upgrade

/** A change to what an install has stored, such as its settings, that an update needs. It runs once per install. */
interface Migration {
    /** Installs remember by it which migrations they have run, so it stays as it was first released. */
    val name: String

    /**
     * The version code that brought a migration from before installs remembered names: one that has run that version
     * has run the migration. Newer migrations have none.
     */
    val version: Int?
        get() = null

    /** Whether it runs on the first start and after every update instead of once. */
    val isAlways: Boolean
        get() = false

    suspend operator fun invoke(graph: MigrationGraph)
}
