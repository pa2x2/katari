#pragma once

#include <jni.h>

void throwIllegalState(JNIEnv* env, const char* format, ...) __attribute__((format(printf, 2, 3)));
