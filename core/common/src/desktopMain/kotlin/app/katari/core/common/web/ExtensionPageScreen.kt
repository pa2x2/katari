package app.katari.core.common.web

import java.nio.ByteBuffer

/** Where an [ExtensionPage] is [drawn][ExtensionPage.draw] for its extension to read, out of the user's sight. */
fun interface ExtensionPageScreen {
    /**
     * The page looks like [pixels] now, [width] by [height] of them in BGRA from its top left corner. They are only
     * there until this returns, and the page isn't painted meanwhile. Called on a thread of Chromium's.
     */
    fun onPainted(pixels: ByteBuffer, width: Int, height: Int)
}
