package eu.kanade.tachiyomi.extension.platform

import eu.kanade.tachiyomi.extension.kind.ExtensionContents
import eu.kanade.tachiyomi.extension.kind.ExtensionDescription
import eu.kanade.tachiyomi.extension.kind.ExtensionFamily
import eu.kanade.tachiyomi.extension.kind.LoadPassSourceKeys

/**
 * Runs the code of extensions that are apks, which is written for Android. The platforms that can run it share one
 * implementation; one that can't names no family of apks in [HostedExtensionFamilies] and has nothing to run here.
 */
interface PackageExtensionCode {

    /**
     * Instantiates what [extensionPackage], an extension of [family], provides. A family whose IDs aren't its sources'
     * keys takes them from [keys]. Throws with what went wrong when it can't.
     */
    suspend fun createContents(
        family: ExtensionFamily,
        extensionPackage: ExtensionPackage,
        description: ExtensionDescription,
        keys: LoadPassSourceKeys,
    ): ExtensionContents

    /**
     * The class or member of Android's that [error], thrown by an extension's code, says is missing, where the platform
     * provides only part of what extensions link against; `null` when that isn't why it was thrown.
     */
    fun missingPlatformMember(error: Throwable): String?
}
