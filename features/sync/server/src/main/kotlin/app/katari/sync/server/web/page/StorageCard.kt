package app.katari.sync.server.web.page

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.server.account.AccountStorage
import kotlinx.html.FlowContent
import kotlinx.html.div
import kotlinx.html.h2
import kotlinx.html.span
import kotlinx.html.svg
import java.util.Locale

/**
 * What an account's storage is made of, under its summary line: a bar split by part and a legend with each part's
 * size. Absent while it holds nothing, which the summary line already says.
 */
internal fun FlowContent.storageCard(storage: AccountStorage) {
    val parts = storage.parts()
    if (parts.all { it.bytes == 0L }) return
    div("card") {
        h2 { +"Storage" }
        shareBar(parts)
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

/** [colour] names the part's colour class in the stylesheet. [count] is null for a part whose count means nothing. */
private class StoragePart(val name: String, val count: String?, val bytes: Long, val colour: String)

private fun AccountStorage.parts(): List<StoragePart> =
    listOf(StoragePart("Library and settings", null, recordBytes, "records")) +
        FileCategory.entries.map { category ->
            val (name, unit) = when (category) {
                FileCategory.COVER -> "Covers" to "cover"
                FileCategory.FONT -> "Fonts" to "font"
                FileCategory.SUBTITLE -> "Subtitles" to "subtitle"
                FileCategory.UPSCALER -> "Upscaling models" to "model file"
            }
            val totals = files[category]
            StoragePart(name, plural(totals?.files ?: 0, unit), totals?.bytes ?: 0, category.name.lowercase())
        } +
        StoragePart("Backups", plural(backups.files, "backup"), backups.bytes, "backups")

/**
 * The parts that hold anything, side by side at their share of the whole. Drawn in SVG because the pages' content
 * policy refuses the inline styles HTML would size them with. The legend says the same, so screen readers skip it.
 */
private fun FlowContent.shareBar(parts: List<StoragePart>) {
    val held = parts.filter { it.bytes > 0 }
    val total = held.sumOf { it.bytes }.toDouble()
    // A part too small to see still gets a sliver, so every part the legend sizes shows in the bar.
    val shares = held.map { maxOf(it.bytes / total, MIN_SHARE) }
    val scale = BAR_UNITS / shares.sum()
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
        for (x in starts.subList(1, held.size)) {
            shape("line", "class" to "gap", "x1" to units(x), "x2" to units(x), "y1" to "0", "y2" to "1")
        }
    }
}

private fun units(value: Double) = String.format(Locale.ROOT, "%.2f", value)

private const val BAR_UNITS = 1000
private const val MIN_SHARE = 0.01
