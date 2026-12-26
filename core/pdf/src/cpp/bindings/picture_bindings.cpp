#include <algorithm>

#include "bindings/java_values.h"
#include "bindings/native_names.h"
#include "pages/open_page.h"
#include "pages/rendered_picture.h"

extern "C" JNIEXPORT jfloatArray JNICALL PDFIUM_NATIVE(pictureBoxes)(JNIEnv* env, jclass, jlong page) {
    std::vector<jfloat> boxes;
    for (const PagePicture& picture : fromJava<OpenPage*>(page)->pictures) {
        const FS_MATRIX& matrix = picture.toPage;
        auto x = std::minmax({matrix.e, matrix.e + matrix.a, matrix.e + matrix.c, matrix.e + matrix.a + matrix.c});
        auto y = std::minmax({matrix.f, matrix.f + matrix.b, matrix.f + matrix.d, matrix.f + matrix.b + matrix.d});
        boxes.insert(boxes.end(), {x.first, y.first, x.second, y.second});
    }
    return toJava(env, boxes);
}

extern "C" JNIEXPORT jlong JNICALL PDFIUM_NATIVE(renderPicture)(JNIEnv*, jclass, jlong document, jlong handle,
                                                                jint index, jint maxSide) {
    auto* page = fromJava<OpenPage*>(handle);
    if (index < 0 || static_cast<size_t>(index) >= page->pictures.size()) return 0;
    return toJava(
        RenderedPicture::render(fromJava<FPDF_DOCUMENT>(document), page->page, page->pictures[index], maxSide)
    );
}

extern "C" JNIEXPORT jlong JNICALL PDFIUM_NATIVE(renderPage)(JNIEnv*, jclass, jlong page, jint maxSide) {
    return toJava(RenderedPicture::renderPage(fromJava<OpenPage*>(page)->page, maxSide));
}

extern "C" JNIEXPORT void JNICALL PDFIUM_NATIVE(destroyPicture)(JNIEnv*, jclass, jlong picture) {
    delete fromJava<RenderedPicture*>(picture);
}

extern "C" JNIEXPORT jint JNICALL PDFIUM_NATIVE(pictureWidth)(JNIEnv*, jclass, jlong picture) {
    return fromJava<RenderedPicture*>(picture)->width();
}

extern "C" JNIEXPORT jint JNICALL PDFIUM_NATIVE(pictureHeight)(JNIEnv*, jclass, jlong picture) {
    return fromJava<RenderedPicture*>(picture)->height();
}

extern "C" JNIEXPORT jintArray JNICALL PDFIUM_NATIVE(picturePixels)(JNIEnv* env, jclass, jlong handle) {
    auto* picture = fromJava<RenderedPicture*>(handle);
    int width = picture->width();
    int height = picture->height();
    jintArray pixels = env->NewIntArray(width * height);
    if (pixels == nullptr) return nullptr;
    std::vector<jint> row(static_cast<size_t>(width));
    for (int y = 0; y < height; y++) {
        picture->readRow(y, row.data());
        env->SetIntArrayRegion(pixels, y * width, width, row.data());
    }
    return pixels;
}
