#include <cmath>
#include <fpdf_doc.h>
#include <fpdfview.h>

#include "bindings/java_values.h"
#include "bindings/native_names.h"

extern "C" JNIEXPORT jlong JNICALL PDFIUM_NATIVE(firstBookmark)(JNIEnv*, jclass, jlong document, jlong parent) {
    return toJava(FPDFBookmark_GetFirstChild(fromJava<FPDF_DOCUMENT>(document), fromJava<FPDF_BOOKMARK>(parent)));
}

extern "C" JNIEXPORT jlong JNICALL PDFIUM_NATIVE(nextBookmark)(JNIEnv*, jclass, jlong document, jlong bookmark) {
    return toJava(FPDFBookmark_GetNextSibling(fromJava<FPDF_DOCUMENT>(document), fromJava<FPDF_BOOKMARK>(bookmark)));
}

extern "C" JNIEXPORT jstring JNICALL PDFIUM_NATIVE(bookmarkTitle)(JNIEnv* env, jclass, jlong bookmark) {
    return readUtf16(env, [&](void* buffer, unsigned long bytes) {
        return FPDFBookmark_GetTitle(fromJava<FPDF_BOOKMARK>(bookmark), buffer, bytes);
    });
}

extern "C" JNIEXPORT jlong JNICALL PDFIUM_NATIVE(bookmarkDestination)(JNIEnv*, jclass, jlong document,
                                                                      jlong bookmark) {
    auto pdf = fromJava<FPDF_DOCUMENT>(document);
    auto item = fromJava<FPDF_BOOKMARK>(bookmark);
    FPDF_DEST destination = FPDFBookmark_GetDest(pdf, item);
    if (destination != nullptr) return toJava(destination);
    FPDF_ACTION action = FPDFBookmark_GetAction(item);
    if (action == nullptr || FPDFAction_GetType(action) != PDFACTION_GOTO) return 0;
    return toJava(FPDFAction_GetDest(pdf, action));
}

extern "C" JNIEXPORT jint JNICALL PDFIUM_NATIVE(destinationPage)(JNIEnv*, jclass, jlong document, jlong destination) {
    return FPDFDest_GetDestPageIndex(fromJava<FPDF_DOCUMENT>(document), fromJava<FPDF_DEST>(destination));
}

extern "C" JNIEXPORT jfloatArray JNICALL PDFIUM_NATIVE(destinationPoint)(JNIEnv* env, jclass, jlong destination) {
    unsigned long count = 0;
    FS_FLOAT values[4] = {};
    unsigned long view = FPDFDest_GetView(fromJava<FPDF_DEST>(destination), &count, values);
    float x = NAN;
    float y = NAN;
    if (view == PDFDEST_VIEW_XYZ) {
        FPDF_BOOL hasX = false;
        FPDF_BOOL hasY = false;
        FPDF_BOOL hasZoom = false;
        FS_FLOAT left = 0;
        FS_FLOAT top = 0;
        FS_FLOAT zoom = 0;
        FPDFDest_GetLocationInPage(fromJava<FPDF_DEST>(destination), &hasX, &hasY, &hasZoom, &left, &top, &zoom);
        if (hasX) x = left;
        if (hasY) y = top;
    } else if ((view == PDFDEST_VIEW_FITH || view == PDFDEST_VIEW_FITBH) && count > 0) {
        y = values[0];
    } else if ((view == PDFDEST_VIEW_FITV || view == PDFDEST_VIEW_FITBV) && count > 0) {
        x = values[0];
    } else if (view == PDFDEST_VIEW_FITR && count > 3) {
        x = values[0];
        y = values[3];
    }
    return toJava(env, std::vector<jfloat>{x, y});
}
