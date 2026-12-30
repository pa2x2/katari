package app.katari.text.recognition.provider.mlkit

import android.content.Context
import app.katari.text.recognition.provider.mlkit.catalog.MlKitTextRecognitionScript
import app.katari.text.recognition.spi.component.TextRecognitionComponentAvailability
import app.katari.text.recognition.spi.component.TextRecognitionPlatformModelsInstallation
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState
import dev.icerock.moko.resources.desc.Resource
import dev.icerock.moko.resources.desc.StringDesc
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.tasks.await
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.*
import java.util.concurrent.ConcurrentHashMap

/**
 * The script models Google Play services downloads for ML Kit. Nothing is downloaded until [install] runs, which
 * hosts call only after the user approved the download.
 */
internal class MlKitScriptModules(
    private val context: Context,
    private val recognizers: MlKitScriptRecognizers,
) {
    private val client by lazy { ModuleInstall.getClient(context) }

    /** Scripts known to be installed; Play services does not remove optional modules an app still uses. */
    private val installed = ConcurrentHashMap.newKeySet<MlKitTextRecognitionScript>()

    suspend fun availability(script: MlKitTextRecognitionScript): TextRecognitionComponentAvailability {
        if (script in installed) return TextRecognitionComponentAvailability.Available
        val services = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        if (services != ConnectionResult.SUCCESS) {
            return TextRecognitionComponentAvailability.Unavailable(
                StringDesc.Resource(PlatformStrings.play_services_unavailable),
            )
        }
        val available = try {
            client.areModulesAvailable(recognizers[script]).await().areModulesAvailable()
        } catch (error: ApiException) {
            logcat(LogPriority.WARN, error) { "Google Play services couldn't check ML Kit's models" }
            return TextRecognitionComponentAvailability.Unavailable(
                StringDesc.Resource(PlatformStrings.ml_kit_check_failed),
            )
        }
        if (!available) {
            return TextRecognitionComponentAvailability.PlatformModelsRequired(PlatformStrings.ml_kit_model_required)
        }
        installed += script
        return TextRecognitionComponentAvailability.Available
    }

    suspend fun install(script: MlKitTextRecognitionScript): TextRecognitionPlatformModelsInstallation {
        val finished = CompletableDeferred<TextRecognitionPlatformModelsInstallation>()
        val listener = InstallStatusListener { update ->
            when (update.installState) {
                InstallState.STATE_COMPLETED -> finished.complete(TextRecognitionPlatformModelsInstallation.Installed)
                InstallState.STATE_FAILED, InstallState.STATE_CANCELED -> {
                    logcat(LogPriority.WARN) {
                        "Google Play services gave up on an ML Kit model: " +
                            "state ${update.installState}, error ${update.errorCode}"
                    }
                    finished.complete(DOWNLOAD_FAILED)
                }
            }
        }
        val request = ModuleInstallRequest.newBuilder()
            .addApi(recognizers[script])
            .setListener(listener)
            .build()
        return try {
            val response = client.installModules(request).await()
            val result = if (response.areModulesAlreadyInstalled()) {
                TextRecognitionPlatformModelsInstallation.Installed
            } else {
                finished.await()
            }
            if (result == TextRecognitionPlatformModelsInstallation.Installed) installed += script
            result
        } catch (error: ApiException) {
            logcat(LogPriority.WARN, error) { "Google Play services couldn't download an ML Kit model" }
            DOWNLOAD_FAILED
        } finally {
            client.unregisterListener(listener)
        }
    }

    private companion object {
        val DOWNLOAD_FAILED =
            TextRecognitionPlatformModelsInstallation.Failed(PlatformStrings.ml_kit_model_download_failed)
    }
}
