package app.katari.tools.screenmap.declaration

import app.katari.tools.screenmap.source.SourceFile
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtEnumEntry
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectDeclaration
import org.jetbrains.kotlin.psi.KtProperty

/**
 * Every declaration of the sources, found by the name code uses for it. Without type resolution a name is matched the
 * way Kotlin's scopes would find it (the enclosing classes and their supertypes, then the file's package and imports),
 * so a name may stand for several declarations, such as an `expect` and its `actual`s; callers keep all of them.
 */
internal class DeclarationIndex(files: List<SourceFile>) {
    val declarations: List<Declaration> = files.flatMap { file ->
        file.kt.declarations.mapNotNull { collect(it, file, null) }
    }
        .flatMap { it.withMembers() }

    val classes: List<ClassDeclaration> = declarations.filterIsInstance<ClassDeclaration>()

    private val topLevelByName = declarations.filter { it.owner == null }.groupBy { it.name }
    private val byFqName = declarations.groupBy { it.fqName }
    private val membersByName = declarations.filter { it.owner != null }.groupBy { it.name }
    private val superClassCache = mutableMapOf<ClassDeclaration, List<ClassDeclaration>>()

    /** What [name] stands for in code of [file] inside [enclosingClasses], innermost first. */
    fun resolve(name: String, file: SourceFile, enclosingClasses: List<ClassDeclaration>): List<Declaration> {
        for (enclosing in enclosingClasses) {
            membersNamed(enclosing, name).takeIf { it.isNotEmpty() }?.let { return it }
        }
        return visibleTopLevel(name, file)
    }

    /**
     * The top-level declarations named [name] that [file] sees, by Kotlin's order: an explicit import, then its own
     * package, then a star import. An import of a library's declaration finds none, as the sources don't declare it.
     */
    fun visibleTopLevel(name: String, file: SourceFile): List<Declaration> {
        val imports = file.kt.importDirectives
        val explicit = imports.filter {
            !it.isAllUnder &&
                (it.aliasName ?: it.importPath?.importedName?.asString()) == name
        }
        if (explicit.isNotEmpty()) return explicit.flatMap { byFqName[it.importPath?.fqName?.asString()].orEmpty() }
        val named = topLevelByName[name].orEmpty()
        val packageName = file.kt.packageFqName.asString()
        named.filter { it.packageName == packageName }.takeIf { it.isNotEmpty() }?.let { return it }
        val starPackages = imports.filter { it.isAllUnder }.mapNotNull { it.importPath?.fqName?.asString() }.toSet()
        return named.filter { it.packageName in starPackages }
    }

    /** The members named [name] of [owner], its supertypes declared in the sources and its companion object. */
    fun membersNamed(owner: ClassDeclaration, name: String): List<Declaration> {
        val scopes =
            listOf(owner) + superClasses(owner) +
                owner.members.filterIsInstance<ClassDeclaration>().filter { it.isCompanion }
        return scopes.flatMap { scope -> scope.members.filter { it.name == name } }.distinct()
    }

    /**
     * The members named [name] that code of [file] may call on a value whose type it can't tell: those of the classes
     * the file sees, or that override a member of a supertype it sees, such as a service it reads from a bound map.
     */
    fun membersSeenFrom(
        name: String,
        file: SourceFile,
    ): List<Declaration> = membersByName[name].orEmpty().filter { member ->
        val owner = member.owner ?: return@filter false
        val declaringTypes = listOf(owner) + superClasses(owner).filter { type -> type.members.any { it.name == name } }
        declaringTypes.any { isVisible(it, file) }
    }

    /** The members named [name] of the classes extending [type] in the sources, such as a bound interface's. */
    fun implementationsNamed(type: ClassDeclaration, name: String): List<Declaration> =
        subClasses[type].orEmpty().flatMap { subClass -> subClass.members.filter { it.name == name } }

    private val subClasses: Map<ClassDeclaration, List<ClassDeclaration>> by lazy {
        classes.flatMap { subClass ->
            superClasses(subClass).map { it to subClass }
        }.groupBy({ it.first }, { it.second })
    }

    /** The declarations of the fully qualified [fqName], such as one code names with its package. */
    fun declarationsNamed(fqName: String): List<Declaration> = byFqName[fqName].orEmpty()

    private val visibility = HashMap<Pair<ClassDeclaration, SourceFile>, Boolean>()

    private fun isVisible(type: ClassDeclaration, file: SourceFile): Boolean = visibility.getOrPut(type to file) {
        val outermost = generateSequence(type) { it.owner }.last()
        outermost.file === file || outermost in visibleTopLevel(outermost.name, file)
    }

    /** Its supertypes declared in the sources, transitively. */
    fun superClasses(declaration: ClassDeclaration): List<ClassDeclaration> = superClassCache.getOrPut(declaration) {
        // Guards against a cycle that names resolved without types may make, such as a class and an unrelated namesake
        superClassCache[declaration] = emptyList()
        directSuperClasses(declaration).flatMap { listOf(it) + superClasses(it) }.distinct()
    }

    /** The simple names of the library types it extends, directly or through its supertypes declared in the sources. */
    fun librarySuperTypeNames(declaration: ClassDeclaration): Set<String> = (
        listOf(declaration) +
            superClasses(declaration)
        )
        .flatMap { type -> type.superTypeNames.filter { superClassesNamed(type, it).isEmpty() } }
        .toSet()

    private fun directSuperClasses(declaration: ClassDeclaration): List<ClassDeclaration> =
        declaration.superTypeNames.flatMap { superClassesNamed(declaration, it) }

    private fun superClassesNamed(declaration: ClassDeclaration, superTypeName: String): List<ClassDeclaration> {
        val enclosing = generateSequence(declaration.owner) { it.owner }.toList()
        return enclosing.flatMap { scope -> scope.members.filter { it.name == superTypeName } }
            .ifEmpty { visibleTopLevel(superTypeName, declaration.file) }
            .filterIsInstance<ClassDeclaration>()
            .filter { it !== declaration }
    }
}

private fun collect(element: KtDeclaration, file: SourceFile, owner: ClassDeclaration?): Declaration? = when (element) {
    is KtNamedFunction -> FunctionDeclaration(element, file, owner)
    is KtProperty -> PropertyDeclaration(element, file, owner)
    is KtEnumEntry -> null
    is KtObjectDeclaration -> if (element.isObjectLiteral()) null else classWithMembers(element, file, owner)
    is KtClassOrObject -> classWithMembers(element, file, owner)
    else -> null
}?.takeIf { it.element.name != null }

private fun classWithMembers(element: KtClassOrObject, file: SourceFile, owner: ClassDeclaration?): ClassDeclaration {
    val declaration = ClassDeclaration(element, file, owner)
    declaration.members += element.declarations.mapNotNull { collect(it, file, declaration) }
    return declaration
}

private fun Declaration.withMembers(): List<Declaration> =
    listOf(this) + (this as? ClassDeclaration)?.members.orEmpty().flatMap { it.withMembers() }
