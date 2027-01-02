package app.katari.gradle.platformparity

import app.katari.gradle.kotlinsource.KotlinSourceFile
import app.katari.gradle.tasks.withoutComments
import app.katari.gradle.tasks.withoutCommentsAndStrings

internal data class PlatformSource(val relativePath: String, val content: String)

/** One production Kotlin file, with the declarations the platform checks read. */
internal class PlatformFile(val relativePath: String, val sourceSet: PlatformSourceSet, content: String) {
    val code: String = content.withoutCommentsAndStrings()

    /** [code] with its strings, at the same offsets. */
    val codeWithStrings: String by lazy { content.withoutComments() }

    /** What the compiler reads of the file: its words, with neither comments nor layout. */
    val compiledText: String by lazy { codeWithStrings.split(WHITESPACE).joinToString(" ").trim() }
    private val source = KotlinSourceFile.from(relativePath, content)
    val packageName: String = source.packageName
    val imports = source.imports.filter { it.importedFqName != null }
    val types: List<TypeDeclaration> = code.typeDeclarations(packageName)
    val bindings: List<BindingDeclaration> by lazy { code.bindingDeclarations() }
    val topLevelDeclarations: List<TopLevelDeclaration> = code.topLevelDeclarations(packageName)

    /** The qualified names of what this file declares at its top level, and of the classes nested in its classes. */
    val declaredNames: Set<String> = buildSet {
        topLevelDeclarations.mapTo(this) { it.qualifiedName }
        types.mapNotNullTo(this) { it.qualifiedName }
    }

    val identifiers: Set<String> = source.references.mapTo(mutableSetOf()) { it.name }

    val platform: Platform? get() = sourceSet.platform

    fun lineNumberAt(offset: Int): Int = 1 + (0 until offset).count { code[it] == '\n' }

    /**
     * The qualified names [name] (simple, or qualified as written) can stand for here: what an import names, else the
     * same package's or a star-imported package's. Kotlin's and Java's default imports are left out; no repository or
     * platform rule concerns them.
     */
    fun candidates(name: String): List<String> {
        val first = name.substringBefore('.')
        importOf(first)?.let { return listOf(it.importedFqName + name.removePrefix(first)) }
        if (first.first().isLowerCase() && '.' in name) return listOf(name)
        return listOf(qualify(name)) + imports.filter { it.isStar }.map { "${it.importedFqName}.$name" }
    }

    /** Whether [name]'s first segment is a name this file imports by itself, rather than through a star import. */
    fun isImported(name: String): Boolean = importOf(name.substringBefore('.')) != null

    private fun importOf(simpleName: String) =
        imports.firstOrNull { !it.isStar && (it.alias ?: it.importedFqName!!.substringAfterLast('.')) == simpleName }

    private fun qualify(name: String) = if (packageName.isEmpty()) name else "$packageName.$name"
}

/**
 * The repository's production code across its modules, and what each platform can see of it. A name is visible on a
 * platform when that platform's compilations can see it: a declaration of `commonMain` or of that platform's source
 * sets, a name of that platform's libraries (and outside Android, for modules whose shared code compiles against the
 * Android API, the Android API's stand-ins), or generated shared code: a name nothing here declares in a package that
 * shared sources declare, such as resource accessors and database queries. Android's generated `R` and `BuildConfig`
 * are never shared.
 */
