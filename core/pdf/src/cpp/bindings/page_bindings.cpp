#include <fpdf_edit.h>
#include <fpdfview.h>

#include "bindings/java_values.h"
#include "bindings/native_names.h"
#include "pages/open_page.h"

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
