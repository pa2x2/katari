#pragma once

#include <jni.h>

class Utf8String {
public:
    Utf8String(JNIEnv* env, jstring string) : env(env), string(string), chars(env->GetStringUTFChars(string, nullptr)) {}

    ~Utf8String() {
        if (chars != nullptr) env->ReleaseStringUTFChars(string, chars);
    }

    Utf8String(const Utf8String&) = delete;
    Utf8String& operator=(const Utf8String&) = delete;

    const char* get() const { return chars; }

private:
    JNIEnv* env;
    jstring string;
    const char* chars;
};