internal class PlatformCodebase(
    sources: List<PlatformSource>,
    buildFiles: List<PlatformBuildFile>,
    val apis: PlatformApis,
) {

    val platforms: Set<Platform> = apis.platforms.keys

    val modules = PlatformModules(buildFiles, platforms)

    private val placements: List<Pair<PlatformSource, SourcePlacement>> =
        sources.filter { it.relativePath.endsWith(".kt") }.map { it to modules.placementOf(it.relativePath) }

    val files: List<PlatformFile> = placements.mapNotNull { (source, placement) ->
        if (placement !is SourcePlacement.Production) return@mapNotNull null
        PlatformFile(source.relativePath, placement.sourceSet, source.content)
    }

    /** The source files no platform rule reads because the checks can't tell what compiles them. */
    val unknownPlacements: List<Pair<PlatformSource, SourcePlacement.Unknown>> =
        placements.mapNotNull { (source, placement) -> (placement as? SourcePlacement.Unknown)?.let { source to it } }

    /** The files that declare each qualified name. */
    val declarations: Map<String, List<PlatformFile>> = buildMap<String, MutableList<PlatformFile>> {
        files.forEach { file -> file.declaredNames.forEach { getOrPut(it, ::mutableListOf) += file } }
    }

    /** Every type declaration, by its qualified name, with the file declaring it. */
    val types: Map<String, List<Pair<PlatformFile, TypeDeclaration>>> = files
        .flatMap { file -> file.types.mapNotNull { type -> type.qualifiedName?.let { it to (file to type) } } }
        .groupBy({ it.first }, { it.second })

    private val sharedPackages: Set<String> = files.filter {
        it.platform == null
    }.mapTo(mutableSetOf()) { it.packageName }

    private val packageRoots: Set<String> =
        (apis.platforms.values.flatMap { it.packages } + files.map { it.packageName })
            .mapTo(mutableSetOf()) { it.substringBefore('.') }

    /** The modules that answer for an operating system, which the app finds on its class path as it starts. */
    val operatingSystemRoots: Set<String> = files
        .filter { file -> file.types.any { type -> type.superTypes.any { it.substringAfterLast('.') == SYSTEM } } }
        .mapTo(mutableSetOf()) { it.sourceSet.module.path }

    private val hostModules: Set<String> = hostModules(sources).flatMapTo(mutableSetOf()) {
        modules.closure(it, without = operatingSystemRoots)
    }

    /** [operatingSystemRoots] and the modules the app has only through them. */
    val operatingSystemModules: Set<String> =
        operatingSystemRoots + (operatingSystemRoots.flatMapTo(mutableSetOf()) { modules.closure(it) } - hostModules)

    /** The modules the apps ship: each host's, with what it depends on, and those of the systems it runs on. */
    val appModules: Set<String> = hostModules + operatingSystemModules

    /** The shared types marked `@OptionalPlatformFacility`: what only some platforms have to answer with. */
    val optionalFacilities: Set<String> = sharedTypesMarked("OptionalPlatformFacility")

    /** The contracts each platform answers on its own: those it has to, and the [optionalFacilities]. */
    val facilities: Set<String> = sharedTypesMarked("PlatformFacility") + optionalFacilities

    private fun sharedTypesMarked(annotation: String): Set<String> = types.filterValues { declarations ->
        declarations.any { (file, type) -> file.platform == null && annotation in type.annotations }
    }.keys

    /** Resolves [name] as [file] writes it to the repository types it can stand for. */
    fun resolveTypes(file: PlatformFile, name: String): List<Pair<PlatformFile, TypeDeclaration>> =
        file.candidates(name).flatMap { types[it].orEmpty() }

    /**
     * The shared types [type] extends or implements, directly, through types of platform-only source sets, which is how
     * a platform class reaches a shared contract through a platform interface of its own, or through a shared abstract
     * class, whose contracts are for the class extending it to answer.
     */
    fun sharedSupertypes(file: PlatformFile, type: TypeDeclaration): List<Pair<PlatformFile, TypeDeclaration>> {
        val found = mutableListOf<Pair<PlatformFile, TypeDeclaration>>()
        val seen = mutableSetOf<String>()
        fun visit(declaringFile: PlatformFile, declaration: TypeDeclaration) {
            declaration.superTypes.flatMap { resolveTypes(declaringFile, it) }.forEach { resolved ->
                val (resolvedFile, resolvedType) = resolved
                if (!seen.add(resolvedType.qualifiedName ?: return@forEach)) return@forEach
                val isShared = resolvedFile.platform == null
                if (isShared) found += resolved
                if (!isShared || "abstract" in resolvedType.modifiers) visit(resolvedFile, resolvedType)
            }
        }
        visit(file, type)
        return found
    }

    fun otherPlatforms(platform: Platform): Set<Platform> = platforms - platform

    /** The Android API's stand-ins, where code of [viewer] compiled for [platform] sees them. */
    private fun standIns(platform: Platform, viewer: PlatformModule): PlatformApiNames? =
        apis.androidStandIns.takeIf { platform != Platform.ANDROID && viewer.sharedCodeSeesAndroidApi }

    /** Whether [platform]'s compilations can see [qualifiedName], from code in [viewer]. */
    fun isVisible(qualifiedName: String, platform: Platform, viewer: PlatformModule): Boolean {
        val libraries = apis.platforms.getValue(platform)
        val standIns = standIns(platform, viewer)
        declarations[qualifiedName]?.let { files ->
            return files.any { it.platform == null || it.platform == platform }
        }
        if (qualifiedName in libraries.classes || qualifiedName in libraries.callables) return true
        if (standIns != null && (qualifiedName in standIns.classes || qualifiedName in standIns.callables)) return true
        // A member of a class: `Foo.Companion.bar`, an enum entry, a nested class the libraries don't list. Only a
        // class says it has the member; a type alias of the same name, as Coil's `PlatformContext` is on Android,
        // may stand for a class without it.
        var owner = qualifiedName.substringBeforeLast('.', missingDelimiterValue = "")
        while ('.' in owner) {
            types[owner]?.let { owners ->
                return owners.any { (file, _) ->
                    file.platform == null ||
                        file.platform == platform
                }
            }
            if (owner in libraries.classes || (standIns != null && owner in standIns.classes)) return true
            owner = owner.substringBeforeLast('.')
        }
        return isGeneratedSharedCode(qualifiedName)
    }

    /**
     * Whether each platform supplies [qualifiedName] itself whatever the code inside needs: a facility, a type that
     * implements one, or an `expect` declaration.
     */
    fun isPlatformSupplied(qualifiedName: String): Boolean {
        if (qualifiedName in facilities) return true
        if (qualifiedName in expectedNames) return true
        return types[qualifiedName].orEmpty().any { (file, type) ->
            sharedSupertypes(file, type).any { (_, superType) -> superType.qualifiedName in facilities }
        }
    }

    private val expectedNames: Set<String> = files.filter { it.platform == null }.flatMap { file ->
        file.topLevelDeclarations.filter { "expect" in it.modifiers }.map { it.qualifiedName } +
            file.types.filter { "expect" in it.modifiers }.mapNotNull { it.qualifiedName }
    }.toSet()

    /** Whether [platform]'s compilations can see the package [packageName], from code in [viewer]. */
    fun isVisiblePackage(packageName: String, platform: Platform, viewer: PlatformModule): Boolean {
        if (files.any { it.packageName == packageName && (it.platform == null || it.platform == platform) }) return true
        return packageName in apis.platforms.getValue(platform).packages ||
            packageName in standIns(platform, viewer)?.packages.orEmpty()
    }

    /** Whether [file] uses `R` or `BuildConfig`, the classes Android generates for its modules. */
    fun usesAndroidGeneratedClasses(file: PlatformFile): Boolean =
        ANDROID_GENERATED_USE.containsMatchIn(file.code) ||
            file.imports.any { it.importedFqName!!.substringAfterLast('.') in ANDROID_GENERATED_CLASSES }

    /** The qualified class names [file]'s code writes out in full, such as `android.os.Build.VERSION`. */
    fun qualifiedUses(file: PlatformFile): List<String> = file.code.lineSequence()
        .filterNot { it.startsWith("import ") || it.startsWith("package ") }
        .flatMap { line -> QUALIFIED_NAME.findAll(line).map { it.value } }
        .filter { it.substringBefore('.') in packageRoots }
        .toList()

    private fun isGeneratedSharedCode(qualifiedName: String): Boolean {
        val segments = qualifiedName.split('.')
        val classIndex = segments.indexOfFirst { it.firstOrNull()?.isUpperCase() == true }
        if (classIndex <= 0) return false
        if (segments[classIndex] in ANDROID_GENERATED_CLASSES) return false
        val packageName = segments.take(classIndex).joinToString(".")
        val className = segments.take(classIndex + 1).joinToString(".")
        return packageName in sharedPackages && className !in declarations
    }
}

/** The interface an operating system's module implements. */
private const val SYSTEM = "DesktopSystem"

private val ANDROID_GENERATED_CLASSES = setOf("R", "BuildConfig")

private val ANDROID_GENERATED_USE = Regex("""(?<![\w.])(?:R\.[a-z]|BuildConfig\.)""")

private val QUALIFIED_NAME = Regex("""(?<![\w.])(?:[a-z_]\w*\.)+[A-Z]\w*""")

private val WHITESPACE = Regex("""\s+""")
