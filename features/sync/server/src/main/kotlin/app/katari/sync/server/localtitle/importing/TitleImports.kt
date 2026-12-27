package app.katari.sync.server.localtitle.importing

import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.server.localtitle.LocalTitles
import app.katari.sync.server.localtitle.editor.LibraryChange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

/** How far a title that was asked for is. */
internal sealed interface ImportState {
    /** Titles before it are copied first. */
    data object Waiting : ImportState

    class Copying(val copied: Long, val size: Long) : ImportState

    class Done(val title: LocalTitleId) : ImportState

    data object Stopped : ImportState

    class Failed(val problem: ImportProblem) : ImportState
}

/** The import of one title, from the folder at [place] in the [ImportFolder]. */
internal class TitleImport(val accountId: Long, val place: String, val library: List<LibraryChange>) {
    private val current = AtomicReference<ImportState>(ImportState.Waiting)

    val state: ImportState get() = current.get()

    /** Whether the person was shown how it ended. */
    @Volatile
    var isSeen = false

    val isGoing: Boolean get() = state.let { it is ImportState.Waiting || it is ImportState.Copying }

    /** Returns false for one that was stopped, which it stays unless it was too late for that. */
    fun moveTo(next: ImportState): Boolean {
        val now = current.updateAndGet { if (it is ImportState.Stopped && next !is ImportState.Done) it else next }
        return now !is ImportState.Stopped
    }
}

/**
 * Imports titles from [folder] one after the other, beside whatever else the server does, whether or not the page that
 * asked for them is still open. A server that stops drops those it wasn't done with.
 */
class TitleImports internal constructor(
    /** Null where the server imports from nowhere. */
    val folder: ImportFolder?,
    private val titles: LocalTitles,
    private val reading: FolderReading,
    private val importing: TitleImporting,
) {
    private val queue = Channel<TitleImport>(Channel.UNLIMITED)

    /** The last import of each folder, by account and place. */
    private val imports = ConcurrentHashMap<Long, ConcurrentHashMap<String, TitleImport>>()

    fun start(scope: CoroutineScope): Job = scope.launch(Dispatchers.IO) {
        for (import in queue) {
            if (import.state is ImportState.Waiting) run(import) { ensureActive() }
        }
    }

    /** Has the titles at [places] imported, each into the libraries [library] names, but for those going on already. */
    internal fun request(accountId: Long, places: Collection<String>, library: List<LibraryChange>) {
        val ofAccount = imports.getOrPut(accountId, ::ConcurrentHashMap)
        places.forEach { place ->
            val import = TitleImport(accountId, place, library)
            val isNew = ofAccount.compute(place) { _, last -> last?.takeIf { it.isGoing } ?: import } === import
            if (isNew) queue.trySend(import)
        }
    }

    /** Leaves out all titles that aren't imported yet. */
    fun stop(accountId: Long) = of(accountId).filter { it.isGoing }.forEach { val _ = it.moveTo(ImportState.Stopped) }

    internal fun of(accountId: Long): Collection<TitleImport> = imports[accountId]?.values.orEmpty()

    private fun run(import: TitleImport, checkServerRuns: () -> Unit) {
        val end = try {
            copy(import, checkServerRuns)
        } catch (_: CancellationException) {
            checkServerRuns()
            ImportState.Stopped
        } catch (e: IOException) {
            log.warn("Can't read the folder titles are imported from", e)
            ImportState.Failed(ImportProblem.Unreadable)
        } catch (e: Exception) {
            log.error("Importing a title failed", e)
            ImportState.Failed(ImportProblem.Other)
        }
        val _ = import.moveTo(end)
    }

    /** How it ended. Throws a [CancellationException] when it was stopped. */
    private fun copy(import: TitleImport, checkServerRuns: () -> Unit): ImportState {
        val found = folder?.titles()?.find { it.place == import.place }
        // As it is by now, which may not be as the page listed it
        val title = found?.let { reading.read(import.accountId, it, titles.folders(import.accountId)) }
        if (title !is FolderContent.Title) return ImportState.Failed(ImportProblem.Unreadable)
        var copied = 0L
        val problem = importing.import(import.accountId, found.name, title, import.library) { more ->
            checkServerRuns()
            copied += more
            if (!import.moveTo(ImportState.Copying(copied, title.size))) throw CancellationException("Stopped")
        }
        return if (problem == null) ImportState.Done(title.id) else ImportState.Failed(problem)
    }

    private companion object {
        val log = LoggerFactory.getLogger(TitleImports::class.java)
    }
}
