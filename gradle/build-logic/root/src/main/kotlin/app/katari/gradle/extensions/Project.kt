package app.katari.gradle.extensions

import org.gradle.accessors.dm.LibrariesForKatari
import org.gradle.accessors.dm.LibrariesForLibs
import org.gradle.api.Project
import org.gradle.api.plugins.PluginManager
import org.gradle.kotlin.dsl.the

val Project.libs get() = the<LibrariesForLibs>()
val Project.katari get() = the<LibrariesForKatari>()

fun Project.plugins(block: PluginManager.() -> Unit) {
    pluginManager.apply(block)
}
