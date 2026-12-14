package app.katari.gradle

/** ABIs of the published APKs; the in-app updater keeps its own copy in ReleaseApkSelection. */
val releasedAbis = listOf("armeabi-v7a", "arm64-v8a")

/** Development builds also include x86_64 so they run natively on emulators. */
val emulatorAbis = listOf("x86_64")
