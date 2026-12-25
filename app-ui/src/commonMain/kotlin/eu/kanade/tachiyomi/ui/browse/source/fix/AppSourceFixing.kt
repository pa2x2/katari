package eu.kanade.tachiyomi.ui.browse.source.fix

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.source.rememberSourcePageReturn
import app.katari.entry.ui.source.SourceFixing
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferencesDestination
import eu.kanade.tachiyomi.ui.webview.WebViewDestination
import tachiyomi.domain.source.service.SourceFix

/**
 * Signs in on the web view, and shows the settings a source named in a sheet over the screen, or all of its settings
 * when it named none the sheet can show. Pages are pushed where the app's own navigation shows the screen, and opened
 * over a reader or player otherwise.
 */
internal class AppSourceFixing(
    private val webView: WebViewDestination,
    private val settings: SourcePreferencesDestination,
) : SourceFixing {
    @Composable
    override fun rememberOpener(onFixed: () -> Unit): (SourceFix) -> Unit {
        val context = currentPlatformContext()
        val navigator = LocalNavigator.current
        val currentOnFixed by rememberUpdatedState(onFixed)
        val startVisit = rememberSourcePageReturn(onFixed)
        var inSheet by rememberSaveable(stateSaver = SettingsFixSaver) { mutableStateOf(null) }

        val openSettings: (Long) -> Unit = remember(context, navigator, startVisit) {
            { sourceId ->
                startVisit()
                navigator?.push(settings.screen(sourceId)) ?: settings.open(context, sourceId)
            }
        }
        inSheet?.let { fix ->
            SourceSettingsSheet(
                fix = fix,
                onDismissRequest = { inSheet = null },
                onOpenAll = {
                    inSheet = null
                    openSettings(fix.sourceId)
                },
                onSaved = {
                    inSheet = null
                    currentOnFixed()
                },
            )
        }
        return remember(context, navigator, startVisit, openSettings) {
            { fix ->
                when (fix) {
                    is SourceFix.SignIn -> {
                        startVisit()
                        navigator?.push(webView.screen(fix.url, fix.sourceName, fix.sourceId, headers = emptyMap()))
                            ?: webView.open(context, fix.url, fix.sourceName, fix.sourceId)
                    }
                    is SourceFix.Settings ->
                        if (fix.preferenceKeys.isEmpty()) openSettings(fix.sourceId) else inSheet = fix
                }
            }
        }
    }
}

private val SettingsFixSaver: Saver<SourceFix.Settings?, Any> = listSaver(
    save = { fix -> fix?.let { listOf(it.sourceId, it.message) + it.preferenceKeys }.orEmpty() },
    restore = { saved ->
        SourceFix.Settings(
            sourceId = saved[0] as Long,
            message = saved[1] as String?,
            preferenceKeys = saved.drop(2).map { it as String },
        )
    },
)
