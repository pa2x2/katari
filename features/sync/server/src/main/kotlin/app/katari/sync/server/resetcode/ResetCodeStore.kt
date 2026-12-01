package app.katari.sync.server.resetcode

interface ResetCodeStore {
    /** Keeps [codeHash] as [accountId]'s reset code, in place of one it had. */
    fun replace(accountId: Long, codeHash: ByteArray, expiresAtMillis: Long)

    /** The account whose unexpired reset code [codeHash] is, if any. */
    fun accountOf(codeHash: ByteArray, nowMillis: Long): Long?

    fun delete(codeHash: ByteArray)

    fun deleteExpired(nowMillis: Long)
}
