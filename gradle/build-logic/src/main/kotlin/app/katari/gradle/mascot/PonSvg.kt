package app.katari.gradle.mascot

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One of Pon's drawings read from its SVG in `assets/mascot`, in the shape both generators write out: groups keep the
 * names the art gives the parts that move (`pon-all`, `pon-wave`, …) and the point each turns on, which is what lets
 * the app move them.
 *
 * The drawings use a small part of SVG, and anything else fails the build rather than drawing wrong:
 * - paths with a fill or a round-capped stroke, an opacity, a transform and an arm clip;
 * - one ellipse, the ground shadow;
 * - groups with a class, a transform, a pivot (`transform-origin`) or the bust's fade mask.
 * The mask isn't drawn: its gradient's band becomes [fade], which the app draws over the drawing.
 */
internal class PonSvg(
    val width: Float,
    val height: Float,
    /** Where the drawing's top and bottom fade out, in viewport units; null for a drawing that doesn't. */
    val fade: ClosedFloatingPointRange<Float>?,
    /** The drawing, already moved so its viewBox starts at 0, 0. */
    val root: PonGroup,
) {
    companion object {
        private val URL_REFERENCE = Regex("""url\(#([^)]+)\)""")

        fun read(file: File): PonSvg {
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val svg = document.documentElement
            check(svg.tagName == "svg") { "${file.name}: not an SVG" }
            val (minX, minY, width, height) = svg.getAttribute("viewBox").split(' ').map(String::toFloat)
            val reader = Reader(file.name, svg)
            val children = svg.elementChildren().mapNotNull(reader::node)
            val origin = PonTransform(e = -minX, f = -minY)
            return PonSvg(
                width = width,
                height = height,
                fade = reader.fade?.let { (it.start - minY)..(it.endInclusive - minY) },
                root = PonGroup(
                    name = null,
                    transform = origin.takeUnless {
                        minX == 0f && minY == 0f
                    },
                    pivot = null,
                    clip = null,
                    children,
                ),
            )
        }
    }

    private class Reader(private val fileName: String, svg: Element) {
        private val definitions = svg.getElementsByTagName("*").let { all ->
            (0 until all.length).map {
                all.item(it) as Element
            }.filter { it.hasAttribute("id") }.associateBy { it.getAttribute("id") }
        }

        var fade: ClosedFloatingPointRange<Float>? = null
            private set

        fun node(element: Element): PonNode? = when (element.tagName) {
            "defs", "mask", "clipPath", "linearGradient" -> null
            "g" -> group(element)
            "path" -> shape(element, element.getAttribute("d"))
            "ellipse" -> shape(element, ellipse(element))
            else -> error("$fileName: <${element.tagName}> isn't drawn")
        }

        private fun group(element: Element): PonGroup {
            element.attribute("mask")?.let { fade = fadeBand(reference(it)) }
            val children = element.elementChildren().mapNotNull(::node)
            val name = element.attribute("class")
            val transform = element.attribute("transform")?.let(PonTransform::parse)
            val pivot = element.attribute("transform-origin")?.let(::pivot)
            // The app moves a named group about its own pivot, so a transform of its own goes on a group inside it
            return if (name != null && transform != null) {
                PonGroup(
                    name,
                    transform = null,
                    pivot,
                    clip = null,
                    listOf(PonGroup(null, transform, pivot = null, clip = null, children)),
                )
            } else {
                PonGroup(name, transform, pivot, clip = null, children)
            }
        }

        private fun shape(element: Element, pathData: String): PonNode {
            val path = PonPath(
                pathData = pathData,
                fill = element.attribute("fill").takeUnless { it == "none" }?.let(::argb),
                stroke = element.attribute("stroke")?.let(::argb),
                strokeWidth = element.attribute("stroke-width")?.toFloat() ?: 1f,
                roundCap = element.attribute("stroke-linecap") == "round",
                roundJoin = element.attribute("stroke-linejoin") == "round",
                alpha = element.attribute("opacity")?.toFloat() ?: 1f,
            )
            val transform = element.attribute("transform")?.let(PonTransform::parse)
            val clip = element.attribute("clip-path")?.let { clipPathData(reference(it)) }
            return if (transform == null &&
                clip == null
            ) {
                path
            } else {
                PonGroup(null, transform, pivot = null, clip, listOf(path))
            }
        }

        // The art writes a pivot as two numbers in the group's own units
        private fun pivot(value: String): Pair<Float, Float> {
            val numbers = value.trim().split(Regex("""\s+""")).mapNotNull(String::toFloatOrNull)
            check(numbers.size == 2) { "$fileName: transform-origin $value isn't two numbers" }
            return numbers[0] to numbers[1]
        }

        private fun ellipse(element: Element): String {
            val (cx, cy, rx, ry) = listOf("cx", "cy", "rx", "ry").map { element.getAttribute(it).toFloat() }
            return "M${cx - rx} ${cy}a$rx $ry 0 1 0 ${2 * rx} 0a$rx $ry 0 1 0 ${-2 * rx} 0Z"
        }

        // The arm clip is cut even-odd; a vector clip is filled non-zero, so later outlines turn against the first
        private fun clipPathData(clipPath: Element): String {
            val shape = clipPath.elementChildren().single()
            check(shape.tagName == "path") { "$fileName: a clip that isn't one path" }
            return if (shape.attribute("clip-rule") == "evenodd") {
                PonPathOutline.nonZeroFromEvenOdd(shape.getAttribute("d"))
            } else {
                shape.getAttribute("d")
            }
        }

        // The fade is a mask whose rectangle is filled with a vertical gradient from white (shown) to black (gone)
        private fun fadeBand(mask: Element): ClosedFloatingPointRange<Float> {
            val rect = mask.elementChildren().single { it.tagName == "rect" }
            val gradient = reference(checkNotNull(rect.attribute("fill")) { "$fileName: a mask with no gradient" })
            check(gradient.tagName == "linearGradient" && gradient.getAttribute("x1") == gradient.getAttribute("x2")) {
                "$fileName: the mask isn't a vertical gradient"
            }
            val stops = gradient.elementChildren().map { it.getAttribute("stop-color") }
            check(stops == listOf("#fff", "#000")) { "$fileName: the mask doesn't fade from shown to gone" }
            return gradient.getAttribute("y1").toFloat()..gradient.getAttribute("y2").toFloat()
        }

        private fun reference(url: String): Element {
            val id = checkNotNull(URL_REFERENCE.matchEntire(url)) { "$fileName: $url isn't a reference" }.groupValues[1]
            return checkNotNull(definitions[id]) { "$fileName: nothing is called $id" }
        }

        private fun argb(color: String): Long {
            val hex = color.removePrefix("#").let {
                if (it.length ==
                    3
                ) {
                    it.map { c -> "$c$c" }.joinToString("")
                } else {
                    it
                }
            }
            check(color.startsWith("#") && hex.length == 6) { "$fileName: colour $color" }
            return 0xFF000000 or hex.toLong(16)
        }
    }
}

