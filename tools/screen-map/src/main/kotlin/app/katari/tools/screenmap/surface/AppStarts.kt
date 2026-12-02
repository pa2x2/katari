package app.katari.tools.screenmap.surface

import app.katari.tools.screenmap.declaration.DeclarationIndex
import app.katari.tools.screenmap.declaration.FunctionDeclaration
import app.katari.tools.screenmap.graph.GraphNode
import app.katari.tools.screenmap.source.Platform
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

private const val ANDROID_MANIFEST = "app/src/main/AndroidManifest.xml"
private const val DESKTOP_BUILD_SCRIPT = "desktop/build.gradle.kts"
private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
private val DESKTOP_MAIN_CLASS = Regex("""mainClass\s*=\s*"(.+)\.(\w+)Kt"""")

/**
 * Where each app starts, as its build declares it: the Android app's launcher activity and the desktop app's `main`.
 * [surfaces] gives the surface of a class that is one.
 */
internal fun appStarts(
    root: File,
    index: DeclarationIndex,
    surfaces: (GraphNode) -> Surface?,
): Map<Platform, Surface> = mapOf(
    Platform.ANDROID to androidLauncher(root, index, surfaces),
    Platform.DESKTOP to desktopMain(root, index),
)

private fun androidLauncher(root: File, index: DeclarationIndex, surfaces: (GraphNode) -> Surface?): Surface {
    val manifest = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(root.resolve(ANDROID_MANIFEST))
    val activities = manifest.getElementsByTagName("activity")
    val launcher = (0 until activities.length)
        .map { activities.item(it) as Element }
        .single { activity ->
            val categories = activity.getElementsByTagName("category")
            (0 until categories.length).any {
                (categories.item(it) as Element).getAttributeNS(ANDROID_NAMESPACE, "name") ==
                    "android.intent.category.LAUNCHER"
            }
        }
        .getAttributeNS(ANDROID_NAMESPACE, "name")
    // A name starting with a dot is relative to the app's namespace, which the build script holds
    val suffix = if (launcher.startsWith(".")) launcher else ".$launcher"
    val activity = index.classes.single { it.fqName.endsWith(suffix) && Platform.ANDROID in it.file.platforms }
    return checkNotNull(surfaces(activity)) { "The launcher activity $launcher is not an activity the map knows" }
}

private fun desktopMain(root: File, index: DeclarationIndex): Surface {
    val (packageName, fileName) = checkNotNull(DESKTOP_MAIN_CLASS.find(root.resolve(DESKTOP_BUILD_SCRIPT).readText())) {
        "$DESKTOP_BUILD_SCRIPT names no main class"
    }.destructured
    val main = index.declarations.filterIsInstance<FunctionDeclaration>().single {
        it.name == "main" && it.owner == null && it.packageName == packageName && it.file.kt.name == "$fileName.kt"
    }
    return StartSurface(main)
}
