package app.katari.sync.server.web.page

import app.katari.sync.server.account.Account
import app.katari.sync.server.web.request.FormTokens
import app.katari.sync.server.web.request.WebVisitor
import kotlinx.html.FlowContent
import kotlinx.html.a
import kotlinx.html.b
import kotlinx.html.details
import kotlinx.html.div
import kotlinx.html.header
import kotlinx.html.img
import kotlinx.html.nav
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.summary

/** The part of the pages a page belongs to, which the header's tabs mark as the current one. */
internal enum class PageSection {
    Accounts,
    LocalSource,
    MyAccount,
}

/**
 * Above every page: the brand, and for someone signed in the tabs of the parts they can open and a menu under their
 * name that signs out. The menu is a `<details>`, so it opens without the script.
 */
internal fun FlowContent.pageHeader(visitor: WebVisitor?, section: PageSection?) {
    header("top") {
        a(href = "/", classes = "brand") {
            img(src = assetPath("logo.svg"), alt = "", classes = "logo")
            span("nm") { +"Katari sync" }
        }
        val account = visitor?.account ?: return@header
        nav("tabs") {
            attributes["aria-label"] = "Pages"
            if (account.isAdmin) tab("Accounts", "/", isCurrent = section == PageSection.Accounts)
            tab("Local source", LOCAL_SOURCE_PATH, isCurrent = section == PageSection.LocalSource)
            tab("My account", ACCOUNT_PATH, isCurrent = section == PageSection.MyAccount)
        }
        accountMenu(account, FormTokens.forSession(checkNotNull(visitor.sessionToken)))
    }
}

private fun FlowContent.tab(label: String, href: String, isCurrent: Boolean) {
    a(href = href, classes = "tab") {
        if (isCurrent) attributes["aria-current"] = "page"
        +label
    }
}

private fun FlowContent.accountMenu(account: Account, formToken: String) {
    details("menu-of account-menu") {
        summary("chip") {
            span("avatar") {
                attributes["aria-hidden"] = "true"
                +account.username.first().uppercase()
            }
            span("chip-name") { +account.username }
        }
        div("menu") {
            div("menu-head") {
                b { +account.username }
                p("sub") { +if (account.isAdmin) "Admin of this server" else "Account on this server" }
            }
            postForm(SIGN_OUT_PATH, formToken) { submitButton("Sign out", ButtonStyle.Text) }
        }
    }
}
