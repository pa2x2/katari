#include <algorithm>
#include <fpdf_doc.h>

#include "bindings/java_values.h"
#include "bindings/native_names.h"
#include "pages/open_page.h"

extern "C" JNIEXPORT jlongArray JNICALL PDFIUM_NATIVE(links)(JNIEnv* env, jclass, jlong page) {
    std::vector<jlong> links;
    int position = 0;
    FPDF_LINK link = nullptr;
    while (FPDFLink_Enumerate(fromJava<OpenPage*>(page)->page, &position, &link)) links.push_back(toJava(link));
    return toJava(env, links);
}

extern "C" JNIEXPORT jfloatArray JNICALL PDFIUM_NATIVE(linkAreas)(JNIEnv* env, jclass, jlong handle) {
    auto link = fromJava<FPDF_LINK>(handle);
    std::vector<jfloat> areas;
    // A link over several lines has a quad for each; its one rectangle would take in the text around them.
    int count = FPDFLink_CountQuadPoints(link);
    for (int index = 0; index < count; index++) {
        FS_QUADPOINTSF quad;
        if (!FPDFLink_GetQuadPoints(link, index, &quad)) continue;
        auto x = std::minmax({quad.x1, quad.x2, quad.x3, quad.x4});
        auto y = std::minmax({quad.y1, quad.y2, quad.y3, quad.y4});
        areas.insert(areas.end(), {x.first, y.first, x.second, y.second});
    }
    FS_RECTF box;
    if (areas.empty() && FPDFLink_GetAnnotRect(link, &box)) areas = {box.left, box.bottom, box.right, box.top};
    return toJava(env, areas);
}

extern "C" JNIEXPORT jlong JNICALL PDFIUM_NATIVE(linkDestination)(JNIEnv*, jclass, jlong document, jlong link) {
    auto pdf = fromJava<FPDF_DOCUMENT>(document);
    FPDF_DEST destination = FPDFLink_GetDest(pdf, fromJava<FPDF_LINK>(link));
    if (destination != nullptr) return toJava(destination);
    FPDF_ACTION action = FPDFLink_GetAction(fromJava<FPDF_LINK>(link));
    if (action == nullptr || FPDFAction_GetType(action) != PDFACTION_GOTO) return 0;
    return toJava(FPDFAction_GetDest(pdf, action));
}

extern "C" JNIEXPORT jbyteArray JNICALL PDFIUM_NATIVE(linkAddress)(JNIEnv* env, jclass, jlong document, jlong link) {
    FPDF_ACTION action = FPDFLink_GetAction(fromJava<FPDF_LINK>(link));
    if (action == nullptr || FPDFAction_GetType(action) != PDFACTION_URI) return nullptr;
    return readBytes(env, [&](char* buffer, size_t bytes) {
        return FPDFAction_GetURIPath(fromJava<FPDF_DOCUMENT>(document), action, buffer, bytes);
    });
}
