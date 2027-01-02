package eu.kanade.tachiyomi.extension.aniyomi

import eu.kanade.tachiyomi.extension.kind.ExtensionFamily
import eu.kanade.tachiyomi.extension.kind.PackageExtensionKind
import eu.kanade.tachiyomi.extension.platform.ExtensionMetaData
import tachiyomi.domain.source.identity.SourceIdScheme
import tachiyomi.domain.source.identity.SourceProviderKind

/**
 * Extensions built against Aniyomi's extensions-lib, as Yūzōnō publishes them. Their sources run through the Aniyomi
 * runtime and the adapter, which wraps each under the key its `aniyomi` identity was given, since an Aniyomi ID can
 * repeat a Tachiyomi source's.
 */
internal object AniyomiExtensionKind : PackageExtensionKind {

    override val feature = ANIYOMI_EXTENSION_FEATURE
    override val sourceIdScheme = SourceIdScheme.ANIYOMI
    override val providerKind = SourceProviderKind.ANIYOMI_EXTENSION
    override val family = ExtensionFamily.ANIYOMI

    // Aniyomi numbers its libs with whole numbers, which manifests may write as 14 or 14.0
    private val libVersions by lazy { family.libVersions.map(String::toDouble) }

    override fun runsLib(libVersionName: String): Boolean = libVersionName.toDoubleOrNull() in libVersions

    // The only kind that loads its feature
    override fun isBuiltFor(libVersionName: String): Boolean = true

    override fun isNewerThanRun(libVersionName: String): Boolean? =
        libVersionName.toDoubleOrNull()?.let { it > libVersions.max() }

    override fun describe(packageName: String, versionName: String, metaData: ExtensionMetaData, label: () -> String) =
        describeAniyomiPackage(packageName, versionName, metaData, label, this)
}
