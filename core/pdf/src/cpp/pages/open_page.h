#pragma once

#include <fpdf_text.h>
#include <fpdfview.h>
#include <vector>

/** An image and [toPage], which takes its unit square to the page, out of the form objects that hold it. */
struct PagePicture {
    FPDF_PAGEOBJECT object;
    FS_MATRIX toPage;
};

/** A loaded page with its text and pictures. */
class OpenPage {
public:
    /** Null when the page can't be read. */
    static OpenPage* open(FPDF_DOCUMENT document, int index);

    ~OpenPage();

    OpenPage(const OpenPage&) = delete;
    OpenPage& operator=(const OpenPage&) = delete;

    const FPDF_PAGE page;
    const FPDF_TEXTPAGE text;
    const std::vector<PagePicture> pictures;

private:
    OpenPage(FPDF_PAGE page, FPDF_TEXTPAGE text);
};
