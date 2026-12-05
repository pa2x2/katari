package app.katari.gradle.configurations

import app.katari.gradle.extensions.katari
import com.gradleup.tapmoc.configureJavaCompatibility
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.HasConfigurableKotlinCompilerOptions
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinCommonCompilerOptions

fun Project.configureKotlin() {
    configureJavaCompatibility(katari.versions.java.get().toInt())

    kotlin {
        compilerOptions {
            // Warnings are fixed at their cause; failing on them keeps new ones from accumulating unnoticed.
            allWarningsAsErrors.set(true)
            // A call whose result goes unused is reported, so a result dropped by mistake, such as a copy or a Boolean
            // that says whether something happened, doesn't go unnoticed. Two kinds of module report only calls to
            // other modules' functions and leave their own unmarked: a published SDK module, whose marks would reach
            // the extensions built against it, and a SQLDelight one, whose generated queries return the rows they
            // changed, which callers rightly drop.
            freeCompilerArgs.add(
                provider {
                    val checksOnly = listOf("maven-publish", "app.cash.sqldelight").any(pluginManager::hasPlugin)
                    "-Xreturn-value-checker=${if (checksOnly) "check" else "full"}"
                },
            )
        }
    }
}

private fun Project.kotlin(block: KotlinBaseExtension.() -> Unit) {
    extensions.configure(block)
}

private fun KotlinBaseExtension.compilerOptions(block: KotlinCommonCompilerOptions.() -> Unit) {
    if (this is HasConfigurableKotlinCompilerOptions<*>) compilerOptions(block)
}
