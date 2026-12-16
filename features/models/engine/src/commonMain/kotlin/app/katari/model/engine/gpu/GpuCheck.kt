package app.katari.model.engine.gpu

/** How the GPU did on nets run on it and on the CPU, for results then speed; in the order the native check reports. */
enum class GpuCheck {
    Passed,
    NoDevice,
    Mismatch,
    Failed,
    Slower,
}
