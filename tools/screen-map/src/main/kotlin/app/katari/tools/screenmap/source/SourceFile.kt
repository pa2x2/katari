package app.katari.tools.screenmap.source

import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.KtFile

/** A Kotlin file of the apps' sources, by its path from the repository root. */
internal class SourceFile(
    val path: String,
    /** The platforms whose builds compile it, from the source set it is in. */
    val platforms: Set<Platform>,
    val kt: KtFile,
) {
    private val lineStarts: IntArray = buildList {
        add(0)
        kt.text.forEachIndexed { index, char -> if (char == '\n') add(index + 1) }
    }.toIntArray()

    fun lineOf(element: PsiElement): Int {
        val index = lineStarts.binarySearch(element.textOffset)
        return if (index >= 0) index + 1 else -index - 1
    }
}
