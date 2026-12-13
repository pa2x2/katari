package app.katari.model.engine.ncnn

import com.sun.jna.Native

internal actual fun loadNcnnLibrary() {
    System.load(Native.extractFromResourcePath(NCNN_LIBRARY, NcnnNative::class.java.classLoader).absolutePath)
}
