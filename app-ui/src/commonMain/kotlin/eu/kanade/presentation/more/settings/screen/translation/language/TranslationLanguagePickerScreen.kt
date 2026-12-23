package eu.kanade.presentation.more.settings.screen.translation.language

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.language.api.name.LanguageName
import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.language.TranslationDefaultTarget
import app.katari.translation.ui.picker.language.TranslationLanguagePickerList
import app.katari.translation.ui.picker.language.TranslationLanguageRole
import app.katari.translation.ui.picker.language.TranslationLanguageSupportPicker
import app.katari.translation.ui.picker.language.translationDefaultTargetOption
import app.katari.translation.ui.picker.language.translationLanguageOptions
import app.katari.translation.ui.session.TranslationLanguageSupportState
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.screen.rememberTranslationSettingsViewModel
import eu.kanade.presentation.more.settings.screen.translation.state.TranslationEngineChoice
import eu.kanade.presentation.more.settings.screen.translation.state.id
import eu.kanade.presentation.util.Screen
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import java.util.Locale

internal class TranslationLanguagePickerScreen(
    private val target: TranslationLanguagePickerTarget,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val hostActions = LocalAppUiGraph.current.translationHostActions
        val model = rememberTranslationSettingsViewModel()
        val preview by model.preview.collectAsState()
        val support by model.languageSupport.collectAsState()
        val engine = preview.engine

        when (target) {
            TranslationLanguagePickerTarget.PreviewSource -> TranslationLanguagePickerContent(
                title = stringResource(MR.strings.translation_choose_source_language),
                onBack = navigator::pop,
            ) { modifier ->
                TranslationLanguageSupportPicker(
                    state = support,
                    engine = engine.id,
                    role = TranslationLanguageRole.Source,
                    counterpart = preview.targetLanguage,
                    selected = preview.sourceLanguage,
                    onSelect = {
                        model.setSourceLanguage(it)
                        navigator.pop()
                    },
                    onRetry = model::retryLanguageSupport,
                    engineName = (engine as? TranslationEngineChoice.Here)?.engine?.engineName,
                    modifier = modifier,
                )
            }
            TranslationLanguagePickerTarget.Profile -> TranslationLanguagePickerContent(
                title = stringResource(MR.strings.translation_choose_target_language),
                setting = hostActions.defaultTargetLanguage,
                onBack = navigator::pop,
            ) { modifier ->
                fun choose(language: LanguageTag?) {
                    model.setTargetLanguage(language)
                    navigator.pop()
                }
                TranslationLanguagePickerList(
                    options = remember(support, engine) { targetOptions(support, engine.id) },
                    selected = preview.targetLanguage.takeUnless { preview.targetFollowsApp },
                    onSelect = ::choose,
                    modifier = modifier,
                    defaultOption = remember { appLanguage() }?.let { language ->
                        translationDefaultTargetOption(
                            target = TranslationDefaultTarget(language, followsAppLanguage = true),
                            selected = preview.targetFollowsApp,
                        )
                    },
                    onSelectDefault = { choose(null) },
                )
            }
        }
    }
}

internal enum class TranslationLanguagePickerTarget {
    PreviewSource,

    /** The language the whole profile translates into. */
    Profile,
}

/** What [engine] translates into, or every language while that isn't known, such as before one is chosen. */
private fun targetOptions(support: TranslationLanguageSupportState, engine: TranslationEngineId?): List<LanguageName> =
    (support as? TranslationLanguageSupportState.Available)
        ?.takeIf { it.engine == engine }
        ?.let { translationLanguageOptions(it.support, TranslationLanguageRole.Target, counterpart = null) }
        ?: translationLanguageOptions()

private fun appLanguage(): LanguageTag? = LanguageTag.parse(Locale.getDefault().toLanguageTag())
