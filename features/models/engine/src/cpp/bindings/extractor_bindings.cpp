#include <jni.h>
#include <net.h>

#include <vector>

#include "bindings/java_exceptions.h"
#include "bindings/java_strings.h"
#include "bindings/mat_shapes.h"
#include "bindings/native_names.h"

static ncnn::Extractor* extractorOf(jlong extractor) { return reinterpret_cast<ncnn::Extractor*>(extractor); }

static bool input(JNIEnv* env, jlong extractor, jstring name, const ncnn::Mat& mat) {
    Utf8String blob(env, name);
    if (blob.get() == nullptr) return false;
    if (extractorOf(extractor)->input(blob.get(), mat) != 0) {
        throwIllegalState(env, "The graph has no input %s", blob.get());
        return false;
    }
    return true;
}

template <typename Array, typename Element>
static void inputArray(JNIEnv* env, jlong extractor, jstring name, Array data, jintArray shape,
                       void (JNIEnv::*read)(Array, jsize, jsize, Element*)) {
    std::vector<int> dimensions(env->GetArrayLength(shape));
    env->GetIntArrayRegion(shape, 0, static_cast<jsize>(dimensions.size()), dimensions.data());
    ncnn::Mat mat = createMat(dimensions);
    if (mat.empty()) {
        throwIllegalState(env, "Can't make a tensor of %zu dimensions", dimensions.size());
        return;
    }
    const jsize plane = static_cast<jsize>(static_cast<size_t>(mat.w) * mat.h * mat.d);
    if (static_cast<size_t>(plane) * mat.c != static_cast<size_t>(env->GetArrayLength(data))) {
        throwIllegalState(env, "The data doesn't fill its shape");
        return;
    }
    for (int channel = 0; channel < mat.c; channel++) {
        (env->*read)(data, channel * plane, plane, mat.channel(channel));
    }
    input(env, extractor, name, mat);
}

extern "C" JNIEXPORT jlong JNICALL NCNN_NATIVE(createExtractor)(JNIEnv*, jclass, jlong net, jlong cacheAllocator) {
    auto* extractor = new ncnn::Extractor(reinterpret_cast<ncnn::Net*>(net)->create_extractor());
    if (cacheAllocator != 0) {
        extractor->set_kvcache_allocator(reinterpret_cast<ncnn::Allocator*>(cacheAllocator));
    }
    return reinterpret_cast<jlong>(extractor);
}

extern "C" JNIEXPORT void JNICALL NCNN_NATIVE(destroyExtractor)(JNIEnv*, jclass, jlong extractor) {
    delete extractorOf(extractor);
}

extern "C" JNIEXPORT void JNICALL NCNN_NATIVE(inputFloats)(JNIEnv* env, jclass, jlong extractor, jstring name,
                                                           jfloatArray data, jintArray shape) {
    inputArray<jfloatArray, jfloat>(env, extractor, name, data, shape, &JNIEnv::GetFloatArrayRegion);
}

extern "C" JNIEXPORT void JNICALL NCNN_NATIVE(inputInts)(JNIEnv* env, jclass, jlong extractor, jstring name,
                                                         jintArray data, jintArray shape) {
    inputArray<jintArray, jint>(env, extractor, name, data, shape, &JNIEnv::GetIntArrayRegion);
}

extern "C" JNIEXPORT void JNICALL NCNN_NATIVE(inputTensor)(JNIEnv* env, jclass, jlong extractor, jstring name,
                                                        jlong mat) {
    input(env, extractor, name, mat != 0 ? *reinterpret_cast<ncnn::Mat*>(mat) : ncnn::Mat());
}

extern "C" JNIEXPORT jlong JNICALL NCNN_NATIVE(extract)(JNIEnv* env, jclass, jlong extractor, jstring name,
                                                        jboolean keepLayout) {
    Utf8String blob(env, name);
    if (blob.get() == nullptr) return 0;
    ncnn::Mat out;
    const int result = extractorOf(extractor)->extract(blob.get(), out, keepLayout ? 1 : 0);
    if (result != 0) {
        throwIllegalState(env, "ncnn can't compute %s: error %d", blob.get(), result);
        return 0;
    }
    return reinterpret_cast<jlong>(new ncnn::Mat(out));
}
