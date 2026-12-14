#include <allocator.h>
#include <jni.h>
#include <mat.h>

#include "bindings/java_exceptions.h"
#include "bindings/mat_shapes.h"
#include "bindings/native_names.h"

static const ncnn::Mat& matOf(jlong mat) { return *reinterpret_cast<ncnn::Mat*>(mat); }

extern "C" JNIEXPORT jintArray JNICALL NCNN_NATIVE(tensorShape)(JNIEnv* env, jclass, jlong mat) {
    const std::vector<int> shape = shapeOf(matOf(mat));
    jintArray array = env->NewIntArray(static_cast<jsize>(shape.size()));
    if (array != nullptr) env->SetIntArrayRegion(array, 0, static_cast<jsize>(shape.size()), shape.data());
    return array;
}

extern "C" JNIEXPORT jfloatArray JNICALL NCNN_NATIVE(tensorFloats)(JNIEnv* env, jclass, jlong mat) {
    const ncnn::Mat& values = matOf(mat);
    if (values.elemsize != 4u || values.elempack != 1) {
        throwIllegalState(env, "The tensor keeps ncnn's layout and holds no plain floats");
        return nullptr;
    }
    const jsize plane = static_cast<jsize>(static_cast<size_t>(values.w) * values.h * values.d);
    jfloatArray array = env->NewFloatArray(plane * values.c);
    if (array == nullptr) return nullptr;
    for (int channel = 0; channel < values.c; channel++) {
        env->SetFloatArrayRegion(array, channel * plane, plane, values.channel(channel));
    }
    return array;
}

extern "C" JNIEXPORT jlong JNICALL NCNN_NATIVE(copyTensor)(JNIEnv* env, jclass, jlong mat, jlong allocator) {
    ncnn::Mat copy = matOf(mat).clone(reinterpret_cast<ncnn::Allocator*>(allocator));
    if (copy.empty() && !matOf(mat).empty()) {
        throwIllegalState(env, "No memory to copy a tensor");
        return 0;
    }
    return reinterpret_cast<jlong>(new ncnn::Mat(copy));
}

extern "C" JNIEXPORT void JNICALL NCNN_NATIVE(destroyTensor)(JNIEnv*, jclass, jlong mat) {
    delete reinterpret_cast<ncnn::Mat*>(mat);
}
