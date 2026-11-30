package app.katari.sync.protocol.link

/**
 * What a reset code's QR code holds: the server's address and the code, so the app opens choosing a new password with
 * both filled in. The server's web page writes it and the app reads it; a link without either is not one.
 */
data class ResetLink(val server: String, val code: String) {
    fun encode(): String = SyncLinks.encode(KIND, listOf(SERVER to server, CODE to code))

    companion object {
        private const val KIND = "reset"
        private const val SERVER = "server"
        private const val CODE = "code"

        fun parse(text: String): ResetLink? {
            val parameters = SyncLinks.parameters(text, KIND) ?: return null
            return ResetLink(
                server = parameters[SERVER]?.takeIf(String::isNotBlank) ?: return null,
                code = parameters[CODE]?.takeIf(String::isNotBlank) ?: return null,
            )
        }
    }
}
