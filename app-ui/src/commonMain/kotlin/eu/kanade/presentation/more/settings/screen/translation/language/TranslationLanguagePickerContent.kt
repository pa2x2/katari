package eu.kanade.presentation.more.settings.screen.translation.language

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarTitle
import app.katari.presentation.kit.navigation.Scaffold
import tachiyomi.core.common.preference.Preference

/** A page of languages, [languages], to pick one from. [setting] is the setting the pick changes, if any. */
@Composable
internal fun TranslationLanguagePickerContent(
    title: String,
    onBack: () -> Unit,
    setting: Preference<*>? = null,
    languages: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        topBar = {
            AppBar(
                titleContent = { AppBarTitle(title = title, setting = setting) },
                navigateUp = onBack,
            )
        },
    ) { contentPadding ->
        languages(Modifier.fillMaxSize().padding(contentPadding))
    }
}
