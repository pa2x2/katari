#pragma once

enum class GpuSpeed {
    Faster,
    Slower,
    Failed,
};

/** Times a convolution block and a transformer block on the GPU and on the CPU, as models run there with [threads]. */
GpuSpeed compareGpuSpeed(int threads);
