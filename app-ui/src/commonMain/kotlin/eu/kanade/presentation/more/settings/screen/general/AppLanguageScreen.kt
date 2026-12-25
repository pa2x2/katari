package eu.kanade.presentation.more.settings.screen.general

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.language.api.name.languageName
import app.katari.language.api.name.languageNameOrder
import app.katari.language.api.tag.LanguageTag
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.util.Screen
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.i18n.platform.stringResource as platformStringResource

/**
 * The app's own language, from the languages it has strings in, or the system's. Where a pick only applies when the
 * app starts again, the app offers to restart.
 */
class AppLanguageScreen : Screen() {

    @Composable
    override fun Content() {
        val context = currentPlatformContext()
        val navigator = LocalNavigator.currentOrThrow
        val store = LocalAppUiGraph.current.appLocaleStore

        val langs = remember { getLangs(context) }
        var currentLanguage by remember { mutableStateOf(store.picked?.toLanguageTag() ?: "") }
        var askToRestart by rememberSaveable { mutableStateOf(false) }

        if (askToRestart) {
            ConfirmDialog(
                title = stringResource(MR.strings.restart_app_title),
                text = stringResource(MR.strings.restart_app_language),
                confirmLabel = stringResource(MR.strings.action_restart),
                onConfirm = {
                    askToRestart = false
                    store.restartToApply()
                },
                onDismissRequest = { askToRestart = false },
                dismissLabel = stringResource(MR.strings.action_later),
            )
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.pref_app_language),
                    navigateUp = navigator::pop,
                )
            },
        ) { contentPadding ->
            // The system default stands apart from the languages it can resolve to.
            val (systemDefault, languages) = langs.partition { it.langTag.isEmpty() }
            val onSelect: (String) -> Unit = { langTag ->
                if (langTag != currentLanguage) {
                    currentLanguage = langTag
                    store.set(langTag.ifEmpty { null })
                    if (!store.appliesAtOnce) askToRestart = true
                }
            }
            RowList(contentPadding = contentPadding) {
                rowGroupItems(systemDefault, key = Language::langTag) { LanguageRow(it, currentLanguage, onSelect) }
                item {
                    RowGroupNote(
                        text = stringResource(MR.strings.app_language_translated_share, AppTranslatedPercent),
                        showIcon = true,
                    )
                }
                rowGroupItems(languages, key = Language::langTag) { LanguageRow(it, currentLanguage, onSelect) }
            }
        }
    }

    @Composable
    private fun LanguageRow(language: Language, currentLanguage: String, onSelect: (String) -> Unit) {
        ChoiceRow(
            title = language.name,
            selected = currentLanguage == language.langTag,
            onClick = { onSelect(language.langTag) },
            subtitle = language.nativeName,
        )
    }

    private fun getLangs(context: PlatformContext): List<Language> = buildList {
        add(Language("", context.platformStringResource(MR.strings.label_default), null))
        // Picks keep the tag as the app's strings are filed under it ("in"), which parsing would modernise ("id").
        AppLocaleTags
            .mapNotNull { langTag -> LanguageTag.parse(langTag)?.let { langTag to it.languageName() } }
            .sortedWith(compareBy(languageNameOrder()) { (_, name) -> name })
            .forEach { (langTag, name) -> add(Language(langTag, name.name, name.nativeName)) }
    }

    private data class Language(
        val langTag: String,
        val name: String,
        val nativeName: String?,
    )
}
