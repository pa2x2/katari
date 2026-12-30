#pragma once

#include <cstdint>
#include <fpdfview.h>

/**
 * Draws a whole page over the [width] by [height] pixels of [argb], which have no premultiplied alpha, stretching it to
 * fill them; false when it can't.
 */
bool drawPage(FPDF_DOCUMENT document, int index, int32_t* argb, int width, int height, bool annotations);
