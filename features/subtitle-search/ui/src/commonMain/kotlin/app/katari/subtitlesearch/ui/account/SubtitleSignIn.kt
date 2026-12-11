package app.katari.subtitlesearch.ui.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.katari.subtitlesearch.api.account.SubtitleAccount
import app.katari.subtitlesearch.api.account.SubtitleSignInResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** A sign-in to [account] from a form: whether it is [working], and what the last attempt came to. */
class SubtitleSignIn internal constructor(val account: SubtitleAccount, private val scope: CoroutineScope) {
    var working by mutableStateOf(false)
        private set

    /** null before the first attempt. */
    var result by mutableStateOf<SubtitleSignInResult?>(null)
        private set

    fun signIn(username: String, password: String) {
        if (working) return
        working = true
        scope.launch {
            result = account.signIn(username, password)
            working = false
        }
    }

    fun signOut() {
        scope.launch { account.signOut() }
    }
}

@Composable
fun rememberSubtitleSignIn(account: SubtitleAccount): SubtitleSignIn {
    val scope = rememberCoroutineScope()
    return remember(account, scope) { SubtitleSignIn(account, scope) }
}
