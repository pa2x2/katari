package eu.kanade.tachiyomi.extension.code

import app.katari.aniyomi.runtime.AniyomiExtensionClassLoading
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.AnimeSourceFactory
import eu.kanade.tachiyomi.extension.kind.ExtensionContents
import eu.kanade.tachiyomi.extension.kind.ExtensionDescription
import eu.kanade.tachiyomi.extension.kind.ExtensionFamily
import eu.kanade.tachiyomi.extension.kind.LoadPassSourceKeys
import eu.kanade.tachiyomi.source.aniyomi.toUnifiedSource
import tachiyomi.domain.source.identity.SourceIdScheme
import tachiyomi.domain.source.identity.SourceIdentity

internal object AniyomiPackageCode : FamilyPackageCode {
    override val family = ExtensionFamily.ANIYOMI
    override val parentFirstPackagePrefixes get() = AniyomiExtensionClassLoading.parentFirstPackagePrefixes

    override suspend fun createContents(
        description: ExtensionDescription,
        classLoader: ClassLoader,
        keys: LoadPassSourceKeys,
    ): ExtensionContents {
        val sources = description.sourceClassNames.flatMap { sourceClass ->
            when (val obj = newInstance(sourceClass, classLoader)) {
                is AnimeSource -> listOf(obj)
                is AnimeSourceFactory -> obj.createSources()
                else -> throw Exception("Unknown source class type: ${obj.javaClass}")
            }
        }
        return ExtensionContents(
            sources.map { it.toUnifiedSource(keys.keyOf(SourceIdentity(SourceIdScheme.ANIYOMI, it.id))) },
        )
    }
}
