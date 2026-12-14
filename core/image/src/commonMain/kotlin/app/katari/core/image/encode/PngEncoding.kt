package app.katari.core.image.encode

import java.io.OutputStream

/** Writes [width]×[height] [argb] pixels, without premultiplied alpha and row by row, to [output] as a PNG. */
expect fun writePng(width: Int, height: Int, argb: IntArray, output: OutputStream)
