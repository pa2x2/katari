package app.katari.model.engine.gpu

import dev.zacsweers.metro.Inject

/** A quit runs shutdown hooks and a crash in native code doesn't, so every run left unfinished counts as a crash. */
@Inject
class DesktopProcessEndings : ProcessEndings {
    override val currentProcessId: Long
        get() = ProcessHandle.current().pid()

    override fun crashed(processId: Long): Boolean = true

    override fun onQuit(action: () -> Unit) {
        Runtime.getRuntime().addShutdownHook(Thread(action, "ncnn-gpu-run-quit"))
    }
}
