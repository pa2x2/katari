// The UI kit's storybook: every component of presentation-core on its own, in its states, in any theme, window size,
// font size and direction.
// Run: ./gradlew :tools:ui-kit-gallery:run, which opens a list of the stories and a window that shows the picked one.
// Capture: ./gradlew :tools:ui-kit-gallery:capture, which draws every story without a display into build/captures;
// -Pstories=button,rows keeps to the stories whose id starts with one of these.
plugins {
    alias(katari.plugins.desktop.application)
    alias(katari.plugins.spotless)
}

dependencies {
    implementation(libs.compose.multiplatform.foundation)
    implementation(projects.core.presentationCore)
    implementation(projects.core.common)
    implementation(projects.core.domain)
    implementation(projects.core.i18n)
    implementation(projects.core.icons.materialSymbols)
    implementation(projects.core.icons.customMaterialSymbols)
    implementation(libs.reorderable)
    implementation(libs.composeRichEditor)
    implementation(libs.kotlinx.coroutines.core)
    // Dispatchers.Main is the AWT event thread.
    implementation(libs.kotlinx.coroutines.swing)
}

compose.desktop.application {
    mainClass = "app.katari.tools.uikitgallery.MainKt"
}

tasks.register<JavaExec>("capture") {
    description = "Draws the UI kit's stories into build/captures."
    group = "verification"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "app.katari.tools.uikitgallery.capture.CaptureKt"
    jvmArgs("-Djava.awt.headless=true", "--enable-native-access=ALL-UNNAMED")
    args(
        layout.buildDirectory.dir("captures").get().asFile.absolutePath,
        layout.settingsDirectory.file(".claude/skills/ui-kit/components.md").asFile.absolutePath,
        providers.gradleProperty("stories").getOrElse(""),
    )
}
