#include <cmath>
#include <fpdf_edit.h>
#include <fpdf_text.h>

#include "bindings/java_values.h"
#include "bindings/native_names.h"
#include "pages/open_page.h"

static jint codePoint(FPDF_TEXTPAGE text, int index) {
    // What a font without usable character codes draws can't be told from its number.
    if (FPDFText_HasUnicodeMapError(text, index) == 1) return 0xFFFD;
    // PDFium turns the hyphen of a word split over two lines into a control character.
    if (FPDFText_IsHyphen(text, index) == 1) return '-';
    return static_cast<jint>(FPDFText_GetUnicode(text, index));
}

extern "C" JNIEXPORT jintArray JNICALL PDFIUM_NATIVE(characters)(JNIEnv* env, jclass, jlong page) {
    FPDF_TEXTPAGE text = fromJava<OpenPage*>(page)->text;
    int count = FPDFText_CountChars(text);
    std::vector<jint> characters;
    for (int index = 0; index < count; index++) characters.push_back(codePoint(text, index));
    return toJava(env, characters);
}

extern "C" JNIEXPORT jfloatArray JNICALL PDFIUM_NATIVE(characterPlaces)(JNIEnv* env, jclass, jlong page) {
    FPDF_TEXTPAGE text = fromJava<OpenPage*>(page)->text;
    int count = FPDFText_CountChars(text);
    std::vector<jfloat> places;
    for (int index = 0; index < count; index++) {
        double x = 0;
        double y = 0;
        FS_RECTF box = {};
        FS_MATRIX matrix = {};
        FPDFText_GetCharOrigin(text, index, &x, &y);
        FPDFText_GetLooseCharBox(text, index, &box);
        FPDFText_GetMatrix(text, index, &matrix);
        // A file may set text in size 1 and leave the rest to the matrix.
        double size = FPDFText_GetFontSize(text, index) * std::hypot(matrix.c, matrix.d);
        places.insert(places.end(), {
            static_cast<jfloat>(x),
            static_cast<jfloat>(y),
            box.left,
            box.bottom,
            box.right,
            box.top,
            static_cast<jfloat>(size),
            matrix.a,
            matrix.b,
        });
    }
    return toJava(env, places);
}

extern "C" JNIEXPORT jlongArray JNICALL PDFIUM_NATIVE(characterFonts)(JNIEnv* env, jclass, jlong page) {
    FPDF_TEXTPAGE text = fromJava<OpenPage*>(page)->text;
    int count = FPDFText_CountChars(text);
    std::vector<jlong> fonts;
    for (int index = 0; index < count; index++) {
        FPDF_PAGEOBJECT object = FPDFText_GetTextObject(text, index);
        fonts.push_back(object == nullptr ? 0 : toJava(FPDFTextObj_GetFont(object)));
    }
    return toJava(env, fonts);
}

extern "C" JNIEXPORT jbyteArray JNICALL PDFIUM_NATIVE(fontName)(JNIEnv* env, jclass, jlong font) {
    return readBytes(env, [&](char* buffer, size_t bytes) {
        return FPDFFont_GetBaseFontName(fromJava<FPDF_FONT>(font), buffer, bytes);
    });
}

extern "C" JNIEXPORT jint JNICALL PDFIUM_NATIVE(fontWeight)(JNIEnv*, jclass, jlong font) {
    return FPDFFont_GetWeight(fromJava<FPDF_FONT>(font));
}

extern "C" JNIEXPORT jint JNICALL PDFIUM_NATIVE(fontFlags)(JNIEnv*, jclass, jlong font) {
    return FPDFFont_GetFlags(fromJava<FPDF_FONT>(font));
}

extern "C" JNIEXPORT jfloat JNICALL PDFIUM_NATIVE(fontAdvance)(JNIEnv*, jclass, jlong font, jint character) {
    float width = 0;
    FPDFFont_GetGlyphWidth(fromJava<FPDF_FONT>(font), static_cast<uint32_t>(character), 1000, &width);
    return width;
}
