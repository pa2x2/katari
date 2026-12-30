package app.katari.sync.server.web.page

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.server.account.AccountStorage
import app.katari.sync.server.account.AccountSummary
import app.katari.sync.server.file.FileTotals
import kotlinx.html.FlowContent
import kotlinx.html.div
import kotlinx.html.h2
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.svg
import java.util.Locale

/**
 * What [account]'s storage is made of, under its summary line: how much of its limit it uses, with [limitNote] beside
 * it, a bar split by part and a legend with each part's size. Absent while it holds nothing and has no limit, which
 * the summary line already says.
 */
internal fun FlowContent.storageCard(account: AccountSummary, storage: AccountStorage, limitNote: String? = null) {
    val parts = storage.parts()
    val limit = account.storageLimit
    if (limit == null && parts.all { it.bytes == 0L }) return
    div("card") {
        h2 { +"Storage" }
        limit?.let {
            p("sub used") { +listOfNotNull(usedOfLimitText(account.storedBytes, it), limitNote).joinToString(" · ") }
        }
        shareBar(parts, limit)
        div("legend") {
            for (part in parts) {
                span("swatch part-${part.colour}")
                span {
                    +part.name
                    part.count?.let { span("sub") { +" · $it" } }
                }
                span("num") { +byteSizeText(part.bytes) }
            }
        }
    }
}

/** How much of [limitBytes] is used, as one bar. */
internal fun FlowContent.usageBar(usedBytes: Long, limitBytes: Long) =
    shareBar(listOf(BarPart(usedBytes, colour = "used")), limitBytes)

/** [colour] names the part's colour class in the stylesheet. */
private open class BarPart(val bytes: Long, val colour: String)

/** [count] is null for a part whose count means nothing. */
private class StoragePart(val name: String, val count: String?, bytes: Long, colour: String) : BarPart(bytes, colour)

private fun AccountStorage.parts(): List<StoragePart> =
    listOf(StoragePart("Library and settings", null, recordBytes, "records")) +
        FileCategory.entries.map { category ->
            val totals = files[category] ?: FileTotals(files = 0, bytes = 0)
            val (name, count) = when (category) {
                FileCategory.COVER -> "Covers" to plural(totals.files, "cover")
                FileCategory.FONT -> "Fonts" to plural(totals.files, "font")
                FileCategory.SUBTITLE -> "Subtitles" to plural(totals.files, "subtitle")
                FileCategory.UPSCALER -> "Upscaling models" to plural(totals.files, "model")
                FileCategory.LOCAL_TITLE -> "Local source" to plural(localTitles, "title")
            }
            StoragePart(name, count, totals.bytes, category.name.lowercase())
        } +
        StoragePart("Backups", plural(backups.files, "backup"), backups.bytes, "backups")

/**
 * The parts that hold anything, side by side at their share of the whole, or of the [limit] with what is left of it
 * empty. Drawn in SVG because the pages' content policy refuses the inline styles HTML would size them with. The text
 * beside it says the same, so screen readers skip it.
 */
private fun FlowContent.shareBar(parts: List<BarPart>, limit: Long?) {
    val held = parts.filter { it.bytes > 0 }
    val total = maxOf(held.sumOf { it.bytes }, limit ?: 0).toDouble()
    // A part too small to see still gets a sliver, so every part the legend sizes shows in the bar.
    val shares = held.map { maxOf(it.bytes / total, MIN_SHARE) }
    // The slivers can push the parts of a nearly full bar past its end
    val scale = BAR_UNITS / maxOf(shares.sum(), 1.0)
    val starts = shares.runningFold(0.0) { start, share -> start + share * scale }
    svg("share") {
        attributes["viewBox"] = "0 0 $BAR_UNITS 1"
        attributes["preserveAspectRatio"] = "none"
        attributes["aria-hidden"] = "true"
        held.forEachIndexed { i, part ->
            shape(
                "rect",
                "class" to "part-${part.colour}",
                "x" to units(starts[i]),
                "width" to units(starts[i + 1] - starts[i]),
                "height" to "1",
            )
        }
        for (x in starts.subList(1, maxOf(held.size, 1))) {
            shape("line", "class" to "gap", "x1" to units(x), "x2" to units(x), "y1" to "0", "y2" to "1")
        }
    }
}

private fun units(value: Double) = String.format(Locale.ROOT, "%.2f", value)

private const val BAR_UNITS = 1000
private const val MIN_SHARE = 0.01
