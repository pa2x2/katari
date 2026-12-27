package app.katari.sync.server.web.page

import app.katari.sync.server.account.AccountSummary
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.div
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.p
import kotlinx.html.span
import java.math.BigDecimal

internal const val STORAGE_LIMIT_FORM = "storage-limit"
internal const val STORAGE_LIMIT_FIELD = "limit"

/** The most [account] can store, in GB as the page shows sizes; empty for no limit. */
internal fun FlowContent.storageLimitForm(account: AccountSummary, formToken: String, failed: FailedForm?) {
    val error = failed?.takeIf { it.id == STORAGE_LIMIT_FORM }?.error
    postForm(managedAccountActionPath(account.id, ManagedAccountAction.LimitStorage), formToken, "amount-form") {
        div("amount") {
            input(InputType.number, name = STORAGE_LIMIT_FIELD, classes = "in") {
                id = STORAGE_LIMIT_FORM
                attributes["aria-label"] = "Storage limit in GB"
                attributes["min"] = "0"
                attributes["max"] = MAX_GIGABYTES.toString()
                attributes["step"] = "any"
                placeholder = "No limit"
                account.storageLimit?.let { value = gigabytes(it) }
                if (error != null) {
                    attributes["aria-invalid"] = "true"
                    attributes["aria-describedby"] = "$STORAGE_LIMIT_FORM-note"
                    autoFocus = true
                }
            }
            span("unit") { +"GB" }
        }
        submitButton("Save", ButtonStyle.Outlined, accessibleLabel = "Save the storage limit")
        error?.let {
            p("field-error") {
                id = "$STORAGE_LIMIT_FORM-note"
                +it.message
            }
        }
    }
}

/** What the form was sent with: bytes, null for no limit, or a failure for anything that isn't a size. */
internal fun parseStorageLimit(text: String): Result<Long?> = runCatching {
    if (text.isBlank()) return@runCatching null
    val gigabytes = text.trim().toBigDecimal()
    require(gigabytes.signum() >= 0 && gigabytes <= MAX_GIGABYTES.toBigDecimal())
    (gigabytes * BYTES_PER_GIGABYTE).toLong()
}

private fun gigabytes(bytes: Long): String =
    bytes.toBigDecimal().divide(BYTES_PER_GIGABYTE).stripTrailingZeros().toPlainString()

private const val MAX_GIGABYTES = 1_000_000
private val BYTES_PER_GIGABYTE = BigDecimal(1_000_000_000)
