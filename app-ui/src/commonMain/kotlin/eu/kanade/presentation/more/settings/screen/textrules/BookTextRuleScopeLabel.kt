package eu.kanade.presentation.more.settings.screen.textrules

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.reader.settings.BookTextRuleScope
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.tachiyomi.source.visualName
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What a rule applies to, as its group in the list and its editor name it. */
@Composable
internal fun BookTextRuleScope.label(): String = when (this) {
    is BookTextRuleScope.Series -> title
    is BookTextRuleScope.Source -> {
        val source = LocalAppUiGraph.current.sourceManager.getDisplayInfo(sourceId)
        // The name saved with the rule stands in for a source this device has never had
        stringResource(MR.strings.book_text_rule_scope_source, if (source.hasKnownName) source.visualName() else name)
    }
}

/**
 * Which group a rule is listed in. A series is told apart by its source and URL alone, so rules saved under an older
 * title of the same series stay together.
 */
internal val BookTextRuleScope.groupKey: String
    get() = when (this) {
        is BookTextRuleScope.Series -> "series:$sourceId:$entryUrl"
        is BookTextRuleScope.Source -> "source:$sourceId"
    }
