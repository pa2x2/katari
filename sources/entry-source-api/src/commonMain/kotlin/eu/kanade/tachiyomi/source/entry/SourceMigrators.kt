package eu.kanade.tachiyomi.source.entry

/**
 * The [SourceMigrator]s of an extension. The extension names its class in the manifest's `tachiyomix.migratorClass`
 * metadata, and the class needs a public constructor without parameters.
 *
 * The app creates it when the extension is installed or updated and when the app starts.
 */
interface SourceMigrators {

    /** Returns every migrator the extension ever added, so that entries that missed some still go through them. */
    fun createMigrators(): List<SourceMigrator>
}
