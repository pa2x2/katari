#include "pages/open_page.h"

#include <fpdf_edit.h>

/** The matrix that applies [inner], then [outer]. */
static FS_MATRIX combine(const FS_MATRIX& inner, const FS_MATRIX& outer) {
    return {
        inner.a * outer.a + inner.b * outer.c,
        inner.a * outer.b + inner.b * outer.d,
        inner.c * outer.a + inner.d * outer.c,
        inner.c * outer.b + inner.d * outer.d,
        inner.e * outer.a + inner.f * outer.c + outer.e,
        inner.e * outer.b + inner.f * outer.d + outer.f,
    };
}

static void addPicture(FPDF_PAGEOBJECT object, const FS_MATRIX& outer, std::vector<PagePicture>& pictures) {
    int type = FPDFPageObj_GetType(object);
    FS_MATRIX matrix;
    if ((type != FPDF_PAGEOBJ_IMAGE && type != FPDF_PAGEOBJ_FORM) || !FPDFPageObj_GetMatrix(object, &matrix)) return;
    FS_MATRIX toPage = combine(matrix, outer);
    if (type == FPDF_PAGEOBJ_IMAGE) {
        pictures.push_back({object, toPage});
        return;
    }
    // PDFium reads forms within forms only to a fixed depth.
    int count = FPDFFormObj_CountObjects(object);
    for (int index = 0; index < count; index++) {
        addPicture(FPDFFormObj_GetObject(object, static_cast<unsigned long>(index)), toPage, pictures);
    }
}

static std::vector<PagePicture> picturesOf(FPDF_PAGE page) {
    std::vector<PagePicture> pictures;
    int count = FPDFPage_CountObjects(page);
    for (int index = 0; index < count; index++) {
        addPicture(FPDFPage_GetObject(page, index), {1, 0, 0, 1, 0, 0}, pictures);
    }
    return pictures;
}

OpenPage::OpenPage(FPDF_PAGE page, FPDF_TEXTPAGE text) : page(page), text(text), pictures(picturesOf(page)) {}

OpenPage::~OpenPage() {
    FPDFText_ClosePage(text);
    FPDF_ClosePage(page);
}

OpenPage* OpenPage::open(FPDF_DOCUMENT document, int index) {
    FPDF_PAGE page = FPDF_LoadPage(document, index);
    if (page == nullptr) return nullptr;
    FPDF_TEXTPAGE text = FPDFText_LoadPage(page);
    if (text == nullptr) {
        FPDF_ClosePage(page);
        return nullptr;
    }
    return new OpenPage(page, text);
}
