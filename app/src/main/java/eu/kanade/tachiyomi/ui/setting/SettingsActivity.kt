package eu.kanade.tachiyomi.ui.setting

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import app.katari.entry.viewer.settings.navigation.ViewerSettingsNavigation
import app.katari.language.api.tag.LanguageTag
import app.katari.telemetry.NamedScreen
import app.katari.text.recognition.api.host.TextRecognitionSettingsNavigation
import app.katari.translation.api.host.TranslationSettingsNavigation
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.more.AppMigratingScreen
import eu.kanade.presentation.more.settings.screen.textrecognition.languages.TextRecognitionOverridePipelineScreen
import eu.kanade.presentation.more.settings.screen.textrules.BookTextRulesScreen
import eu.kanade.presentation.util.DefaultNavigatorScreenTransition
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.base.delegate.registerSecureScreen
import eu.kanade.tachiyomi.ui.base.migration.rememberAppMigrating
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferencesScreen
import eu.kanade.tachiyomi.util.view.setComposeContent

class SettingsActivity : BaseActivity(), NamedScreen {
    // Named after the screen it opens on, which the desktop app shows in its window's navigation
    override lateinit var shownScreenName: String
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerSecureScreen()

        enableEdgeToEdge()

        val screen = when (intent.action) {
            TranslationSettingsNavigation.ACTION_OPEN_SETTINGS ->
                SettingsScreen(SettingsScreen.Destination.Translation)
            TextRecognitionSettingsNavigation.ACTION_CHOOSE_PIPELINE -> {
                val language = intent.getStringExtra(TextRecognitionSettingsNavigation.EXTRA_LANGUAGE)
                    ?.let(LanguageTag::parse)
                if (language == null) {
                    finish()
                    return
                }
                TextRecognitionOverridePipelineScreen(language.value, storeOnConfirm = true)
            }
            ViewerSettingsNavigation.ACTION_OPEN_SETTINGS ->
                SettingsScreen(
                    destination = SettingsScreen.Destination.Readers,
                    viewerSettingsSurfaceId = intent.getStringExtra(
                        ViewerSettingsNavigation.EXTRA_SURFACE_ID,
                    ),
                    viewerSettingsHighlight = intent.getStringExtra(ViewerSettingsNavigation.EXTRA_HIGHLIGHT),
                )
            ViewerSettingsNavigation.ACTION_OPEN_BOOK_TEXT_RULES -> SettingsScreen(BookTextRulesScreen())
            ACTION_OPEN_SOURCE_SETTINGS -> SourcePreferencesScreen(intent.getLongExtra(EXTRA_SOURCE_ID, 0))
            else -> {
                finish()
                return
            }
        }
        shownScreenName = screen.javaClass.simpleName

        setComposeContent {
            if (rememberAppMigrating()) {
                AppMigratingScreen()
                return@setComposeContent
            }

            Navigator(screen = screen) { navigator ->
                DefaultNavigatorScreenTransition(navigator)
            }
        }
    }

    companion object {
        private const val ACTION_OPEN_SOURCE_SETTINGS = "app.katari.settings.action.OPEN_SOURCE_SETTINGS"
        private const val EXTRA_SOURCE_ID = "app.katari.settings.extra.SOURCE_ID"

        fun sourceSettingsIntent(context: Context, sourceId: Long): Intent =
            Intent(context, SettingsActivity::class.java)
                .setAction(ACTION_OPEN_SOURCE_SETTINGS)
                .putExtra(EXTRA_SOURCE_ID, sourceId)
    }
}
