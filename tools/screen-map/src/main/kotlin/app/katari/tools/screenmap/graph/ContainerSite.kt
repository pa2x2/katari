package app.katari.tools.screenmap.graph

import app.katari.tools.screenmap.declaration.Declaration
import app.katari.tools.screenmap.declaration.FunctionDeclaration
import app.katari.tools.screenmap.source.SourceFile
import org.jetbrains.kotlin.psi.KtCallExpression

/** A call that opens a kit container, such as a dialog, a sheet or a menu; what its arguments draw is shown in it. */
internal class ContainerSite(
    val container: FunctionDeclaration,
    val call: KtCallExpression,
    /** The declaration whose code makes the call. */
    val caller: Declaration,
) : GraphNode {
    override val file: SourceFile get() = caller.file

    val line: Int get() = file.lineOf(call)
}
