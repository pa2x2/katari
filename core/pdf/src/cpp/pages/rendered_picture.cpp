#include "pages/rendered_picture.h"

#include <algorithm>
#include <cmath>
#include <fpdf_edit.h>

RenderedPicture::RenderedPicture(FPDF_BITMAP bitmap, Turn turn) : bitmap(bitmap), turn(turn) {}

RenderedPicture::~RenderedPicture() {
    FPDFBitmap_Destroy(bitmap);
}

RenderedPicture* RenderedPicture::render(FPDF_DOCUMENT document, FPDF_PAGE page, const PagePicture& picture,
                                         int maxSide) {
    unsigned int pixelWidth = 0;
    unsigned int pixelHeight = 0;
    if (!FPDFImageObj_GetImagePixelSize(picture.object, &pixelWidth, &pixelHeight)) return nullptr;
    FS_MATRIX matrix = picture.toPage;
    double shownWidth = std::hypot(matrix.a, matrix.b);
    double shownHeight = std::hypot(matrix.c, matrix.d);
    if (pixelWidth == 0 || pixelHeight == 0 || !(shownWidth > 0) || !(shownHeight > 0)) return nullptr;
    double scale = std::min(
        std::max(pixelWidth / shownWidth, pixelHeight / shownHeight),
        maxSide / std::max(shownWidth, shownHeight)
    );
    // PDFium draws an image the size of its matrix and only upright, so it gets one that is, and readRow turns it.
    double width = std::max(1.0, std::round(shownWidth * scale));
    double height = std::max(1.0, std::round(shownHeight * scale));
    if (!FPDFImageObj_SetMatrix(picture.object, width, 0, 0, height, 0, 0)) return nullptr;
    FPDF_BITMAP bitmap = FPDFImageObj_GetRenderedBitmap(document, page, picture.object);
    if (bitmap == nullptr) return nullptr;
    if (FPDFBitmap_GetFormat(bitmap) != FPDFBitmap_BGRA) {
        FPDFBitmap_Destroy(bitmap);
        return nullptr;
    }
    for (int turns = FPDFPage_GetRotation(page); turns > 0; turns--) {
        matrix = {matrix.b, -matrix.a, matrix.d, -matrix.c, 0, 0};
    }
    bool onSide = std::abs(matrix.b) > std::abs(matrix.a);
    Turn turn = {onSide, (onSide ? matrix.b : matrix.a) < 0, (onSide ? matrix.c : matrix.d) < 0};
    return new RenderedPicture(bitmap, turn);
}

RenderedPicture* RenderedPicture::renderPage(FPDF_PAGE page, int maxSide) {
    double pageWidth = FPDF_GetPageWidthF(page);
    double pageHeight = FPDF_GetPageHeightF(page);
    if (!(pageWidth > 0) || !(pageHeight > 0)) return nullptr;
    double scale = maxSide / std::max(pageWidth, pageHeight);
    int width = static_cast<int>(std::max(1.0, std::round(pageWidth * scale)));
    int height = static_cast<int>(std::max(1.0, std::round(pageHeight * scale)));
    FPDF_BITMAP bitmap = FPDFBitmap_Create(width, height, /* alpha */ 1);
    if (bitmap == nullptr) return nullptr;
    FPDFBitmap_FillRect(bitmap, 0, 0, width, height, 0xFFFFFFFF);
    FPDF_RenderPageBitmap(bitmap, page, 0, 0, width, height, 0, FPDF_ANNOT);
    return new RenderedPicture(bitmap, {});
}

int RenderedPicture::width() const {
    return turn.onSide ? FPDFBitmap_GetHeight(bitmap) : FPDFBitmap_GetWidth(bitmap);
}

int RenderedPicture::height() const {
    return turn.onSide ? FPDFBitmap_GetWidth(bitmap) : FPDFBitmap_GetHeight(bitmap);
}

void RenderedPicture::readRow(int y, int32_t* row) const {
    auto pixels = static_cast<const uint8_t*>(FPDFBitmap_GetBuffer(bitmap));
    int stride = FPDFBitmap_GetStride(bitmap);
    int rowWidth = width();
    for (int x = 0; x < rowWidth; x++) {
        int column;
        int line;
        if (turn.onSide) {
            column = turn.rightReversed ? y : height() - 1 - y;
            line = turn.upReversed ? x : rowWidth - 1 - x;
        } else {
            column = turn.rightReversed ? rowWidth - 1 - x : x;
            line = turn.upReversed ? height() - 1 - y : y;
        }
        const uint8_t* pixel = pixels + static_cast<ptrdiff_t>(line) * stride + static_cast<ptrdiff_t>(column) * 4;
        row[x] = static_cast<int32_t>(static_cast<uint32_t>(pixel[3]) << 24 | static_cast<uint32_t>(pixel[2]) << 16 |
                                      static_cast<uint32_t>(pixel[1]) << 8 | static_cast<uint32_t>(pixel[0]));
    }
}
