#include <jni.h>
#include <net.h>

#if NCNN_VULKAN
#include <gpu.h>
#endif

#include <mutex>

#include "bindings/java_exceptions.h"
#include "bindings/java_strings.h"
#include "bindings/native_names.h"
#include "layers/custom_layers.h"

static bool gpuAvailable() {
#if NCNN_VULKAN
    static std::once_flag created;
    static bool available = false;
    std::call_once(created, [] { available = ncnn::create_gpu_instance() == 0 && ncnn::get_gpu_count() > 0; });
    return available;
#else
    return false;
#endif
}

extern "C" JNIEXPORT jlong JNICALL NCNN_NATIVE(createNet)(JNIEnv* env, jclass, jstring param, jstring weights,
                                                          jint threads, jboolean halfPrecision, jboolean gpu) {
    Utf8String paramPath(env, param);
    Utf8String weightsPath(env, weights);
    if (paramPath.get() == nullptr || weightsPath.get() == nullptr) return 0;
    auto* net = new ncnn::Net();
    net->opt.num_threads = threads;
    net->opt.use_vulkan_compute = gpu && gpuAvailable();
    // fp16 on Vulkan lost 10 of r50vd's 17 detections on a test page; fp32 there still beats the CPU twofold.
    const bool half = halfPrecision && !net->opt.use_vulkan_compute;
    net->opt.use_fp16_packed = half;
    net->opt.use_fp16_storage = half;
    net->opt.use_fp16_arithmetic = half;
    registerCustomLayers(*net);
    if (net->load_param(paramPath.get()) != 0) {
        delete net;
        throwIllegalState(env, "ncnn can't load the graph %s", paramPath.get());
        return 0;
    }
    if (net->load_model(weightsPath.get()) != 0) {
        delete net;
        throwIllegalState(env, "ncnn can't load the weights %s", weightsPath.get());
        return 0;
    }
    return reinterpret_cast<jlong>(net);
}

extern "C" JNIEXPORT void JNICALL NCNN_NATIVE(destroyNet)(JNIEnv*, jclass, jlong net) {
    delete reinterpret_cast<ncnn::Net*>(net);
}
