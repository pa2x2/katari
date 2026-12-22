package app.katari.gradle.uikit

import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtUserType

/** The full names a file's code uses, as its imports resolve them. */
internal class SourceNames(kt: KtFile) {
    private val imported = kt.importDirectives.filter { !it.isAllUnder }.mapNotNull { directive ->
        val name = directive.importedFqName?.asString() ?: return@mapNotNull null
        (directive.aliasName ?: name.substringAfterLast('.')) to name
    }.groupBy({ it.first }, { it.second })

    private val importedPackages =
        kt.importDirectives.filter { it.isAllUnder }.mapNotNull { it.importedFqName?.asString() }

    /**
     * Everything [reference] may stand for: the name alone, which is how an extension is called, and with the names
     * written before it, such as `GridCells.Fixed`.
     */
    fun namesOf(reference: KtNameReferenceExpression): List<String> =
        listOfNotNull(listOf(reference.getReferencedName()), reference.path()).distinct().flatMap(::resolve)

    private fun resolve(path: List<String>): List<String> {
        val known = imported[path.first()] ?: importedPackages.map { "$it.${path.first()}" }
        val members = path.drop(1)
        return known.map { (listOf(it) + members).joinToString(".") } + path.joinToString(".")
    }

    private fun KtNameReferenceExpression.path(): List<String>? {
        (parent as? KtUserType)?.let { return it.path() }
        val called = (parent as? KtCallExpression)?.takeIf { it.calleeExpression === this } ?: this
        val qualified = called.parent as? KtDotQualifiedExpression
        if (qualified == null || qualified.selectorExpression !== called) return null
        return qualified.receiverExpression.path()?.plus(getReferencedName())
    }

    private fun KtUserType.path(): List<String>? {
        val name = referencedName ?: return null
        val qualifier = qualifier ?: return listOf(name)
        return qualifier.path()?.plus(name)
    }

    private fun KtExpression.path(): List<String>? = when (this) {
        is KtNameReferenceExpression -> listOf(getReferencedName())
        is KtDotQualifiedExpression ->
            (selectorExpression as? KtNameReferenceExpression)?.let { selector ->
                receiverExpression.path()?.plus(selector.getReferencedName())
            }
        else -> null
    }
}
