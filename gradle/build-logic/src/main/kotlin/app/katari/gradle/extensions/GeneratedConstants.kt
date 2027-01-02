package app.katari.gradle.extensions

import app.katari.gradle.tasks.GenerateKotlinConstantsTask
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/** Adds the object [objectName] with [constants], texts and booleans by their names, to this JVM module's sources. */
fun Project.generateConstants(objectName: String, packageName: String, constants: Map<String, Any>) {
    val generate = tasks.register<GenerateKotlinConstantsTask>("generate$objectName") {
        this.packageName.set(packageName)
        this.objectName.set(objectName)
        this.constants.set(constants)
        outputDir.set(layout.buildDirectory.dir("generated/constants/$objectName"))
    }
    extensions.getByType<KotlinJvmProjectExtension>().sourceSets.getByName("main").kotlin
        .srcDir(generate.flatMap { it.outputDir })
}
