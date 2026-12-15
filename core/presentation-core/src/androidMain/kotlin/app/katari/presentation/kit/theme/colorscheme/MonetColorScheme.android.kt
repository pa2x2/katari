package app.katari.presentation.kit.theme.colorscheme

import android.content.Context
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberMonetColorScheme(): () -> BaseColorScheme {
    val context = LocalContext.current
    return remember(context) { { MonetColorScheme(context) } }
}

private class MonetColorScheme(context: Context) : BaseColorScheme() {
    override val lightScheme = dynamicLightColorScheme(context)
    override val darkScheme = dynamicDarkColorScheme(context)
}