internal sealed interface PonNode

internal class PonGroup(
    val name: String?,
    val transform: PonTransform?,
    /** The point the app moves the group about, in the group's own units; null for one that doesn't move. */
    val pivot: Pair<Float, Float>?,
    val clip: String?,
    val children: List<PonNode>,
) : PonNode

internal class PonPath(
    val pathData: String,
    /** 0xAARRGGBB, or null for no fill. */
    val fill: Long?,
    val stroke: Long?,
    val strokeWidth: Float,
    val roundCap: Boolean,
    val roundJoin: Boolean,
    val alpha: Float,
) : PonNode

/**
 * An SVG transform as a vector group states it: a translation, then a rotation in degrees and a scale about the
 * group's origin. The drawings never skew, which is the one case this can't state.
 */
internal class PonTransform(
    val e: Float = 0f,
    val f: Float = 0f,
    val rotation: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
) {
    companion object {
        private val STEP = Regex("""(translate|rotate|scale)\(([^)]*)\)""")

        fun parse(value: String): PonTransform {
            var matrix = Matrix.IDENTITY
            STEP.findAll(value).forEach { step ->
                val numbers = step.groupValues[2].trim().split(Regex("""[\s,]+""")).map(String::toDouble)
                matrix = matrix * when (step.groupValues[1]) {
                    "translate" -> Matrix.translate(numbers[0], numbers.getOrElse(1) { 0.0 })
                    "scale" -> Matrix.scale(numbers[0], numbers.getOrElse(1) { numbers[0] })
                    else -> if (numbers.size == 3) {
                        Matrix.translate(numbers[1], numbers[2]) * Matrix.rotate(numbers[0]) *
                            Matrix.translate(-numbers[1], -numbers[2])
                    } else {
                        Matrix.rotate(numbers[0])
                    }
                }
            }
            return matrix.decompose(value)
        }
    }

    private class Matrix(val a: Double, val b: Double, val c: Double, val d: Double, val e: Double, val f: Double) {
        operator fun times(o: Matrix) = Matrix(
            a * o.a + c * o.b,
            b * o.a + d * o.b,
            a * o.c + c * o.d,
            b * o.c + d * o.d,
            a * o.e + c * o.f + e,
            b * o.e + d * o.f + f,
        )

        fun decompose(source: String): PonTransform {
            check(abs(a * c + b * d) < 1e-6) { "transform $source skews" }
            val scaleX = sqrt(a * a + b * b)
            return PonTransform(
                e = e.toFloat(),
                f = f.toFloat(),
                rotation = Math.toDegrees(atan2(b, a)).toFloat(),
                scaleX = scaleX.toFloat(),
                scaleY = ((a * d - b * c) / scaleX).toFloat(),
            )
        }

        companion object {
            val IDENTITY = Matrix(1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
            fun translate(x: Double, y: Double) = Matrix(1.0, 0.0, 0.0, 1.0, x, y)
            fun scale(x: Double, y: Double) = Matrix(x, 0.0, 0.0, y, 0.0, 0.0)
            fun rotate(
                degrees: Double,
            ) = Math.toRadians(degrees).let { Matrix(cos(it), sin(it), -sin(it), cos(it), 0.0, 0.0) }
        }
    }
}

private fun Node.elementChildren(): List<Element> = (0 until childNodes.length).mapNotNull {
    childNodes.item(it) as? Element
}

private fun Element.attribute(name: String): String? = getAttribute(name).takeIf { it.isNotEmpty() }
