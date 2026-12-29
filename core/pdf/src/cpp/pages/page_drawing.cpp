#include "pages/page_drawing.h"

bool drawPage(FPDF_DOCUMENT document, int index, int32_t* argb, int width, int height, bool annotations) {
    FPDF_PAGE page = FPDF_LoadPage(document, index);
    if (page == nullptr) return false;
    // The bytes of an ARGB int in memory are blue, green, red, alpha on every platform the app runs on.
    FPDF_BITMAP bitmap = FPDFBitmap_CreateEx(width, height, FPDFBitmap_BGRA, argb, width * 4);
    if (bitmap != nullptr) {
        FPDF_RenderPageBitmap(bitmap, page, 0, 0, width, height, 0, annotations ? FPDF_ANNOT : 0);
        FPDFBitmap_Destroy(bitmap);
    }
    FPDF_ClosePage(page);
    return bitmap != nullptr;
}
