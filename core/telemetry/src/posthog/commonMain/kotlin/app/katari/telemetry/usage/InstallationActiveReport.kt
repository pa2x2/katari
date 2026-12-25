package app.katari.telemetry.usage

import app.katari.telemetry.TelemetryConsent
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import java.time.LocalDate

/**
 * The "Installation active" event: sent at the first use of each day, so that installations in use can be counted
 * whether or not they send usage statistics. Nothing goes out before [setupFinished].
 */
internal class InstallationActiveReport(
    store: PreferenceStore,
    private val setupFinished: Preference<Boolean>,
    private val send: () -> Unit,
) {
    private val reportedDay = store.getLong(Preference.appStateKey("telemetry_installation_active_day"), NEVER)

    /** Sends the day's event unless it went out already; cheap enough to call on every use, from any thread. */
    @Synchronized
    fun reportIfDue() {
        val day = LocalDate.now().toEpochDay()
        if (reportedDay.get() == day || !setupFinished.get()) return
        send()
        reportedDay.set(day)
    }

    companion object {
        const val EVENT = "Installation active"

        /** Which of the other switches are on, to tell how much of what is in use the other events speak for. */
        fun properties(consent: TelemetryConsent): Map<String, Any> = mapOf(
            "usage_statistics" to consent.usageStatistics,
            "crash_reports" to consent.crashReports,
        )

        private const val NEVER = Long.MIN_VALUE
    }
}
