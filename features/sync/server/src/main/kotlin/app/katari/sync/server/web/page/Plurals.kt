package app.katari.sync.server.web.page

/** "1 device", "3 devices": a count with its unit, for units whose plural adds an s. */
internal fun plural(count: Long, unit: String): String = if (count == 1L) "1 $unit" else "$count ${unit}s"
