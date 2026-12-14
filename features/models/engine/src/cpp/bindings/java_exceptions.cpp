#include "bindings/java_exceptions.h"

#include <cstdarg>
#include <cstdio>

void throwIllegalState(JNIEnv* env, const char* format, ...) {
    char message[512];
    va_list arguments;
    va_start(arguments, format);
    vsnprintf(message, sizeof(message), format, arguments);
    va_end(arguments);
    jclass type = env->FindClass("java/lang/IllegalStateException");
    if (type != nullptr) env->ThrowNew(type, message);
}
