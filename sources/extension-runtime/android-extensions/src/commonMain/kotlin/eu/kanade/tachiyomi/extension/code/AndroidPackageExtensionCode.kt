package eu.kanade.tachiyomi.extension.code

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.extension.kind.ExtensionContents
import eu.kanade.tachiyomi.extension.kind.ExtensionDescription
import eu.kanade.tachiyomi.extension.kind.ExtensionFamily
import eu.kanade.tachiyomi.extension.kind.LoadPassSourceKeys
import eu.kanade.tachiyomi.extension.platform.ExtensionClassLoaders
import eu.kanade.tachiyomi.extension.platform.ExtensionPackage
import eu.kanade.tachiyomi.extension.platform.PackageExtensionCode

/** Loads the classes of an apk extension with the platform's [classLoaders] and instantiates its sources. */
@Inject
@ContributesBinding(AppScope::class)
class AndroidPackageExtensionCode(private val classLoaders: ExtensionClassLoaders) : PackageExtensionCode {

    private val families = listOf(EntrySdkPackageCode, TachiyomiLibPackageCode, AniyomiPackageCode)
        .associateBy(FamilyPackageCode::family)

    override suspend fun createContents(
        family: ExtensionFamily,
        extensionPackage: ExtensionPackage,
        description: ExtensionDescription,
        keys: LoadPassSourceKeys,
    ): ExtensionContents {
        val code = families.getValue(family)
        val classLoader = classLoaders.classLoader(
            extensionPackage = extensionPackage,
            parentFirstPackagePrefixes = code.parentFirstPackagePrefixes,
            prefersPlatformLoader = code.prefersPlatformLoader,
        )
        return code.createContents(description, classLoader, keys)
    }

    override fun missingPlatformMember(error: Throwable): String? = classLoaders.missingPlatformMember(error)
}

/** How one family's classes are loaded and become sources; see [ExtensionClassLoaders] for what it asks of its loader. */
internal interface FamilyPackageCode {
    val family: ExtensionFamily
    val parentFirstPackagePrefixes: List<String> get() = emptyList()
    val prefersPlatformLoader: Boolean get() = false

    suspend fun createContents(
        description: ExtensionDescription,
        classLoader: ClassLoader,
        keys: LoadPassSourceKeys,
    ): ExtensionContents
}

/** An instance of the package's class [className], which needs a constructor without parameters. */
internal fun newInstance(className: String, classLoader: ClassLoader): Any =
    Class.forName(className, false, classLoader).getDeclaredConstructor().newInstance()
