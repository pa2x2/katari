package app.katari.gradle.mascot

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Writes Pon's drawings in `assets/mascot` as Compose `ImageVector`s, one file per drawing so an app only keeps those
 * it draws. Each folder of the art becomes an object named after it (`full` → `PonFull`), which the module declares;
 * a drawing's tones become one accessor: `PonFull.Empty` is a `PonTones` of `empty-light.svg`, `empty-dark.svg`,
 * `empty-grey-light.svg` and `empty-grey-dark.svg`, and `PonHead.Hello` a `PonFaceTones` of `hello.svg` and
 * `hello-grey.svg`.
 *
 * Unlike the icon modules' converter this keeps the drawing's named groups, which the app moves.
 */
@CacheableTask
abstract class GeneratePonImageVectorsTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val artDirectory: DirectoryProperty

    @get:Input
    abstract val packageName: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val output = outputDirectory.get().asFile.apply {
            deleteRecursively()
            mkdirs()
        }
        artDirectory.get().asFile.listFiles { file ->
            file.isDirectory
        }.orEmpty().sortedBy { it.name }.forEach { folder ->
            val owner = "Pon${pascal(folder.name)}"
            val drawings = folder.listFiles { file -> file.extension == "svg" }.orEmpty().sortedBy { it.name }
            check(drawings.isNotEmpty()) { "${folder.name} holds no drawings" }
            drawings.forEach { svg ->
                val name = PonTone.of(svg.nameWithoutExtension).let { (base, tone) -> tone.drawingName(base) }
                File(output, "${folder.name}/${pascal(folder.name)}$name.kt").apply { parentFile.mkdirs() }
                    .writeText(drawingFile(folder.name, owner, svg))
            }
            drawings.groupBy { PonTone.of(it.nameWithoutExtension).first }.forEach { (base, files) ->
                File(output, "${folder.name}/${pascal(folder.name)}${pascal(base)}Tones.kt")
                    .writeText(
                        tonesFile(
                            folder.name,
                            owner,
                            base,
                            files.map {
                                PonTone.of(it.nameWithoutExtension).second
                            },
                        ),
                    )
            }
        }
    }

    private fun drawingFile(folder: String, owner: String, svg: File): String {
        val drawing = PonSvg.read(svg)
        val name = PonTone.of(svg.nameWithoutExtension).let { (base, tone) -> tone.drawingName(base) }
        val backing = "${folder}$name"
        return buildString {
            appendLine(
                "// Generated from assets/mascot/$folder/${svg.name} by ${GeneratePonImageVectorsTask::class.simpleName}; edit the drawing instead.",
            )
            appendLine("package ${packageName.get()}")
            appendLine()
            IMPORTS.forEach { appendLine("import $it") }
            appendLine()
            appendLine("internal val $owner.$name: PonDrawing")
            appendLine("    get() = $backing")
            appendLine()
            appendLine("private val $backing: PonDrawing by lazy {")
            appendLine("    PonDrawing(")
            append("        vector = ImageVector.Builder(name = \"$folder/${svg.nameWithoutExtension}\", ")
            append("defaultWidth = ${f(drawing.width)}.dp, defaultHeight = ${f(drawing.height)}.dp, ")
            appendLine(
                "viewportWidth = ${f(drawing.width)}, viewportHeight = ${f(drawing.height)}, autoMirror = false)",
            )
            appendLine("            .apply {")
            node(drawing.root, indent = "                ")
            appendLine("            }.build(),")
            appendLine("        fade = ${drawing.fade?.let { "${f(it.start)}..${f(it.endInclusive)}" } ?: "null"},")
            appendLine("    )")
            appendLine("}")
        }
    }

    private fun StringBuilder.node(node: PonNode, indent: String) {
        when (node) {
            is PonPath -> {
                append(indent).append("addPath(pathData = addPathNodes(\"${node.pathData}\")")
                node.fill?.let { append(", fill = SolidColor(Color(0x${hex(it)}))") }
                node.stroke?.let {
                    append(", stroke = SolidColor(Color(0x${hex(it)})), strokeLineWidth = ${f(node.strokeWidth)}")
                    if (node.roundCap) append(", strokeLineCap = StrokeCap.Round")
                    if (node.roundJoin) append(", strokeLineJoin = StrokeJoin.Round")
                }
                if (node.alpha != 1f) append(", fillAlpha = ${f(node.alpha)}, strokeAlpha = ${f(node.alpha)}")
                appendLine(")")
            }
            is PonGroup -> {
                val parameters = buildList {
                    node.name?.let { add("name = \"$it\"") }
                    node.pivot?.let { (x, y) ->
                        add("pivotX = ${f(x)}")
                        add("pivotY = ${f(y)}")
                    }
                    node.transform?.let { transform ->
                        if (transform.e != 0f) add("translationX = ${f(transform.e)}")
                        if (transform.f != 0f) add("translationY = ${f(transform.f)}")
                        if (transform.rotation != 0f) add("rotate = ${f(transform.rotation)}")
                        if (transform.scaleX != 1f) add("scaleX = ${f(transform.scaleX)}")
                        if (transform.scaleY != 1f) add("scaleY = ${f(transform.scaleY)}")
                    }
                    node.clip?.let { add("clipPathData = addPathNodes(\"$it\")") }
                }
                appendLine("${indent}group(${parameters.joinToString()}) {")
                node.children.forEach { node(it, "$indent    ") }
                appendLine("$indent}")
            }
        }
    }

    private fun tonesFile(folder: String, owner: String, base: String, tones: List<PonTone>): String {
        val name = pascal(base)
        val kind = PonTone.kind(tones) { "$folder/$base has tones ${tones.joinToString()}" }
        return buildString {
            appendLine(
                "// Generated from the drawings of assets/mascot/$folder/$base by ${GeneratePonImageVectorsTask::class.simpleName}.",
            )
            appendLine("package ${packageName.get()}")
            appendLine()
            appendLine("val $owner.$name: ${kind.typeName}")
            append("    get() = ${kind.typeName}(")
            append(kind.tones.joinToString { tone -> "${tone.parameter} = { $owner.${tone.drawingName(base)} }" })
            appendLine(")")
        }
    }

    private companion object {
        val IMPORTS = listOf(
            "androidx.compose.ui.graphics.Color",
            "androidx.compose.ui.graphics.SolidColor",
            "androidx.compose.ui.graphics.StrokeCap",
            "androidx.compose.ui.graphics.StrokeJoin",
            "androidx.compose.ui.graphics.vector.ImageVector",
            "androidx.compose.ui.graphics.vector.addPathNodes",
            "androidx.compose.ui.graphics.vector.group",
            "androidx.compose.ui.unit.dp",
        )

        fun f(value: Float): String = "${value}f"

        fun hex(argb: Long): String = argb.toString(16).uppercase().padStart(8, '0')
    }
}

