package app.katari.core.work.inprocess

import app.katari.core.work.WorkBackoff
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import logcat.LogPriority
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM
import tachiyomi.core.common.util.system.logcat

/**
 * The work [InProcessWork] has that hasn't ended, and its periodic schedules with when each last ran, kept in [file] so
 * that the next launch goes on with them. Each change is written at once, as the app may quit at any time.
 */
class PersistedWork(private val file: Path) {
    private val fileSystem = FileSystem.SYSTEM
    private val pending = LinkedHashMap<String, KeptWork>()
    private val schedules = LinkedHashMap<String, KeptSchedule>()

    init {
        val saved = read()
        saved.pending.associateByTo(pending, KeptWork::id)
        schedules.putAll(saved.schedules)
    }

    /** The work that hasn't ended, in the order it was added. */
    @Synchronized
    fun pending(): List<KeptWork> = pending.values.sortedBy(KeptWork::queuedAt)

    @Synchronized
    fun schedules(): Map<String, KeptSchedule> = schedules.toMap()

    @Synchronized
    fun add(work: KeptWork) {
        pending[work.id] = work
        write()
    }

    @Synchronized
    fun remove(id: String) {
        if (pending.remove(id) != null) write()
    }

    @Synchronized
    fun lastRunAt(scheduleName: String): Long? = schedules[scheduleName]?.lastRunAt

    /** Keeps [schedule] as [name], with the last run and the first run's time it had; returns it with those. */
    @Synchronized
    fun putSchedule(name: String, schedule: KeptSchedule): KeptSchedule {
        val had = schedules[name]
        val kept = schedule.copy(
            lastRunAt = had?.lastRunAt ?: schedule.lastRunAt,
            firstRunAt = had?.firstRunAt ?: schedule.firstRunAt,
        )
        schedules[name] = kept
        write()
        return kept
    }

    @Synchronized
    fun recordScheduledRun(name: String, at: Long) {
        val schedule = schedules[name] ?: return
        schedules[name] = schedule.copy(lastRunAt = at)
        write()
    }

    @Synchronized
    fun removeSchedule(name: String) {
        if (schedules.remove(name) != null) write()
    }

    private fun read(): SavedWork {
        if (!fileSystem.exists(file)) return SavedWork()
        return try {
            json.decodeFromString(SavedWork.serializer(), fileSystem.read(file) { readUtf8() })
        } catch (e: IOException) {
            logcat(LogPriority.ERROR, e) { "Can't read the work left pending" }
            SavedWork()
        } catch (e: SerializationException) {
            logcat(LogPriority.ERROR, e) { "Can't read the work left pending" }
            SavedWork()
        }
    }

    private fun write() {
        val saved = SavedWork(pending.values.toList(), schedules.toMap())
        try {
            // Written beside the file and moved over it, so quitting while writing leaves the last whole state.
            val temporary = file.parent!! / "${file.name}.tmp"
            fileSystem.write(temporary) { writeUtf8(json.encodeToString(SavedWork.serializer(), saved)) }
            fileSystem.atomicMove(temporary, file)
        } catch (e: IOException) {
            logcat(LogPriority.ERROR, e) { "Can't keep the pending work for the next launch" }
        }
    }

    @Serializable
    private data class SavedWork(
        val pending: List<KeptWork> = emptyList(),
        val schedules: Map<String, KeptSchedule> = emptyMap(),
    )

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}

/** What a run of kept work takes, however it was asked for. */
internal interface RunnableWork {
    val kind: String
    val input: Map<String, String>
    val needsNetwork: Boolean
    val backoff: WorkBackoff
}

/**
 * Work that hadn't ended.
 *
 * @property storedName null in work an earlier version kept, which goes by its kind.
 * @property notBefore when it may run first, in milliseconds since the epoch.
 */
@Serializable
data class KeptWork(
    val id: String,
    override val kind: String,
    override val input: Map<String, String>,
    val queuedAt: Long,
    @SerialName("name") private val storedName: String? = null,
    override val needsNetwork: Boolean = false,
    override val backoff: WorkBackoff = WorkBackoff.DEFAULT,
    val notBefore: Long? = null,
) : RunnableWork {
    val name: String
        get() = storedName ?: kind
}

/**
 * A periodic schedule.
 *
 * @property firstRunAt when it runs while it hasn't run yet; null in one an earlier version kept.
 * @property intervalMillis null in one an earlier version kept, which rests until it is set up again.
 */
@Serializable
data class KeptSchedule(
    override val kind: String,
    override val input: Map<String, String>,
    val lastRunAt: Long? = null,
    val firstRunAt: Long? = null,
    val intervalMillis: Long? = null,
    override val needsNetwork: Boolean = false,
    override val backoff: WorkBackoff = WorkBackoff.DEFAULT,
) : RunnableWork
