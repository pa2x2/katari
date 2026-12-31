package app.katari.gradle.tasks

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.w3c.dom.NodeList
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * A moko-resources `strings.xml` or `plurals.xml`: `resources/<locale>/<file>`, where `resources` is a source set's
 * `moko-resources` folder and `base` is the English every locale translates.
 */
internal class StringResourceFile(val file: File) {
    val locale: String = file.parentFile.name
    val isBase: Boolean = locale == BASE_LOCALE
    val sourceSet: String = file.parentFile.parentFile.parentFile.name

    val texts: List<StringResource> by lazy {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        root.childNodes.elements().map { element ->
            StringResource(
                key = StringResourceKey(sourceSet, element.tagName, element.getAttribute("name")),
                forms = if (element.tagName == PLURALS) {
                    element.childNodes.elements().associate { it.getAttribute("quantity") to it.textContent }
                } else {
                    mapOf(OTHER to element.textContent)
                },
                isTranslatable = element.getAttribute("translatable") != "false",
            )
        }
    }
}

/** A string and a plural can share their name, so the [kind], the XML tag, belongs to the key. */
internal data class StringResourceKey(val sourceSet: String, val kind: String, val name: String) {
    override fun toString() = "$sourceSet/$kind/$name"
}

/** [forms] are a plural's texts by quantity; a plain string has only [OTHER]. */
internal data class StringResource(
    val key: StringResourceKey,
    val forms: Map<String, String>,
    val isTranslatable: Boolean,
)

internal class StringResources(files: Iterable<File>) {
    private val textsByLocale = files.map(::StringResourceFile)
        .groupBy { it.locale }
        .mapValues { (_, ofLocale) -> ofLocale.flatMap { it.texts }.associateBy { it.key } }

    val base: Map<StringResourceKey, StringResource> = textsByLocale[BASE_LOCALE].orEmpty()
    val translations: Map<String, Map<StringResourceKey, StringResource>> = (textsByLocale - BASE_LOCALE).toSortedMap()
}

internal const val OTHER = "other"

private const val BASE_LOCALE = "base"
private const val PLURALS = "plurals"

private fun NodeList.elements(): List<Element> =
    (0 until length).map(::item).filter { it.nodeType == Node.ELEMENT_NODE }.map { it as Element }
