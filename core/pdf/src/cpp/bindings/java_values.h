#pragma once

#include <cstdint>
#include <jni.h>
#include <vector>

template <typename Handle>
Handle fromJava(jlong handle) {
    return reinterpret_cast<Handle>(static_cast<uintptr_t>(handle));
}

template <typename Handle>
jlong toJava(Handle handle) {
    return static_cast<jlong>(reinterpret_cast<uintptr_t>(handle));
}

inline jfloatArray toJava(JNIEnv* env, const std::vector<jfloat>& values) {
    auto size = static_cast<jsize>(values.size());
    jfloatArray array = env->NewFloatArray(size);
    if (array != nullptr) env->SetFloatArrayRegion(array, 0, size, values.data());
    return array;
}

inline jintArray toJava(JNIEnv* env, const std::vector<jint>& values) {
    auto size = static_cast<jsize>(values.size());
    jintArray array = env->NewIntArray(size);
    if (array != nullptr) env->SetIntArrayRegion(array, 0, size, values.data());
    return array;
}

inline jlongArray toJava(JNIEnv* env, const std::vector<jlong>& values) {
    auto size = static_cast<jsize>(values.size());
    jlongArray array = env->NewLongArray(size);
    if (array != nullptr) env->SetLongArrayRegion(array, 0, size, values.data());
    return array;
}

/**
 * The text [read] writes as UTF-16LE into a buffer of the given number of bytes, returning the bytes it needs with the
 * closing NUL, or null without any.
 */
template <typename Read>
jstring readUtf16(JNIEnv* env, Read read) {
    unsigned long bytes = read(nullptr, 0);
    if (bytes <= sizeof(jchar)) return nullptr;
    std::vector<jchar> text(bytes / sizeof(jchar));
    read(text.data(), bytes);
    return env->NewString(text.data(), static_cast<jsize>(text.size() - 1));
}

/**
 * The bytes [read] writes into a buffer of the given number of bytes, returning the bytes it needs with the closing
 * NUL, or null without any. They come from the file and may not be valid text, which NewStringUTF aborts on.
 */
template <typename Read>
jbyteArray readBytes(JNIEnv* env, Read read) {
    size_t bytes = read(nullptr, 0);
    if (bytes <= 1) return nullptr;
    std::vector<char> text(bytes);
    read(text.data(), bytes);
    auto size = static_cast<jsize>(bytes - 1);
    jbyteArray array = env->NewByteArray(size);
    if (array != nullptr) env->SetByteArrayRegion(array, 0, size, reinterpret_cast<const jbyte*>(text.data()));
    return array;
}
