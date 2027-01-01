package eu.kanade.tachiyomi.extension.code

import eu.kanade.tachiyomi.extension.kind.ExtensionContents
import eu.kanade.tachiyomi.extension.kind.ExtensionDescription
import eu.kanade.tachiyomi.extension.kind.ExtensionFamily
import eu.kanade.tachiyomi.extension.kind.LibVersion
import eu.kanade.tachiyomi.extension.kind.LoadPassSourceKeys
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceFactory
import eu.kanade.tachiyomi.source.adapter.asUnifiedSource
import eu.kanade.tachiyomi.source.entry.EntrySourceFactory
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.source.failure.containExtensionCode

internal object EntrySdkPackageCode : FamilyPackageCode {
    override val family = ExtensionFamily.KATARI

    // Entry source API extensions exchange Kotlin types with the app; a bundled Kotlin runtime would load as distinct
    // classes and fail across that boundary with LinkageError or ClassCastException.
    override val parentFirstPackagePrefixes = listOf("kotlin.")

    override suspend fun createContents(
        description: ExtensionDescription,
        classLoader: ClassLoader,
        keys: LoadPassSourceKeys,
    ): ExtensionContents = createTachiyomiContents(description, classLoader)
}

internal object TachiyomiLibPackageCode : FamilyPackageCode {
    override val family = ExtensionFamily.TACHIYOMI
    override val prefersPlatformLoader = true

    override suspend fun createContents(
        description: ExtensionDescription,
        classLoader: ClassLoader,
        keys: LoadPassSourceKeys,
    ): ExtensionContents = createTachiyomiContents(description, classLoader)
}

/** The first tachiyomix whose updates can bring related manga. */
private val RELATED_IN_UPDATES = LibVersion(major = 1, minor = 7)

/** What a `tachiyomi.extension` package's classes provide, all loaded through [classLoader]. */
private fun createTachiyomiContents(description: ExtensionDescription, classLoader: ClassLoader) = ExtensionContents(
    sources = createTachiyomiSources(description, classLoader),
    migrators = description.migratorClassName?.let { PackageMigrators(it, classLoader) },
)

/**
 * Instantiates a `tachiyomi.extension` package's source classes: legacy sources wrapped as Entry SDK ones, Entry SDK
 * sources behind [containExtensionCode], so that each source's calls are contained either way.
 */
private fun createTachiyomiSources(description: ExtensionDescription, classLoader: ClassLoader): List<UnifiedSource> {
    val libVersion = description.libVersionName?.let(LibVersion::parse)
    val relatesInUpdates = libVersion != null && libVersion >= RELATED_IN_UPDATES
    return description.sourceClassNames.flatMap { sourceClass ->
        when (val obj = newInstance(sourceClass, classLoader)) {
            is UnifiedSource -> listOf(containExtensionCode(obj))
            is EntrySourceFactory -> obj.createSources().map(::containExtensionCode)
            is Source -> listOf(obj.asUnifiedSource(relatesInUpdates))
            is SourceFactory -> obj.createSources().map { it.asUnifiedSource(relatesInUpdates) }
            else -> throw Exception("Unknown source class type: ${obj.javaClass}")
        }
    }
}
