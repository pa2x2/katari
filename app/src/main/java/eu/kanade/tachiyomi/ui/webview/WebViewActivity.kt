package eu.kanade.tachiyomi.ui.webview

import android.app.assist.AssistContent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.core.net.toUri
import app.katari.android.di.appGraph
import app.katari.presentation.kit.navigation.slideInOverPrevious
import app.katari.presentation.kit.navigation.slideOutToPrevious
import app.katari.telemetry.NamedScreen
import eu.kanade.presentation.webview.WebViewScreenContent
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.base.delegate.registerSecureScreen
import eu.kanade.tachiyomi.util.system.WebViewUtil
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.view.setComposeContent
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource

class WebViewActivity : BaseActivity(), NamedScreen {
    // The same screen the app's navigation shows when it opens a site in place
    override val shownScreenName: String get() = WebViewScreen::class.java.simpleName

    private var assistUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        slideInOverPrevious()
        super.onCreate(savedInstanceState)
        registerSecureScreen()

        if (!WebViewUtil.supportsWebView(this)) {
            toast(stringResource(MR.strings.information_webview_required), Toast.LENGTH_LONG)
            finish()
            return
        }

        val url = intent.extras?.getString(URL_KEY) ?: return
        assistUrl = url

        setComposeContent {
            WebViewScreenContent(
                browserView = appGraph.browserView,
                url = url,
                initialTitle = intent.extras?.getString(TITLE_KEY),
                // A missing source reads as 0, the local source, which has no site
                sourceId = intent.extras!!.getLong(SOURCE_KEY),
                headers = emptyMap(),
                onNavigateUp = ::finish,
                onUrlChange = { assistUrl = it },
            )
        }
    }

    override fun onProvideAssistContent(outContent: AssistContent) {
        super.onProvideAssistContent(outContent)
        assistUrl?.let { outContent.webUri = it.toUri() }
    }

    override fun finish() {
        super.finish()
        slideOutToPrevious()
    }

    companion object {
        private const val URL_KEY = "url_key"
        private const val SOURCE_KEY = "source_key"
        private const val TITLE_KEY = "title_key"

        fun newIntent(context: Context, url: String, sourceId: Long? = null, title: String? = null): Intent {
            return Intent(context, WebViewActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(URL_KEY, url)
                putExtra(SOURCE_KEY, sourceId)
                putExtra(TITLE_KEY, title)
            }
        }
    }
}
