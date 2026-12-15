package app.katari.enhancement.provider.ondevice.user

/**
 * What a player shader's `//!` directives say about it.
 *
 * @property hooks how many passes hook into the picture.
 * @property params whether it declares settings of its own.
 * @property compute whether a pass runs as a compute shader.
 * @property scale its largest fixed scale, as a pass sized `//!WIDTH HOOKED.w 2 *` names it; 1 when none does.
 */
internal class UserShaderDirectives(text: String) {
    val hooks: Int
    val params: Boolean
    val compute: Boolean
    val scale: Int

    init {
        val directives = text.lineSequence()
            .map(String::trim)
            .filter { it.startsWith(PREFIX) }
            .map { it.removePrefix(PREFIX).split(WHITESPACE, limit = 2) }
            .map { it[0] to it.getOrElse(1) { "" } }
            .toList()
        hooks = directives.count { it.first == "HOOK" }
        params = directives.any { it.first == "PARAM" }
        compute = directives.any { it.first == "COMPUTE" }
        scale = directives.filter { it.first == "WIDTH" }
            .mapNotNull { FACTOR.find(it.second)?.groupValues?.get(1)?.toFloatOrNull()?.toInt() }
            .maxOrNull()
            ?.coerceAtLeast(1)
            ?: 1
    }

    private companion object {
        const val PREFIX = "//!"
        val WHITESPACE = Regex("""\s+""")

        // mpv's sizes are reverse Polish: the texture's width, then the factor, then the product
        val FACTOR = Regex("""\.w\s+([0-9]+(?:\.[0-9]+)?)\s+\*""")
    }
}
