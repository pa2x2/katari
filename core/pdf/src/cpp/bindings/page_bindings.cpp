#include <fpdf_edit.h>
#include <fpdfview.h>

#include "bindings/java_values.h"
#include "bindings/native_names.h"
#include "pages/open_page.h"
#include "pages/page_drawing.h"

extern "C" JNIEXPORT jlong JNICALL PDFIUM_NATIVE(openPage)(JNIEnv*, jclass, jlong document, jint index) {
    return toJava(OpenPage::open(fromJava<FPDF_DOCUMENT>(document), index));
}

extern "C" JNIEXPORT void JNICALL PDFIUM_NATIVE(closePage)(JNIEnv*, jclass, jlong page) {
    delete fromJava<OpenPage*>(page);
}

extern "C" JNIEXPORT jfloatArray JNICALL PDFIUM_NATIVE(pageBox)(JNIEnv* env, jclass, jlong page) {
    FS_RECTF box = {};
    FPDF_GetPageBoundingBox(fromJava<OpenPage*>(page)->page, &box);
    return toJava(env, std::vector<jfloat>{box.left, box.bottom, box.right, box.top});
}

extern "C" JNIEXPORT jint JNICALL PDFIUM_NATIVE(pageRotation)(JNIEnv*, jclass, jlong page) {
    return FPDFPage_GetRotation(fromJava<OpenPage*>(page)->page);
}

extern "C" JNIEXPORT jfloatArray JNICALL PDFIUM_NATIVE(pageSize)(JNIEnv* env, jclass, jlong document, jint index) {
    FS_SIZEF size = {};
    if (!FPDF_GetPageSizeByIndexF(fromJava<FPDF_DOCUMENT>(document), index, &size)) return nullptr;
    return toJava(env, std::vector<jfloat>{size.width, size.height});
}

extern "C" JNIEXPORT jboolean JNICALL PDFIUM_NATIVE(drawPage)(JNIEnv* env, jclass, jlong document, jint index,
                                                              jintArray argb, jint width, jint height,
                                                              jboolean annotations) {
    jsize size = env->GetArrayLength(argb);
    std::vector<jint> pixels(static_cast<size_t>(size));
    env->GetIntArrayRegion(argb, 0, size, pixels.data());
    if (!drawPage(fromJava<FPDF_DOCUMENT>(document), index, pixels.data(), width, height, annotations)) {
        return JNI_FALSE;
    }
    env->SetIntArrayRegion(argb, 0, size, pixels.data());
    return JNI_TRUE;
}
