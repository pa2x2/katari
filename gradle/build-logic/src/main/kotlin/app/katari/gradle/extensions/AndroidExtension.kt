package app.katari.gradle.extensions

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

internal fun Project.android(block: CommonExtension.() -> Unit) {
    extensions.configure(block)
}
