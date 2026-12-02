package app.katari.tools.screenmap.graph

import app.katari.tools.screenmap.declaration.ClassDeclaration
import app.katari.tools.screenmap.declaration.Declaration
import app.katari.tools.screenmap.declaration.DeclarationIndex
import app.katari.tools.screenmap.declaration.FunctionDeclaration
import app.katari.tools.screenmap.declaration.PropertyDeclaration
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtCallableDeclaration
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtFunction
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNullableType
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtThisExpression
import org.jetbrains.kotlin.psi.KtTypeParameterListOwner
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.KtUserType

/** Where code is written: the declaration it belongs to and the classes around it, innermost first. */
internal class CodeScope(val declaration: Declaration, val enclosingClasses: List<ClassDeclaration>) {
    companion object {
        fun of(declaration: Declaration) = CodeScope(
            declaration,
            generateSequence(declaration as? ClassDeclaration ?: declaration.owner) { it.owner }.toList(),
        )
    }
}

/**
 * The declarations names in code stand for, without type resolution. A value's type comes from what declares it, where
 * that is written: a local's or parameter's type, a property's or function's declared type, an initializer, or the
 * class a constructor call makes; a call on it reaches that type's members and their overrides. Where nothing says, a
 * call on a value may reach the members of any class the file sees, or of any implementation of a supertype it sees,
 * such as a service read from a bound map. Members of a class [reachedByReference], such as a screen's, are never
 * reached this way.
 */
