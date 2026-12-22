package eu.kanade.tachiyomi.extension.kind

import app.katari.domain.extension.model.ContentWarning
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.platform.ExtensionMetaData
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceFactory
import eu.kanade.tachiyomi.source.adapter.asUnifiedSource
import eu.kanade.tachiyomi.source.entry.EntrySourceFactory
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.source.failure.containExtensionCode

/*
 * What packages declaring `tachiyomi.extension` share, whether built against the Tachiyomi extensions-lib or Katari's
 * Entry SDK: the manifest entries and the classes their sources may be.
 */

internal const val TACHIYOMI_EXTENSION_FEATURE = "tachiyomi.extension"

private const val METADATA_SOURCE_CLASS = "tachiyomi.extension.class"
private const val METADATA_SOURCE_FACTORY = "tachiyomi.extension.factory"
private const val METADATA_NSFW = "tachiyomi.extension.nsfw"

private const val METADATA_NAME = "tachiyomix.name"
private const val METADATA_EXTENSION_LIB = "tachiyomix.extensionLib"
private const val METADATA_EXTENSION_LIB_PRE_RELEASE = "tachiyomix.extensionLibPreRelease"
private const val METADATA_CONTENT_WARNING = "tachiyomix.contentWarning"
private const val METADATA_MIGRATOR_CLASS = "tachiyomix.migratorClass"

/** The first tachiyomix whose updates can bring related manga. */
private val RELATED_IN_UPDATES = LibVersion(major = 1, minor = 7)

internal fun describeTachiyomiPackage(
    packageName: String,
    versionName: String,
    metaData: ExtensionMetaData,
    label: () -> String,
    kind: ExtensionKind,
): ExtensionDescription {
    val libVersionName = declaredLibVersionName(metaData) ?: versionName.substringBeforeLast('.')
    return ExtensionDescription(
        name = (metaData.getString(METADATA_NAME) ?: label())
            .removePrefix("Tachiyomi: ")
            .removePrefix("Katari: "),
        contentWarning = when {
            metaData.containsKey(
                METADATA_CONTENT_WARNING,
            ) -> contentWarningOf(metaData.getInt(METADATA_CONTENT_WARNING))
            metaData.getInt(METADATA_NSFW) == 1 -> ContentWarning.NSFW
            else -> ContentWarning.SAFE
        },
        libVersionName = libVersionName,
        libVersion = LibVersion.parse(libVersionName)?.toDouble(),
        sourceClassNames = classNames(packageName, metaData.getString(METADATA_SOURCE_CLASS)),
        factory = metaData.getString(METADATA_SOURCE_FACTORY),
        migratorClassName = classNames(packageName, metaData.getString(METADATA_MIGRATOR_CLASS)).firstOrNull(),
        refusal = Extension.NotLoaded.Reason.UnsupportedLibVersion(libVersionName, kind.providerKind)
            .takeUnless { kind.runsLib(libVersionName) },
    )
}

/** The library the manifest declares, a pre-release written the way repository indexes write it (`1.7pr1`). */
private fun declaredLibVersionName(metaData: ExtensionMetaData): String? {
    val libVersionName = extensionLibValue(metaData.get(METADATA_EXTENSION_LIB)) ?: return null
    val preRelease = metaData.getInt(METADATA_EXTENSION_LIB_PRE_RELEASE)
    return if (preRelease > 0) "$libVersionName$PRE_RELEASE_MARK$preRelease" else libVersionName
}

/** What a `tachiyomi.extension` package's classes provide, all loaded through [classLoader]. */
internal fun createTachiyomiContents(description: ExtensionDescription, classLoader: ClassLoader) = ExtensionContents(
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

/** An instance of the package's class [className], which needs a constructor without parameters. */
internal fun newInstance(className: String, classLoader: ClassLoader): Any =
    Class.forName(className, false, classLoader).getDeclaredConstructor().newInstance()
