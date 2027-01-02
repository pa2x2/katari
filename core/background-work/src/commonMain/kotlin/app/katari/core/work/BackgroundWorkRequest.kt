package app.katari.core.work

/**
 * Work for [BackgroundWork] to run.
 *
 * @property kind the [BackgroundTask] that runs it.
 * @property input what the task reads, which once released keeps its meaning.
 * @property network the network each run waits for; null for none.
 * @property notBefore when it may run first, in milliseconds since the epoch; null for at once.
 */
class BackgroundWorkRequest(
    val kind: String,
    val input: Map<String, String> = emptyMap(),
    val network: WorkNetwork? = null,
    val whileCharging: Boolean = false,
    val batteryNotLow: Boolean = false,
    val backoff: WorkBackoff = WorkBackoff.DEFAULT,
    val notBefore: Long? = null,
)

/**
 * The network work waits for: any that reaches the internet, or one narrowed down where
 * [BackgroundWork.offersDeviceConditions].
 *
 * @property wifi Wi-Fi or a cable, metered or not.
 */
data class WorkNetwork(val wifi: Boolean = false, val unmetered: Boolean = false) {
    companion object {
        val Any = WorkNetwork()
    }
}
