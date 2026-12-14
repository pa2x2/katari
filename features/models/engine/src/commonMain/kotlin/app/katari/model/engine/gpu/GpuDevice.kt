package app.katari.model.engine.gpu

/** [identity] changes with the GPU, its driver and the engine, each of which can change how nets run on it. */
data class GpuDevice(val name: String, val identity: String)
