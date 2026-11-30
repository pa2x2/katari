package app.katari.sync.protocol.link

/**
 * What a link code's QR code holds (D024, D027): the server's address and the code, which are all a new device needs,
 * and the account's name and where the code was shown, a linked device by its name or the account's web page, so the
 * new device can say whose account it is joining before it does. Typed codes carry only the code; the person types the
 * address beside it. A link without a server or a code is not one.
 */
data class LinkCodeLink(
    val server: String,
    val code: String,
    val accountName: String?,
    val fromDevice: String?,
    val fromWebPage: Boolean = false,
) {
    fun encode(): String = SyncLinks.encode(
        KIND,
        listOfNotNull(
            SERVER to server,
            CODE to code,
            accountName?.let { ACCOUNT to it },
            fromDevice?.let { FROM to it },
            (FROM_WEB_PAGE to SET).takeIf { fromWebPage },
        ),
    )

    companion object {
        fun parse(text: String): LinkCodeLink? {
            val parameters = SyncLinks.parameters(text, KIND) ?: return null
            return LinkCodeLink(
                server = parameters[SERVER]?.takeIf(String::isNotBlank) ?: return null,
                code = parameters[CODE]?.takeIf(String::isNotBlank) ?: return null,
                accountName = parameters[ACCOUNT]?.takeIf(String::isNotBlank),
                fromDevice = parameters[FROM]?.takeIf(String::isNotBlank),
                fromWebPage = parameters[FROM_WEB_PAGE] == SET,
            )
        }

        private const val KIND = "link"
        private const val SERVER = "server"
        private const val CODE = "code"
        private const val ACCOUNT = "account"
        private const val FROM = "from"
        private const val FROM_WEB_PAGE = "web"
        private const val SET = "1"
    }
}
