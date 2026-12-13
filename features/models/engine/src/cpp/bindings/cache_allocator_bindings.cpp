#include <allocator.h>
#include <jni.h>

#include "bindings/native_names.h"

extern "C" JNIEXPORT jlong JNICALL NCNN_NATIVE(createCacheAllocator)(JNIEnv*, jclass) {
    return reinterpret_cast<jlong>(new ncnn::UnlockedPoolAllocator());
}

extern "C" JNIEXPORT void JNICALL NCNN_NATIVE(destroyCacheAllocator)(JNIEnv*, jclass, jlong allocator) {
    delete reinterpret_cast<ncnn::UnlockedPoolAllocator*>(allocator);
}
