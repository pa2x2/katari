// The UI kit's storybook: every component of presentation-core on its own, in its states, in any theme, window size,
// font size and direction.
// Run: ./gradlew :tools:ui-kit-gallery:run, which opens a list of the stories and a window that shows the picked one.
// Capture: ./gradlew :tools:ui-kit-gallery:capture, which draws every story without a display into build/captures;
// -Pstories=button,rows keeps to the stories whose id starts with one of these.
// Compare: captureBefore ahead of a change, compareCaptures after it. Both take -Pstories too.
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
    // The captures' clock
    implementation(libs.kotlinx.coroutines.test)
    // Dispatchers.Main is the AWT event thread.
    implementation(libs.kotlinx.coroutines.swing)
}

compose.desktop.application {
    mainClass = "app.katari.tools.uikitgallery.MainKt"
}

val stories = providers.gradleProperty("stories").orElse("")
val captures = layout.buildDirectory.dir("captures")
val earlierCaptures = layout.buildDirectory.dir("captures-before")

fun registerTool(name: String, summary: String, main: String, vararg folders: Provider<Directory>) =
    tasks.register<JavaExec>(name) {
        description = summary
        group = "verification"
        classpath = sourceSets.main.get().runtimeClasspath
        mainClass = "app.katari.tools.uikitgallery.$main"
        jvmArgs("-Djava.awt.headless=true", "--enable-native-access=ALL-UNNAMED")
        args(stories.get())
        args(folders.map { it.get().asFile.absolutePath })
    }

val capture = registerTool("capture", "Draws the UI kit's stories into build/captures.", "capture.CaptureKt", captures)

registerTool(
    "captureBefore",
    "Draws the UI kit's stories into build/captures-before, for compareCaptures to compare a change with.",
    "capture.CaptureKt",
    earlierCaptures,
)

registerTool(
    "compareCaptures",
    "Captures the UI kit's stories and puts what changed since captureBefore into build/captures-changed.",
    "compare.CompareKt",
    earlierCaptures,
    captures,
    layout.buildDirectory.dir("captures-changed"),
).configure { dependsOn(capture) }
