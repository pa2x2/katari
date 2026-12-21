package app.katari.entry.viewer.settings.tools

/**
 * Every tool of one viewer: where a profile that never arranged them sees them ([default], which holds each tool once)
 * and the ones that always stay in a bar ([barOnly]). A stored layout is written with the tools' enum names, and read
 * back so that a tool this build doesn't know is dropped and one added since the layout was saved shows at its default
 * place, next to the tool it follows there.
 */
class ViewerToolCatalogue<T : Enum<T>>(
    val default: ViewerToolLayout<T>,
    val barOnly: Set<T>,
) {
    private val tools: List<T> = ViewerToolPlace.entries.flatMap { default.tools(it) }

    init {
        require(tools.size == tools.toSet().size) { "A default tool layout holds each tool once" }
        require(barOnly.all { default.placeOf(it)?.isBar == true }) { "A bar-only tool starts in a bar" }
    }

    fun encode(layout: ViewerToolLayout<T>): String = buildString {
        ViewerToolPlace.entries.forEach { place ->
            append(place.name).append('=').append(layout.tools(place).joinToString(",") { it.name }).append(';')
        }
        append(NAMES_KEY).append('=').append(layout.showsNames)
    }

    fun decode(value: String): ViewerToolLayout<T> {
        val fields = value.split(';').mapNotNull { field ->
            field.split('=', limit = 2).takeIf { it.size == 2 }?.let { (key, list) -> key to list }
        }.toMap()
        val seen = mutableSetOf<T>()
        val stored = ViewerToolPlace.entries.associateWith { place ->
            fields[place.name].orEmpty().split(',').mapNotNull { name ->
                tools.firstOrNull { it.name == name }?.takeIf { seen.add(it) }
            }.toMutableList()
        }
        barOnly.forEach { tool ->
            val place = stored.entries.firstOrNull { tool in it.value }?.key
            if (place != null && !place.isBar) stored.getValue(place).remove(tool)
        }
        tools.filter { tool -> stored.values.none { tool in it } }.forEach { tool -> insertAtDefault(tool, stored) }
        return ViewerToolLayout(
            topBar = stored.getValue(ViewerToolPlace.TopBar),
            bottomRow = stored.getValue(ViewerToolPlace.BottomRow),
            menu = stored.getValue(ViewerToolPlace.Menu),
            notShown = stored.getValue(ViewerToolPlace.NotShown),
            showsNames = fields[NAMES_KEY]?.toBooleanStrictOrNull() ?: default.showsNames,
        )
    }

    private fun insertAtDefault(tool: T, stored: Map<ViewerToolPlace, MutableList<T>>) {
        val place = requireNotNull(default.placeOf(tool))
        val list = stored.getValue(place)
        val before = default.tools(place).takeWhile { it != tool }.lastOrNull { it in list }
        list.add(if (before == null) 0 else list.indexOf(before) + 1, tool)
    }

    private companion object {
        const val NAMES_KEY = "names"
    }
}
