package app.katari.enhancement.provider.ondevice.user

/**
 * What a player shader's `//!` directives say about it. Each pass is a run of directives and the code after them.
 *
 * @property hooks how many passes hook into the picture.
 * @property params whether it declares settings of its own.
 * @property compute whether a pass runs as a compute shader.
 * @property passTextures the most textures one pass reads.
 * @property scale its largest fixed scale, as a pass sized `//!WIDTH HOOKED.w 2 *` names it; 1 when none does.
 */
internal class UserShaderDirectives(text: String) {
    val hooks: Int
    val params: Boolean
    val compute: Boolean
    val passTextures: Int
    val scale: Int

    init {
        val passes = passes(text)
        val directives = passes.flatten()
        hooks = directives.count { it.first == "HOOK" }
        params = directives.any { it.first == "PARAM" }
        compute = directives.any { it.first == "COMPUTE" }
        passTextures = passes.maxOfOrNull { pass -> pass.count { it.first == "BIND" } } ?: 0
        scale = directives.filter { it.first == "WIDTH" }
            .mapNotNull { FACTOR.find(it.second)?.groupValues?.get(1)?.toFloatOrNull()?.toInt() }
            .maxOrNull()
            ?.coerceAtLeast(1)
            ?: 1
    }

    private fun passes(text: String): List<List<Pair<String, String>>> {
        val passes = mutableListOf<MutableList<Pair<String, String>>>()
        var inCode = true
        text.lineSequence().map(String::trim).forEach { line ->
            when {
                line.startsWith(PREFIX) -> {
                    if (inCode) passes += mutableListOf<Pair<String, String>>()
                    inCode = false
                    val (name, value) = line.removePrefix(PREFIX).split(WHITESPACE, limit = 2).let {
                        it[0] to it.getOrElse(1) { "" }
                    }
                    passes.last() += name to value
                }
                line.isEmpty() || line.startsWith(COMMENT) -> Unit
                else -> inCode = true
            }
        }
        return passes
    }

    private companion object {
        const val PREFIX = "//!"
        const val COMMENT = "//"
        val WHITESPACE = Regex("""\s+""")

        // mpv's sizes are reverse Polish: the texture's width, then the factor, then the product
        val FACTOR = Regex("""\.w\s+([0-9]+(?:\.[0-9]+)?)\s+\*""")
    }
}
