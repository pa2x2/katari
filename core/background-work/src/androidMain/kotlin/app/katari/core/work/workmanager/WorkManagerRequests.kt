package app.katari.core.work.workmanager

import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.WorkRequest
import app.katari.core.platform.network.requireWifi
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.WorkBackoff
import app.katari.core.work.WorkNetwork
import java.util.concurrent.TimeUnit

/** Gives WorkManager's request what [request] asks for, beyond when it runs. */
internal fun <B : WorkRequest.Builder<B, *>> B.of(request: BackgroundWorkRequest): B = this
    .addTag(request.kind)
    .setInputData(Data.Builder().putAll(request.input).putString(KIND_KEY, request.kind).build())
    .setConstraints(request.constraints())
    .setBackoffCriteria(request.backoff)

/** What work queued with this data and [BackgroundWorkJob] runs; null when it names no kind. */
internal fun Data.toWork(): RetiredWork? {
    val values = keyValueMap.entries.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap()
    return values[KIND_KEY]?.let { RetiredWork(it, values - KIND_KEY) }
}

private fun BackgroundWorkRequest.constraints(): Constraints = Constraints.Builder()
    .apply { network?.let { require(it) } }
    .setRequiresCharging(whileCharging)
    .setRequiresBatteryNotLow(batteryNotLow)
    .build()

private fun Constraints.Builder.require(network: WorkNetwork) {
    if (network == WorkNetwork.Any) {
        setRequiredNetworkType(NetworkType.CONNECTED)
        return
    }
    val request = NetworkRequest.Builder()
        .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        .apply {
            if (network.wifi) requireWifi()
            if (network.unmetered) addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        }
        .build()
    // The network type stands in only below Android 9, which the app doesn't run on
    setRequiredNetworkRequest(request, NetworkType.UNMETERED)
}

private fun <B : WorkRequest.Builder<B, *>> B.setBackoffCriteria(backoff: WorkBackoff): B = setBackoffCriteria(
    if (backoff.exponential) BackoffPolicy.EXPONENTIAL else BackoffPolicy.LINEAR,
    backoff.initialDelay.inWholeMilliseconds,
    TimeUnit.MILLISECONDS,
)

/** Kept with the work, so it never changes; no task reads it. */
private const val KIND_KEY = "background_work_kind"
