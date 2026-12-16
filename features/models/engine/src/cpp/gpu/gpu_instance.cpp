#include "gpu/gpu_instance.h"

#include <gpu.h>

#include <mutex>

bool gpuAvailable() {
    static std::once_flag created;
    static bool available = false;
    std::call_once(created, [] { available = ncnn::create_gpu_instance() == 0 && ncnn::get_gpu_count() > 0; });
    return available;
}
