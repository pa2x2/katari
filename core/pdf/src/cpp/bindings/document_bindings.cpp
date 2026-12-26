#include <fpdf_catalog.h>
#include <fpdfview.h>
#include <string>

#include "bindings/java_values.h"
#include "bindings/native_names.h"

extern "C" JNIEXPORT void JNICALL PDFIUM_NATIVE(initialize)(JNIEnv*, jclass) {
    FPDF_LIBRARY_CONFIG config = {};
    config.version = 2;
    FPDF_InitLibraryWithConfig(&config);
}

extern "C" JNIEXPORT jlong JNICALL PDFIUM_NATIVE(openDocument)(JNIEnv* env, jclass, jbyteArray path) {
    std::string file(static_cast<size_t>(env->GetArrayLength(path)), '\0');
    env->GetByteArrayRegion(path, 0, static_cast<jsize>(file.size()), reinterpret_cast<jbyte*>(&file[0]));
    return toJava(FPDF_LoadDocument(file.c_str(), nullptr));
}

extern "C" JNIEXPORT jint JNICALL PDFIUM_NATIVE(lastError)(JNIEnv*, jclass) {
    return static_cast<jint>(FPDF_GetLastError());
}

extern "C" JNIEXPORT void JNICALL PDFIUM_NATIVE(closeDocument)(JNIEnv*, jclass, jlong document) {
    FPDF_CloseDocument(fromJava<FPDF_DOCUMENT>(document));
}

extern "C" JNIEXPORT jint JNICALL PDFIUM_NATIVE(pageCount)(JNIEnv*, jclass, jlong document) {
    return FPDF_GetPageCount(fromJava<FPDF_DOCUMENT>(document));
}

extern "C" JNIEXPORT jstring JNICALL PDFIUM_NATIVE(language)(JNIEnv* env, jclass, jlong document) {
    return readUtf16(env, [&](void* buffer, unsigned long bytes) {
        return FPDFCatalog_GetLanguage(fromJava<FPDF_DOCUMENT>(document), static_cast<FPDF_WCHAR*>(buffer), bytes);
    });
}
