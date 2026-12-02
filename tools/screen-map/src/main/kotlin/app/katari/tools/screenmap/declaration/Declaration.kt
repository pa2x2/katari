package app.katari.tools.screenmap.declaration

import app.katari.tools.screenmap.graph.GraphNode
import app.katari.tools.screenmap.source.SourceFile
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectDeclaration
import org.jetbrains.kotlin.psi.KtProperty

/** A function, property, class or object declared at the top level of a file or in a class, never a local one. */
internal sealed class Declaration(
    override val file: SourceFile,
    /** The class it is a member of, or null for a top-level one. */
    val owner: ClassDeclaration?,
) : GraphNode {
    abstract val element: KtNamedDeclaration

    val name: String get() = element.name.orEmpty()

    val packageName: String get() = file.kt.packageFqName.asString()

    val fqName: String get() = listOfNotNull(packageName.ifEmpty { null }, displayName).joinToString(".")

    /** Its name with the classes it is nested in, such as `SettingsScreen.Content`. */
    val displayName: String get() = listOfNotNull(owner?.displayName, name).joinToString(".")

    val isPrivate: Boolean
        get() = element.hasModifier(KtTokens.PRIVATE_KEYWORD) || element.hasModifier(KtTokens.INTERNAL_KEYWORD)

    val line: Int get() = file.lineOf(element)
}

internal class FunctionDeclaration(
    override val element: KtNamedFunction,
    file: SourceFile,
    owner: ClassDeclaration?,
) : Declaration(file, owner) {
    val isExtension: Boolean get() = element.receiverTypeReference != null

    val isComposable: Boolean get() = element.annotationEntries.any { it.shortName?.asString() == "Composable" }

    val hasBody: Boolean get() = element.hasBody()

    val isSuspend: Boolean get() = element.hasModifier(KtTokens.SUSPEND_KEYWORD)
}

internal class PropertyDeclaration(
    override val element: KtProperty,
    file: SourceFile,
    owner: ClassDeclaration?,
) : Declaration(file, owner)

internal class ClassDeclaration(
    override val element: KtClassOrObject,
    file: SourceFile,
    owner: ClassDeclaration?,
) : Declaration(file, owner) {
    val members = mutableListOf<Declaration>()

    /** The simple names its supertypes are written with, such as `Screen` for `: Screen()`. */
    val superTypeNames: List<String> = element.superTypeListEntries.mapNotNull { it.typeAsUserType?.referencedName }

    val isCompanion: Boolean get() = (element as? KtObjectDeclaration)?.isCompanion() == true

    /** Whether it is a `fun interface`, which a lambda converts to. */
    val isFunInterface: Boolean get() = element.hasModifier(KtTokens.FUN_KEYWORD)

    /** Whether instances of it exist: an object, or a class neither abstract, sealed, an interface nor expected. */
    val isConcrete: Boolean
        get() = when (val element = element) {
            is KtClass -> !element.isInterface() &&
                !element.isEnum() &&
                !element.isAnnotation() &&
                !element.hasModifier(KtTokens.ABSTRACT_KEYWORD) &&
                !element.hasModifier(KtTokens.SEALED_KEYWORD) &&
                !element.hasModifier(KtTokens.EXPECT_KEYWORD)
            else -> true
        }
}
