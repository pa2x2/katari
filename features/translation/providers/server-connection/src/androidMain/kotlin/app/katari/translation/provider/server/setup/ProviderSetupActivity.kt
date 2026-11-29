package app.katari.translation.provider.server.setup

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import app.katari.core.metro.metroGraph
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.telemetry.NamedScreen
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.ViewModelGraph

/** Android's shell around a provider's setup [screen]: the activity shows it alone and closes when the user is done. */
abstract class ProviderSetupActivity(private val screen: ProviderSetupScreen) : AppCompatActivity(), NamedScreen {
    // The desktop app shows the same screen in its window's navigation, which names it by its class
    override val shownScreenName: String get() = screen.javaClass.simpleName

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val viewModelFactory = metroGraph<ViewModelGraph>().metroViewModelFactory
        setContent {
            CompositionLocalProvider(LocalMetroViewModelFactory provides viewModelFactory) {
                KatariTheme {
                    screen.Alone(onClose = ::finish)
                }
            }
        }
    }
}
