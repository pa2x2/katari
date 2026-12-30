package app.katari.showcase.desktop.driver

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.localized.stringResource
import javax.accessibility.AccessibleRole

/**
 * Which [Node] a scene means, described for failure messages.
 *
 * What the app words itself is named by its string, not spelled out: rewording one then changes nothing for a scene, and
 * removing one stops the scene that looks for it from compiling. The key must be the one the control itself uses, not
 * another string that happens to read the same. The agent runs in the app, so it reads the very strings the app shows.
 */
internal class Selector(private val description: String, private val predicate: (Node) -> Boolean) {
    fun matches(node: Node): Boolean = predicate(node)

    override fun toString(): String = description

    fun enabled() = Selector("$description, enabled") { matches(it) && it.enabled }

    companion object {
        fun text(text: String) = Selector("text \"$text\"") { text in it.texts }

        fun text(resource: StringResource) = text(stringResource(resource))

        fun textStartsWith(prefix: String) = Selector("text starting \"$prefix\"") { node ->
            node.texts.any { it.startsWith(prefix) }
        }

        fun textMatches(pattern: Regex) = Selector("text matching $pattern") { node ->
            node.texts.any(pattern::matches)
        }

        fun description(description: String) = Selector("description \"$description\"") {
            description in it.contentDescriptions
        }

        fun description(resource: StringResource) = description(stringResource(resource))

        /**
         * The cover of [title] in a grid of covers, which names it only as a screen reader says it, never as text. Its
         * description holds the title and what its badges say as parts of their own.
         */
        fun cover(title: String) = description(title)

        fun tag(tag: String) = Selector("tag $tag") { it.testTag == tag }

        /** A button by its accessible name, which for a Compose button joins what it shows, such as "Personal, Active". */
        fun button(resource: StringResource): Selector {
            val name = stringResource(resource)
            return Selector("button \"$name\"") { it.role == AccessibleRole.PUSH_BUTTON && it.name == name }
        }

        /** A text field by its label, which Compose gives the field's node beside the text typed into it. */
        fun field(resource: StringResource): Selector {
            val label = stringResource(resource)
            return Selector("field \"$label\"") { node ->
                node.semantics?.getOrNull(SemanticsProperties.EditableText) != null && label in node.texts
            }
        }

        /** One of the navigation rail's or a screen's tabs. */
        fun tab(resource: StringResource): Selector {
            val name = stringResource(resource)
            return Selector("tab \"$name\"") { it.role == AccessibleRole.PAGE_TAB && it.name == name }
        }
    }
}
