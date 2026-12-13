package app.katari.model.engine.ncnn

internal actual fun loadNcnnLibrary() {
    System.loadLibrary(NCNN_LIBRARY)
}
