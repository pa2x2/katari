package eu.kanade.tachiyomi.extension.platform

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.core.content.pm.PackageInfoCompat
import eu.kanade.tachiyomi.util.lang.Hash

/** A package as [PackageManager] read it, with the flags [AndroidExtensionPackages] reads every package with. */
class AndroidExtensionPackage(
    val packageInfo: PackageInfo,
    override val isShared: Boolean,
    private val packageManager: PackageManager,
) : ExtensionPackage {

    override val packageName: String
        get() = packageInfo.packageName

    override val versionName: String?
        get() = packageInfo.versionName

    override val versionCode: Long
        get() = PackageInfoCompat.getLongVersionCode(packageInfo)

    override val features: Set<String>
        get() = packageInfo.reqFeatures.orEmpty().mapNotNullTo(HashSet()) { it.name }

    override val metaData: ExtensionMetaData?
        get() = packageInfo.applicationInfo?.metaData?.let { ExtensionMetaData(it.values()) }

    override val signatures: List<String>?
        get() {
            val signingInfo = packageInfo.signingInfo ?: return null
            val signers = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            return signers?.map { Hash.sha256(it.toByteArray()) }
        }

    override fun label(): String =
        packageInfo.applicationInfo?.let { packageManager.getApplicationLabel(it).toString() } ?: packageName
}

// Manifests write the extension library as whatever type the build gave it, which only the untyped read returns
@Suppress("DEPRECATION")
private fun Bundle.values(): Map<String, Any?> = keySet().associateWith { get(it) }
