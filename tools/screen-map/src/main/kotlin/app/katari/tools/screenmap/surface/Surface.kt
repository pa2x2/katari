package app.katari.tools.screenmap.surface

import app.katari.tools.screenmap.declaration.ClassDeclaration
import app.katari.tools.screenmap.declaration.Declaration
import app.katari.tools.screenmap.graph.ContainerSite
import app.katari.tools.screenmap.source.SourceFile

/** Something the user sees as a place of its own: a screen, a tab or an activity, or a container open over one. */
internal sealed interface Surface {
    val name: String

    /** What kind of place it is, such as `screen`, or for a container `dialog`, `sheet` or `menu`. */
    val kind: String

    val file: SourceFile

    val line: Int
}

internal class ClassSurface(
    val declaration: ClassDeclaration,
    val classKind: ClassSurfaceKind,
) : Surface {
    override val name: String get() = declaration.displayName
    override val kind: String get() = classKind.label
    override val file: SourceFile get() = declaration.file
    override val line: Int get() = declaration.line
}

internal class ContainerSurface(val site: ContainerSite, override val kind: String) : Surface {
    override val name: String get() = "${site.container.name} in ${site.caller.displayName}"
    override val file: SourceFile get() = site.file
    override val line: Int get() = site.line
}

/** Where an app starts that isn't a surface itself, such as the desktop app's `main`. */
internal class StartSurface(val declaration: Declaration) : Surface {
    override val name: String get() = declaration.displayName
    override val kind: String get() = "start"
    override val file: SourceFile get() = declaration.file
    override val line: Int get() = declaration.line
}
