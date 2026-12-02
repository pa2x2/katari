package app.katari.tools.screenmap.surface

import app.katari.tools.screenmap.declaration.ClassDeclaration
import app.katari.tools.screenmap.declaration.DeclarationIndex

/** The classes that are places of their own, by the library supertypes they extend. Earlier kinds win. */
internal enum class ClassSurfaceKind(
    val label: String,
    private val superTypeNames: Set<String>,
) {
    ACTIVITY("activity", setOf("Activity", "ComponentActivity", "AppCompatActivity", "FragmentActivity")),

    // Voyager's tabs are screens too, so they come first
    TAB("tab", setOf("Tab")),
    SCREEN("screen", setOf("Screen")),
    ;

    companion object {
        fun of(declaration: ClassDeclaration, index: DeclarationIndex): ClassSurfaceKind? {
            if (!declaration.isConcrete) return null
            val superTypeNames = index.librarySuperTypeNames(declaration)
            return entries.firstOrNull { kind -> kind.superTypeNames.any { it in superTypeNames } }
        }
    }
}
