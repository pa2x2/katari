#pragma once

enum class GpuCheck {
    Passed = 0,
    NoDevice = 1,
    Mismatch = 2,
    Failed = 3,
    Slower = 4,
};

/** Whether the GPU gives the CPU's results, then whether it runs models faster than the CPU does with [threads]. */
GpuCheck checkGpu(int threads);
