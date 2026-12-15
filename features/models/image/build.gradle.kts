import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.spotless)
}

kotlin {
    android {
        namespace = "app.katari.model.image"
    }
    desktop()

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
}
