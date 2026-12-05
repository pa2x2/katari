package app.katari.gradle.extensionabi

import japicmp.cmp.JApiCmpArchive
import japicmp.cmp.JarArchiveComparator
import japicmp.cmp.JarArchiveComparatorOptions
import japicmp.config.Options
import japicmp.model.AccessModifier
import japicmp.model.JApiClass
import japicmp.model.JApiCompatibility
import japicmp.model.JApiCompatibilityChangeType
import japicmp.model.JApiSemanticVersionLevel
import japicmp.output.OutputFilter
import japicmp.output.incompatible.IncompatibleErrorOutput
import japicmp.output.stdout.StdoutOutputGenerator
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.workers.WorkAction
import org.gradle.workers.WorkParameters
import java.util.Optional

/**
 * The japicmp command line's `-a protected --include-synthetic --only-incompatible --ignore-missing-classes
 * --error-on-binary-incompatibility` run, through its API because only the API can reclassify change types.
 */
abstract class ExtensionAbiComparison : WorkAction<ExtensionAbiComparison.Parameters> {

    interface Parameters : WorkParameters {
        val baselineName: Property<String>
        val baselineJar: RegularFileProperty
        val currentJars: ConfigurableFileCollection
        val includes: ListProperty<String>
        val excludes: ListProperty<String>
        val compatibleChangeTypes: SetProperty<String>
        val acceptedChanges: SetProperty<String>
        val report: RegularFileProperty
        val runtimeSurface: RegularFileProperty
    }

    override fun execute() {
        val options = Options.newDefault().apply {
            oldArchives = listOf(JApiCmpArchive(parameters.baselineJar.get().asFile, parameters.baselineName.get()))
            newArchives = parameters.currentJars.map { JApiCmpArchive(it, "current") }
            setAccessModifier(AccessModifier.PROTECTED)
            isIncludeSynthetic = true
            isOutputOnlyBinaryIncompatibleModifications = true
            isErrorOnBinaryIncompatibility = true
            setIgnoreMissingClasses(true)
            addIncludeFromArgument(Optional.of(parameters.includes.get().joinToString(";")), false)
            parameters.excludes.get().takeIf { it.isNotEmpty() }?.let { excludes ->
                addExcludeFromArgument(Optional.of(excludes.joinToString(";")), false)
            }
        }
        val comparatorOptions = JarArchiveComparatorOptions.of(options)
        parameters.compatibleChangeTypes.get().forEach { type ->
            comparatorOptions.addOverrideCompatibilityChange(
                JarArchiveComparatorOptions.OverrideCompatibilityChange(
                    JApiCompatibilityChangeType.valueOf(type),
                    true,
                    true,
                    JApiSemanticVersionLevel.PATCH,
                ),
            )
        }

        // japicmp looks up classes outside the compared jars through the context class loader: Gradle's loader for this
        // work item, which reads jars through the JVM-wide jar cache and closes what it read once its item ends, while
        // the checks running beside it still read the same jars ("Stream closed"). The platform loader reads only the
        // JDK, from the runtime image.
        val thread = Thread.currentThread()
        val workerClassLoader = thread.contextClassLoader
        thread.contextClassLoader = ClassLoader.getPlatformClassLoader()
        val comparator = try {
            JarArchiveComparator(comparatorOptions)
        } finally {
            thread.contextClassLoader = workerClassLoader
        }
        val classes = comparator.compare(options.oldArchives, options.newArchives)
        acceptUnlinkableChanges(classes)
        val surface = classes.flatMap(::runtimeSurfaceOf)
        check(surface.isNotEmpty()) { "No runtime ABI surface matches ${parameters.includes.get()}" }
        parameters.runtimeSurface.get().asFile.writeText(surface.sorted().joinToString("\n", postfix = "\n"))
        val unmatched = acceptChanges(classes, parameters.acceptedChanges.get())
        check(unmatched.isEmpty()) {
            "Accepted ABI changes no longer occur against ${parameters.baselineName.get()}: ${unmatched.joinToString()}"
        }
        OutputFilter(options).filter(classes)
        parameters.report.get().asFile.writeText(StdoutOutputGenerator(options, classes).generate())
        IncompatibleErrorOutput(options, classes, comparator).generate()
    }

    /**
     * Marks the changes in [accepted] binary compatible and returns the entries that matched nothing. An entry is
     * `element:CHANGE_TYPE`, the element named as japicmp's error output names it.
     */
    private fun acceptChanges(classes: List<JApiClass>, accepted: Set<String>): Set<String> {
        val matched = mutableSetOf<String>()
        fun JApiCompatibility.accept(element: String) {
            compatibilityChanges.forEach { change ->
                val entry = "$element:${change.type}"
                if (entry in accepted) {
                    change.setBinaryCompatible(true)
                    matched += entry
                }
            }
        }
        classes.forEach { jApiClass ->
            val className = jApiClass.fullyQualifiedName
            jApiClass.accept(className)
            (jApiClass.constructors + jApiClass.methods).forEach { behavior ->
                behavior.accept("$className.${behavior.name}(${behavior.parameters.joinToString(",") { it.type }})")
            }
        }
        return accepted - matched
    }
}
