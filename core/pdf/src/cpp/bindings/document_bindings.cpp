#include <fpdf_catalog.h>
#include <fpdf_doc.h>
#include <fpdfview.h>
#include <string>

#include "bindings/java_values.h"
#include "bindings/native_names.h"
#include "files/descriptor_file.h"

static std::string toString(JNIEnv* env, jbyteArray bytes) {
    std::string text(static_cast<size_t>(env->GetArrayLength(bytes)), '\0');
    env->GetByteArrayRegion(bytes, 0, static_cast<jsize>(text.size()), reinterpret_cast<jbyte*>(&text[0]));
    return text;
}

extern "C" JNIEXPORT void JNICALL PDFIUM_NATIVE(initialize)(JNIEnv*, jclass) {
    FPDF_LIBRARY_CONFIG config = {};
    config.version = 2;
    FPDF_InitLibraryWithConfig(&config);
}

extern "C" JNIEXPORT jlong JNICALL PDFIUM_NATIVE(openDocument)(JNIEnv* env, jclass, jbyteArray path) {
    return toJava(FPDF_LoadDocument(toString(env, path).c_str(), nullptr));
}

extern "C" JNIEXPORT jlong JNICALL PDFIUM_NATIVE(openDescriptor)(JNIEnv*, jclass, jint descriptor) {
    return toJava(DescriptorFile::open(descriptor));
}

extern "C" JNIEXPORT void JNICALL PDFIUM_NATIVE(closeDescriptor)(JNIEnv*, jclass, jlong file) {
    delete fromJava<DescriptorFile*>(file);
}

extern "C" JNIEXPORT jlong JNICALL PDFIUM_NATIVE(openDocumentIn)(JNIEnv*, jclass, jlong file) {
    return toJava(FPDF_LoadCustomDocument(&fromJava<DescriptorFile*>(file)->access, nullptr));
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

extern "C" JNIEXPORT jstring JNICALL PDFIUM_NATIVE(information)(JNIEnv* env, jclass, jlong document, jbyteArray name) {
    std::string tag = toString(env, name);
    return readUtf16(env, [&](void* buffer, unsigned long bytes) {
        return FPDF_GetMetaText(fromJava<FPDF_DOCUMENT>(document), tag.c_str(), buffer, bytes);
    });
}
