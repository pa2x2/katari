// What the root project's classloader holds of the build logic. That loader has the Android and Kotlin plugins too, and
// the build cache keys every task by the loader its type comes from, so an edit here makes every module compile again
// and every native library build again. Code goes here only when the root project uses it, or when its tasks are too slow
// to repeat for each edit of the other build logic; the rest belongs in the project above, which subprojects load
// beneath this one.
plugins {
    id(libs.plugins.kotlin.jvm.get().pluginId)
    id(libs.plugins.kotlin.samWithReceiver.get().pluginId)
    `java-gradle-plugin`
}

dependencies {
    compileOnly(gradleKotlinDsl())
    compileOnly(libs.android.gradle)
    compileOnly(libs.kotlin.gradle)
    compileOnly(libs.japicmp)
    implementation(libs.spotless.gradle)

    // These allow us to reference the dependency catalog inside our compiled plugins
    compileOnly(files(libs::class.java.superclass.protectionDomain.codeSource.location))
    compileOnly(files(katari::class.java.superclass.protectionDomain.codeSource.location))

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotest.assertions)
    testImplementation(libs.asm.asProvider())
    testImplementation(libs.japicmp)
    testRuntimeOnly(libs.junit.platform.launcher)
}

kotlin {
    compilerOptions {
        allWarningsAsErrors = true
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

samWithReceiver {
    annotation("org.gradle.api.HasImplicitReceiver")
}

gradlePlugin {
    plugins {
        register("spotless") {
            id = katari.plugins.spotless.get().pluginId
            implementationClass = "PluginSpotless"
        }
    }
}
