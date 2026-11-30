package app.katari.sync.server.web.route

import app.katari.sync.server.SyncServices
import app.katari.sync.server.http.browserAddress
import app.katari.sync.server.web.page.JOIN_PATH
import app.katari.sync.server.web.page.respondJoinPage
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** Where an invite link opens, for anyone who has one: no sign-in, and the code never reaches the server. */
internal fun Route.joinRoute(services: SyncServices) {
    get(JOIN_PATH) { call.respondJoinPage(call.browserAddress(services.config.trustedProxies)) }
}