internal class NameResolver(
    private val index: DeclarationIndex,
    private val reachedByReference: (ClassDeclaration) -> Boolean,
) {
    fun resolve(name: String, scope: CodeScope): List<Declaration> =
        index.resolve(name, scope.declaration.file, scope.enclosingClasses)

    /** The classes and objects [name] stands for in code of [scope]. */
    fun classesNamed(name: String, scope: CodeScope): List<ClassDeclaration> =
        resolve(name, scope).filterIsInstance<ClassDeclaration>()

    /** What a call or callable reference of [name] on [receiver], or on nothing, may run or make. */
    fun callTargets(name: String, receiver: KtExpression?, scope: CodeScope): List<Declaration> =
        if (receiver == null) resolve(name, scope) else memberTargets(name, receiver, scope)

    /** What `receiver.name` may stand for, called or read. */
    fun memberTargets(name: String, receiver: KtExpression, scope: CodeScope): List<Declaration> =
        memberTargets(name, receiver, scope, emptySet())

    private fun memberTargets(
        name: String,
        receiver: KtExpression,
        scope: CodeScope,
        visiting: Set<PsiElement>,
    ): List<Declaration> {
        val classes = receiverClasses(receiver, scope)
        if (classes.isNotEmpty()) return classes.flatMap { index.membersNamed(it, name) }
        val qualified = qualifiedName(receiver)?.let { index.declarationsNamed("$it.$name") }.orEmpty()
        if (qualified.isNotEmpty()) return qualified
        val extensions = index.visibleTopLevel(name, scope.declaration.file)
            .filter { it is FunctionDeclaration && it.isExtension }
        val members = valueTypes(receiver, scope, visiting)
            ?.flatMap { type -> index.membersNamed(type, name) + index.implementationsNamed(type, name) }
            ?: index.membersSeenFrom(name, scope.declaration.file)
        val reachable = members.filter { member -> member.owner?.let(reachedByReference) != true }
        return (extensions + reachable).distinct()
    }

    /** The dotted name a receiver is written as, which names a package in a call such as `app.katari.ui.Foo()`. */
    private fun qualifiedName(receiver: KtExpression): String? = when (receiver) {
        is KtNameReferenceExpression -> receiver.getReferencedName()
        is KtDotQualifiedExpression -> {
            val selector = receiver.selectorExpression as? KtNameReferenceExpression
            selector?.let { qualifiedName(receiver.receiverExpression)?.plus(".${it.getReferencedName()}") }
        }
        else -> null
    }

    /** The classes a receiver names, such as `Screen` in `Screen.Companion` or `this`; none for a value. */
    private fun receiverClasses(receiver: KtExpression, scope: CodeScope): List<ClassDeclaration> = when (receiver) {
        is KtThisExpression -> scope.enclosingClasses.take(1)
        is KtNameReferenceExpression -> if (localDeclaration(receiver) != null) {
            emptyList()
        } else {
            classesNamed(receiver.getReferencedName(), scope)
        }
        is KtDotQualifiedExpression -> {
            val name = (receiver.selectorExpression as? KtNameReferenceExpression)?.getReferencedName()
            if (name == null) {
                emptyList()
            } else {
                receiverClasses(receiver.receiverExpression, scope)
                    .flatMap { index.membersNamed(it, name) }
                    .filterIsInstance<ClassDeclaration>()
            }
        }
        else -> emptyList()
    }

    /**
     * The classes of the sources the type of [expression] names: null when nothing written says it, empty when it is a
     * library's type. [visiting] guards against declarations whose types are written in terms of each other.
     */
    private fun valueTypes(
        expression: KtExpression,
        scope: CodeScope,
        visiting: Set<PsiElement>,
    ): List<ClassDeclaration>? =
        when (expression) {
            is KtThisExpression -> scope.enclosingClasses.take(1)
            is KtParenthesizedExpression -> expression.expression?.let { valueTypes(it, scope, visiting) }
            is KtNameReferenceExpression -> {
                val local = localDeclaration(expression)
                if (local != null) {
                    localTypes(local, scope, visiting)
                } else {
                    val values = resolve(expression.getReferencedName(), scope).filter { it !is FunctionDeclaration }
                    declaredTypes(values, visiting)
                }
            }
            is KtCallExpression -> (expression.calleeExpression as? KtNameReferenceExpression)
                ?.let { declaredTypes(resolve(it.getReferencedName(), scope), visiting) }
            is KtQualifiedExpression -> when (val selector = expression.selectorExpression) {
                // A composition local's value is of the type the local is declared for, such as the app's graph
                is KtNameReferenceExpression if selector.getReferencedName() == "current" ->
                    compositionLocalTypes(expression.receiverExpression, scope)
                is KtNameReferenceExpression -> declaredTypes(
                    memberTargets(selector.getReferencedName(), expression.receiverExpression, scope, visiting)
                        .filter { it !is FunctionDeclaration },
                    visiting,
                )
                is KtCallExpression -> (selector.calleeExpression as? KtNameReferenceExpression)?.let {
                    declaredTypes(
                        memberTargets(it.getReferencedName(), expression.receiverExpression, scope, visiting),
                        visiting,
                    )
                }
                else -> null
            }
            else -> null
        }

    private fun declaredTypes(declarations: List<Declaration>, visiting: Set<PsiElement>): List<ClassDeclaration>? {
        val types = declarations.filter { it.element !in visiting }.mapNotNull { declaration ->
            val scope = CodeScope.of(declaration)
            val nowVisiting = visiting + declaration.element
            when (declaration) {
                is ClassDeclaration -> listOf(declaration)
                is PropertyDeclaration -> declaration.element.typeReference?.let { typeClasses(it, scope) }
                    ?: declaration.element.initializer?.let { valueTypes(it, scope, nowVisiting) }
                is FunctionDeclaration -> declaration.element.typeReference?.let { typeClasses(it, scope) }
                    ?: declaration.element.bodyExpression
                        ?.takeIf { !declaration.element.hasBlockBody() }
                        ?.let { valueTypes(it, scope, nowVisiting) }
            }
        }
        return if (types.isEmpty()) null else types.flatten().distinct()
    }

    private fun compositionLocalTypes(local: KtExpression, scope: CodeScope): List<ClassDeclaration>? {
        val name = (local as? KtNameReferenceExpression)?.getReferencedName() ?: return null
        val types = resolve(name, scope).filterIsInstance<PropertyDeclaration>().mapNotNull { declaration ->
            val declaredType = (declaration.element.typeReference?.typeElement as? KtUserType)?.typeArguments
            val initializerType = (declaration.element.initializer as? KtCallExpression)?.typeArguments
            (declaredType ?: initializerType)?.lastOrNull()?.typeReference
                ?.let { typeClasses(it, CodeScope.of(declaration)) }
        }
        return if (types.isEmpty()) null else types.flatten()
    }

    private fun localTypes(
        local: KtCallableDeclaration,
        scope: CodeScope,
        visiting: Set<PsiElement>,
    ): List<ClassDeclaration>? {
        if (local in visiting) return null
        return local.typeReference?.let { typeClasses(it, scope) }
            ?: (local as? KtProperty)?.initializer?.let { valueTypes(it, scope, visiting + local) }
    }

    /** The classes of the sources [typeReference] names, or null when it names a type parameter, which says nothing. */
    private fun typeClasses(typeReference: KtTypeReference, scope: CodeScope): List<ClassDeclaration>? {
        val element = typeReference.typeElement.let { (it as? KtNullableType)?.innerType ?: it }
        val name = (element as? KtUserType)?.referencedName ?: return emptyList()
        val isTypeParameter = generateSequence<PsiElement>(typeReference) { it.parent }
            .takeWhile { it !is KtFile }
            .any { owner -> owner is KtTypeParameterListOwner && owner.typeParameters.any { it.name == name } }
        return if (isTypeParameter) null else classesNamed(name, scope)
    }

    /** The local variable or parameter [reference] names, if one is in scope where it is written. */
    private fun localDeclaration(reference: KtNameReferenceExpression): KtCallableDeclaration? {
        val name = reference.getReferencedName()
        var element: PsiElement? = reference.parent
        while (element != null && element !is KtFile) {
            val local = when (element) {
                is KtBlockExpression ->
                    element.statements
                        .filterIsInstance<KtProperty>()
                        // A local stands for its name only after it, never in its own initializer
                        .lastOrNull { it.name == name && it.textRange.endOffset <= reference.textOffset }
                is KtFunction -> element.valueParameters.firstOrNull { it.name == name }
                is KtClassOrObject -> element.primaryConstructorParameters.firstOrNull { it.name == name }
                else -> null
            }
            if (local != null) return local
            element = element.parent
        }
        return null
    }
}
