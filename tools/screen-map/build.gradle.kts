// Writes a map of the apps' screens, tabs, activities, dialogs, sheets and menus, with what opens each and the way to
// it from where each app starts, worked out from the sources. Agents read it to find every screen a change reaches.
// Run: ./gradlew :tools:screen-map:run, which writes tools/screen-map/build/screen-map.md
plugins {
    alias(katari.plugins.kotlin.jvm)
    alias(katari.plugins.spotless)
    application
}

application {
    mainClass = "app.katari.tools.screenmap.MainKt"
    // The compiler's parser runs only without a display
    applicationDefaultJvmArgs = listOf("-Djava.awt.headless=true")
}

tasks.named<JavaExec>("run") {
    args(
        isolated.rootProject.projectDirectory.asFile.absolutePath,
        layout.buildDirectory.file("screen-map.md").get().asFile.absolutePath,
    )
}

// It runs from the build only and is never packaged, so the application plugin's archives aren't made
tasks.distZip { enabled = false }
tasks.distTar { enabled = false }

dependencies {
    implementation(libs.kotlin.compiler.embeddable)
}