/** The tones a drawing comes in, told apart by the end of its file name. */
internal enum class PonTone(val suffix: String, val parameter: String) {
    GreyLight("-grey-light", "greyLight"),
    GreyDark("-grey-dark", "greyDark"),
    Light("-light", "light"),
    Dark("-dark", "dark"),
    Grey("-grey", "grey"),
    Colour("", "colour"),
    ;

    /** What the module calls one tone of a drawing: `EmptyLight`, `HelloColour`. */
    fun drawingName(base: String): String = pascal(base) + parameter.replaceFirstChar(Char::uppercaseChar)

    /** A set of tones a drawing comes in, and the type that holds them in the module. */
    enum class Kind(val typeName: String, val tones: List<PonTone>) {
        Surfaces("PonTones", listOf(Light, Dark, GreyLight, GreyDark)),
        Faces("PonFaceTones", listOf(Colour, Grey)),
    }

    companion object {
        /** The drawing's name without its tone, and the tone. */
        fun of(fileName: String): Pair<String, PonTone> {
            val tone = entries.first { fileName.endsWith(it.suffix) }
            return fileName.removeSuffix(tone.suffix) to tone
        }

        fun kind(tones: List<PonTone>, describe: () -> String): Kind =
            Kind.entries.singleOrNull { it.tones.toSet() == tones.toSet() }
                ?: error("${describe()}; expected one of ${Kind.entries.map { it.tones }}")
    }
}

internal fun pascal(name: String): String = name.split('-').joinToString("") { part ->
    part.replaceFirstChar(Char::uppercaseChar)
}
