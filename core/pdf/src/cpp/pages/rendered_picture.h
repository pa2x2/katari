#pragma once

#include <cstdint>
#include <fpdfview.h>

#include "pages/open_page.h"

/** The pixels of a picture, turned the way the page shows it, or of a whole page. */
class RenderedPicture {
public:
    /** Draws [picture] in its own resolution, or smaller to keep its sides within [maxSide]; null when it can't. */
    static RenderedPicture* render(FPDF_DOCUMENT document, FPDF_PAGE page, const PagePicture& picture, int maxSide);

    /** Draws the whole [page] as large as fits within [maxSide]; null when it can't. */
    static RenderedPicture* renderPage(FPDF_PAGE page, int maxSide);

    ~RenderedPicture();

    RenderedPicture(const RenderedPicture&) = delete;
    RenderedPicture& operator=(const RenderedPicture&) = delete;

    int width() const;
    int height() const;

    /** Writes the [width] pixels of the row [y] as ARGB without premultiplied alpha. */
    void readRow(int y, int32_t* row) const;

private:
    /** Where the page takes the image's right and up: [onSide] when its right points up or down the page. */
    struct Turn {
        bool onSide;
        bool rightReversed;
        bool upReversed;
    };

    RenderedPicture(FPDF_BITMAP bitmap, Turn turn);

    const FPDF_BITMAP bitmap;
    const Turn turn;
};
