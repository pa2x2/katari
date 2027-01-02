package app.katari.gradle.platformparity

import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.attributes.Attribute
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register

/** Marks the consumable configuration through which an app hands `indexPlatformApis` its platform's libraries. */
val PLATFORM_API_LIBRARIES_ATTRIBUTE: Attribute<Boolean> = Attribute.of(
    "app.katari.platformApiLibraries",
    Boolean::class.javaObjectType,
)

/**
 * Hands `indexPlatformApis` the names of `android.jar` and of [variantName]'s external libraries, read here because
 * only this project's Android plugin turns its AARs into class jars.
 */
fun Project.exposeAndroidPlatformApiLibraries(variantName: String) {
    val androidComponents = extensions.getByType<ApplicationAndroidComponentsExtension>()
    val index = exposePlatformApiLibraries(Platform.ANDROID) {
        classpath.from(androidComponents.sdkComponents.bootClasspath)
    }
    androidComponents.onVariants(androidComponents.selector().withName(variantName)) { variant ->
        index.configure {
            classpath.from(
                variant.runtimeConfiguration.incoming.artifactView {
                    attributes.attribute(ARTIFACT_TYPE, CLASSES_JAR)
                    componentFilter { it is ModuleComponentIdentifier }
                }.files,
            )
        }
    }
}

/**
 * Hands `indexPlatformApis` the names of the JDK, of the desktop app's external libraries and of [runtimeLibraries],
 * which desktop code compiles against and the packaged runtime carries, so the app depends on none of them.
 */
fun Project.exposeDesktopPlatformApiLibraries(vararg runtimeLibraries: Provider<MinimalExternalModuleDependency>) {
    val carried = configurations.detachedConfiguration(
        *runtimeLibraries.map { dependencies.create(it.get()) }.toTypedArray(),
    )
    exposePlatformApiLibraries(Platform.DESKTOP) {
        classpath.from(
            configurations.named("runtimeClasspath").map { runtime ->
                runtime.incoming.artifactView { componentFilter { it is ModuleComponentIdentifier } }.files
            },
            carried,
        )
        jdkVersion.set(providers.systemProperty("java.version"))
    }
}

/**
 * Hands `indexPlatformApis` the names [platform]'s code can use from outside the repository. The repository's own
 * modules are left out: the checks read their declarations from the sources, so the index never waits for them to
 * compile.
 */
private fun Project.exposePlatformApiLibraries(
    platform: Platform,
    libraries: PlatformApiLibraryIndexTask.() -> Unit,
): TaskProvider<PlatformApiLibraryIndexTask> {
    val index = tasks.register<PlatformApiLibraryIndexTask>("indexPlatformApiLibraries") {
        description = "Indexes the names the libraries of the ${platform.name} app declare."
        names.set(layout.buildDirectory.file("platform-apis/${platform.name}.txt"))
        libraries()
    }
    configurations.consumable("platformApiLibraries") {
        attributes.attribute(PLATFORM_API_LIBRARIES_ATTRIBUTE, true)
        outgoing.artifact(index.flatMap { it.names })
    }
    return index
}

/** Writes the names [classpath] declares to a file called after the platform they are of. */
@CacheableTask
abstract class PlatformApiLibraryIndexTask : DefaultTask() {

    @get:Classpath
    abstract val classpath: ConfigurableFileCollection

    /** The JDK running the build, whose classes are read too; unset for a platform whose code doesn't see them. */
    @get:Input
    @get:Optional
    abstract val jdkVersion: Property<String>

    @get:OutputFile
    abstract val names: RegularFileProperty

    @TaskAction
    fun action() {
        val libraries = indexClasspath(classpath)
        val all = if (jdkVersion.isPresent) libraries + indexRunningJdk() else libraries
        names.get().asFile.bufferedWriter().use(all::write)
    }
}

private val ARTIFACT_TYPE: Attribute<String> = Attribute.of("artifactType", String::class.java)

private const val CLASSES_JAR = "android-classes-jar"
