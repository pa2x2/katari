package app.katari.tools.screenmap.graph

import app.katari.tools.screenmap.declaration.ClassDeclaration
import app.katari.tools.screenmap.declaration.Declaration
import app.katari.tools.screenmap.declaration.DeclarationIndex
import app.katari.tools.screenmap.declaration.FunctionDeclaration
import app.katari.tools.screenmap.declaration.PropertyDeclaration
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtAnnotationEntry
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtCallableReferenceExpression
import org.jetbrains.kotlin.psi.KtDelegatedSuperTypeEntry
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectLiteralExpression
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtSuperTypeCallEntry
import org.jetbrains.kotlin.psi.KtTypeArgumentList
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.KtValueArgumentName

/**
 * What each declaration's code calls or names, and the containers it opens. A declaration's own code is its parameters'
 * defaults and its body; a class's is its constructors, initializers and supertype arguments, never its members, which
 * are nodes of their own. Lambdas and local declarations belong to the code they are written in.
 */
internal class CodeGraph private constructor(
    private val edges: Map<GraphNode, Set<GraphNode>>,
    val sites: List<ContainerSite>,
) {
    fun targets(node: GraphNode): Set<GraphNode> = edges[node].orEmpty()

    /** The nodes whose code reaches [node] directly. */
    val sources: Map<GraphNode, List<GraphNode>> by lazy {
        edges.flatMap { (source, targets) -> targets.map { it to source } }.groupBy({ it.first }, { it.second })
    }

    companion object {
        /**
         * Links the code of [declarations]. A call to one of [containers] becomes a [ContainerSite] when the calling
         * declaration [opensContainers]. A call through a value of an unknown type reaches the members it names, unless
         * [reachedByReference] says their class is only reached by naming it, as a screen is.
         */
        fun build(
            index: DeclarationIndex,
            declarations: List<Declaration>,
            containers: Set<FunctionDeclaration>,
            opensContainers: (Declaration) -> Boolean,
            reachedByReference: (ClassDeclaration) -> Boolean,
        ): CodeGraph {
            val builder = Builder(index, containers, reachedByReference)
            declarations.forEach { builder.add(it, opensContainers(it)) }
            return CodeGraph(builder.edges, builder.sites)
        }
    }

    private class Builder(
        index: DeclarationIndex,
        private val containers: Set<FunctionDeclaration>,
        reachedByReference: (ClassDeclaration) -> Boolean,
    ) {
        val edges = mutableMapOf<GraphNode, MutableSet<GraphNode>>()
        val sites = mutableListOf<ContainerSite>()
        private val names = NameResolver(index, reachedByReference)

        fun add(declaration: Declaration, opensContainers: Boolean) {
            val context = WalkContext(CodeScope.of(declaration), opensContainers)
            ownCode(declaration).forEach { walk(it, declaration, context) }
        }

        private fun ownCode(declaration: Declaration): List<PsiElement> = when (declaration) {
            is FunctionDeclaration -> declaration.element.valueParameters.mapNotNull { it.defaultValue } +
                listOfNotNull(declaration.element.bodyExpression)
            is PropertyDeclaration -> listOfNotNull(
                declaration.element.initializer,
                declaration.element.delegateExpression,
            ) + declaration.element.accessors.mapNotNull { it.bodyExpression }
            is ClassDeclaration -> {
                val element = declaration.element
                element.primaryConstructorParameters.mapNotNull { it.defaultValue } +
                    element.superTypeListEntries.mapNotNull { entry ->
                        when (entry) {
                            is KtSuperTypeCallEntry -> entry.valueArgumentList
                            is KtDelegatedSuperTypeEntry -> entry.delegateExpression
                            else -> null
                        }
                    } +
                    element.getAnonymousInitializers().mapNotNull { it.body } +
                    element.secondaryConstructors.flatMap { constructor ->
                        listOfNotNull(constructor.getDelegationCallOrNull(), constructor.bodyExpression)
                    }
            }
        }

        private fun walk(element: PsiElement, owner: GraphNode, context: WalkContext) {
            when (element) {
                is KtTypeReference, is KtTypeArgumentList, is KtAnnotationEntry, is KtValueArgumentName -> return
                is KtQualifiedExpression -> return walkQualified(element, owner, context)
                is KtCallExpression -> return walkCall(element, null, owner, context)
                is KtCallableReferenceExpression -> return walkCallableReference(element, owner, context)
                is KtObjectLiteralExpression -> return walkObjectLiteral(element, owner, context)
                is KtNameReferenceExpression ->
                    return link(owner, values(names.resolve(element.getReferencedName(), context.scope)))
            }
            var child = element.firstChild
            while (child != null) {
                walk(child, owner, context)
                child = child.nextSibling
            }
        }

        private fun walkQualified(expression: KtQualifiedExpression, owner: GraphNode, context: WalkContext) {
            val receiver = expression.receiverExpression
            walk(receiver, owner, context)
            when (val selector = expression.selectorExpression) {
                is KtCallExpression -> walkCall(selector, receiver, owner, context)
                is KtNameReferenceExpression ->
                    link(owner, values(names.memberTargets(selector.getReferencedName(), receiver, context.scope)))
                null -> Unit
                else -> walk(selector, owner, context)
            }
        }

        private fun walkCall(call: KtCallExpression, receiver: KtExpression?, owner: GraphNode, context: WalkContext) {
            val callee = call.calleeExpression
            val targets = if (callee is KtNameReferenceExpression) {
                names.callTargets(callee.getReferencedName(), receiver, context.scope)
            } else {
                callee?.let { walk(it, owner, context) }
                emptyList()
            }
            val container = targets.filterIsInstance<FunctionDeclaration>().firstOrNull { it in containers }
            link(owner, targets.filter { it !== container })
            val argumentOwner = if (container != null && context.opensContainers) {
                ContainerSite(container, call, context.scope.declaration).also { site ->
                    sites += site
                    link(owner, listOf(site))
                }
            } else {
                owner
            }
            call.valueArgumentList?.let { walk(it, argumentOwner, context) }
            // A lambda converted to a fun interface is its implementation, run where that interface's function is
            val implemented = targets.filterIsInstance<ClassDeclaration>().filter { it.isFunInterface }
                .flatMap { type -> type.members.filterIsInstance<FunctionDeclaration>().filter { !it.hasBody } }
            val lambdaOwners = implemented.ifEmpty { listOf(argumentOwner) }
            call.lambdaArguments.forEach { lambda -> lambdaOwners.forEach { walk(lambda, it, context) } }
        }

        // An object literal's overrides run where the members they override are called, as a bound service's would
        private fun walkObjectLiteral(literal: KtObjectLiteralExpression, owner: GraphNode, context: WalkContext) {
            val objectDeclaration = literal.objectDeclaration
            val superClasses = objectDeclaration.superTypeListEntries
                .mapNotNull { it.typeAsUserType?.referencedName }
                .flatMap { names.classesNamed(it, context.scope) }
            objectDeclaration.superTypeListEntries.forEach { walk(it, owner, context) }
            objectDeclaration.body?.declarations.orEmpty().forEach { declaration ->
                val overrides = declaration is KtNamedFunction && declaration.hasModifier(KtTokens.OVERRIDE_KEYWORD)
                val overridden = if (overrides) {
                    superClasses.flatMap { type -> type.members.filter { it.name == declaration.name } }
                } else {
                    emptyList()
                }
                overridden.ifEmpty { listOf(owner) }.forEach { walk(declaration, it, context) }
            }
        }

        private fun walkCallableReference(
            reference: KtCallableReferenceExpression,
            owner: GraphNode,
            context: WalkContext,
        ) {
            val receiver = reference.receiverExpression
            receiver?.let { walk(it, owner, context) }
            link(owner, names.callTargets(reference.callableReference.getReferencedName(), receiver, context.scope))
        }

        // A bare name is a value: a property, or an object or class named as one. Naming a function calls nothing.
        private fun values(declarations: List<Declaration>) = declarations.filter { it !is FunctionDeclaration }

        private fun link(owner: GraphNode, targets: List<GraphNode>) {
            if (targets.isEmpty()) return
            edges.getOrPut(owner) { LinkedHashSet() } += targets.filter { it !== owner }
        }
    }

    private class WalkContext(val scope: CodeScope, val opensContainers: Boolean)
}
