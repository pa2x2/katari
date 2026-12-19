package app.katari.enhancement.api.preset

// The mpv add-on draws through OpenGL ES, and libplacebo's OpenGL backend runs compute shaders only on desktop OpenGL 4.3
// or later: a Pixel 6a's GLES 3.2 reports none
internal actual val playerRunsComputeShaders = false
