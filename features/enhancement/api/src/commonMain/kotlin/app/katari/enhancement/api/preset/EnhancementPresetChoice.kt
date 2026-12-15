package app.katari.enhancement.api.preset

/**
 * Presets a provider offers as one choice, told apart by its [rows] (for instance a mode and a strength). Choosing it
 * picks [firstPick]; each preset of the group takes one option in every row.
 */
data class EnhancementPresetGroup(
    val id: String,
    val displayName: String,
    val description: String,
    val rows: List<EnhancementOptionRow>,
    val firstPick: EnhancementPresetId,
) {
    init {
        require(displayName.isNotBlank())
        require(description.isNotBlank())
        require(rows.isNotEmpty())
        require(rows.map { it.id }.distinct().size == rows.size)
    }
}

data class EnhancementOptionRow(
    val id: String,
    val label: String,
    val options: List<EnhancementOption>,
) {
    init {
        require(label.isNotBlank())
        require(options.isNotEmpty())
        require(options.map { it.id }.distinct().size == options.size)
    }
}

data class EnhancementOption(
    val id: String,
    val label: String,
    val description: String? = null,
) {
    init {
        require(label.isNotBlank())
        require(description == null || description.isNotBlank())
    }
}

/** Where a preset sits in its [group]: its option in each of the group's rows, in the rows' order. */
data class EnhancementPresetChoice(
    val group: EnhancementPresetGroup,
    val options: List<EnhancementOption>,
) {
    init {
        require(options.size == group.rows.size)
        require(group.rows.zip(options).all { (row, option) -> option in row.options })
    }

    fun option(row: EnhancementOptionRow): EnhancementOption = options[group.rows.indexOf(row)]
}

/** The preset of the same group as [this] that takes [option] in [row] and keeps its other options, when one exists. */
fun EnhancementPreset.withOption(
    row: EnhancementOptionRow,
    option: EnhancementOption,
    presets: List<EnhancementPreset>,
): EnhancementPreset? {
    val choice = choice ?: return null
    val wanted = choice.group.rows.map { if (it == row) option else choice.option(it) }
    return presets.firstOrNull { other ->
        other.provider == provider && other.choice?.group?.id == choice.group.id && other.choice.options == wanted
    }
}
