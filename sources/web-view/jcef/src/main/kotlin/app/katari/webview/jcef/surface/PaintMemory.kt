package app.katari.webview.jcef.surface

import com.jetbrains.cef.SharedMemoryCache
import java.awt.Rectangle
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The memory Chromium's server paints a browser into and shares with the app, under a lock the app takes too. Each paint
 * names the memory it is in, which JCEF opens once and closes when it is out of use.
 */
internal class PaintMemory {
    private val cache = SharedMemoryCache()

    /** Has [block] read a paint, its pixels in BGRA and the parts of them that changed, before the next one. */
    fun read(
        name: String,
        handle: Long,
        width: Int,
        height: Int,
        dirtyRectsCount: Int,
        block: (pixels: ByteBuffer, dirty: Array<Rectangle>) -> Unit,
    ) {
        val memory = cache.get(name, handle).apply {
            setWidth(width)
            setHeight(height)
            setDirtyRectsCount(dirtyRectsCount)
        }
        memory.lock()
        try {
            val dirty = memory.wrapRects().order(ByteOrder.nativeOrder()).asIntBuffer()
            block(
                memory.wrapRaster(),
                Array(dirtyRectsCount) { Rectangle(dirty.get(), dirty.get(), dirty.get(), dirty.get()) },
            )
        } finally {
            memory.unlock()
        }
    }
}
