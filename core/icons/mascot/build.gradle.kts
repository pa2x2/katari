import app.katari.gradle.extensions.desktop
import app.katari.gradle.mascot.GeneratePonImageVectorsTask

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.compose)

    alias(katari.plugins.spotless)
}

// Pon's drawings live once, in assets/mascot, which the website reads as well
val generatePonImageVectors = tasks.register<GeneratePonImageVectorsTask>("generatePonImageVectors") {
    artDirectory.set(layout.settingsDirectory.dir("assets/mascot"))
    packageName.set("app.katari.icons.mascot")
    outputDirectory.set(layout.buildDirectory.dir("generated/ponImageVectors"))
}

kotlin {
    android {
        namespace = "app.katari.icons.mascot"
    }
    desktop()

    sourceSets {
        commonMain {
            kotlin.srcDir(generatePonImageVectors.flatMap { it.outputDirectory })
            dependencies {
                api(libs.compose.multiplatform.ui)
            }
        }
    }
}
