#include "nets/net_options.h"

#include <gpu.h>

#include <cstdint>

#include "gpu/gpu_instance.h"

namespace {

constexpr uint32_t kArmVendorId = 0x13b5;

}  // namespace

void configureNet(ncnn::Option& options, int threads, bool halfPrecision, bool gpu) {
    options.num_threads = threads;
    options.use_vulkan_compute = gpu && gpuAvailable();
    // fp16 on Vulkan lost 10 of r50vd's 17 detections on a test page.
    const bool half = halfPrecision && !options.use_vulkan_compute;
    options.use_fp16_packed = half;
    options.use_fp16_storage = half;
    options.use_fp16_arithmetic = half;
    // ncnn's subgroup shaders made a ViT encoder's matrix layers about 20 times slower on the Pixel 6a's Mali-G78.
    if (options.use_vulkan_compute && ncnn::get_gpu_info().vendor_id() == kArmVendorId) {
        options.use_subgroup_ops = false;
    }
}
