package app.katari.gradle.platformparity

/*
 * B5. A facility is what a new platform implements, and not every platform the app could run on is a JVM: a contract
 * that takes or returns a `java.io.File` can't be implemented on one that isn't. Every platform so far is a JVM, so
 * the compiler accepts such a contract in `commonMain` and only this rule keeps the JVM's types out of it. What runs
 * extensions written for Android can't do without them, and stays in modules not every platform compiles.
 */

internal fun portableFacilityFindings(codebase: PlatformCodebase): List<PlatformFinding> {
    return codebase.files.filter {
        it.platform == null && it.sourceSet.module.path in codebase.modules.onEveryPlatform
    }.flatMap { file ->
        file.types.flatMap { type ->
            val name = type.qualifiedName ?: return@flatMap emptyList()
            val facility = codebase.facilities.firstOrNull { name == it || name.startsWith("$it.") }
                ?: return@flatMap emptyList()
            (type.constructorTypes + type.superTypes + file.code.memberTypes(type.body))
                .mapNotNull { codebase.jvmType(file, it) }
                .distinct()
                .map { jvmType ->
                    PlatformFinding(
                        relativePath = file.relativePath,
                        lineNumber = file.lineNumberAt(type.offset),
                        reason = "the @PlatformFacility $facility names $jvmType, which only a JVM platform has; " +
                            "use a type of shared code or of a multiplatform library",
                        subject = "$facility names $jvmType",
                    )
                }
        }
    }.distinctBy { it.subject }
}

/** The JVM's own type that [name] stands for in [file], or null when it is any other. */
private fun PlatformCodebase.jvmType(file: PlatformFile, name: String): String? {
    val candidates = file.candidates(name)
    candidates.firstOrNull { candidate ->
        JVM_PACKAGES.any(candidate::startsWith) && (file.isImported(name) || isLibraryClass(candidate))
    }?.let { return it }
    val javaLang = "java.lang.$name"
    return javaLang.takeIf {
        isLibraryClass(it) && name !in KOTLIN_BUILT_INS && !isLibraryName("kotlin.$name") &&
            !file.isImported(name) && candidates.none(declarations::containsKey)
    }
}

private fun PlatformCodebase.isLibraryClass(qualifiedName: String): Boolean =
    apis.platforms.values.any { qualifiedName in it.classes }

private fun PlatformCodebase.isLibraryName(qualifiedName: String): Boolean =
    apis.platforms.values.any { qualifiedName in it.classes || qualifiedName in it.callables }

/** Packages no platform but a JVM has: the JDK, the Android API and the HTTP client that exists only there. */
private val JVM_PACKAGES = listOf("java.", "javax.", "android.", "okhttp3.")

/** Kotlin's own types that share their name with a `java.lang` class but that no name in the API index stands for. */
private val KOTLIN_BUILT_INS = setOf(
    "Annotation", "AutoCloseable", "Boolean", "Byte", "CharSequence", "Cloneable", "Comparable", "Double", "Enum",
    "Float", "Iterable", "Long", "Number", "Short", "String", "Throwable",
)
