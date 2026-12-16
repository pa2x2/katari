#include <gpu.h>
#include <jni.h>
#include <platform.h>

#include <cstdio>

#include "bindings/native_names.h"
#include "gpu/gpu_check.h"
#include "gpu/gpu_instance.h"

extern "C" JNIEXPORT jint JNICALL NCNN_NATIVE(checkGpu)(JNIEnv*, jclass, jint threads) {
    return static_cast<jint>(checkGpu(threads));
}

extern "C" JNIEXPORT jobjectArray JNICALL NCNN_NATIVE(gpuDevice)(JNIEnv* env, jclass) {
    if (!gpuAvailable()) return nullptr;
    const ncnn::GpuInfo& info = ncnn::get_gpu_info();
    char identity[512];
    std::snprintf(identity, sizeof(identity), "%s|%u|%u|%s", info.device_name(), info.driver_version(),
                  info.api_version(), NCNN_VERSION_STRING);
    jobjectArray device = env->NewObjectArray(2, env->FindClass("java/lang/String"), nullptr);
    if (device == nullptr) return nullptr;
    env->SetObjectArrayElement(device, 0, env->NewStringUTF(info.device_name()));
    env->SetObjectArrayElement(device, 1, env->NewStringUTF(identity));
    return device;
}
