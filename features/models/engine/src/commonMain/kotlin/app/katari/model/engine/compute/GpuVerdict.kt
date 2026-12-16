package app.katari.model.engine.compute

import app.katari.model.engine.gpu.GpuCheck

/** What Automatic learned about the GPU with [identity]; [Crashed] holds for any GPU, so its identity is empty. */
internal data class GpuVerdict(val identity: String, val outcome: Outcome) {
    enum class Outcome {
        Passed,
        Mismatched,
        Failed,
        Slower,
        Crashed,
    }

    fun encode(): String = "${outcome.name}$SEPARATOR$identity"

    companion object {
        val Crashed = GpuVerdict(identity = "", Outcome.Crashed)

        private const val SEPARATOR = '\n'

        fun decode(stored: String): GpuVerdict? {
            val outcome = Outcome.entries.firstOrNull { it.name == stored.substringBefore(SEPARATOR) } ?: return null
            return GpuVerdict(stored.substringAfter(SEPARATOR), outcome)
        }

        fun of(identity: String, check: GpuCheck): GpuVerdict = GpuVerdict(
            identity,
            when (check) {
                GpuCheck.Passed -> Outcome.Passed
                GpuCheck.Mismatch -> Outcome.Mismatched
                GpuCheck.NoDevice, GpuCheck.Failed -> Outcome.Failed
                GpuCheck.Slower -> Outcome.Slower
            },
        )
    }
}
