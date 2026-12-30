package eu.kanade.tachiyomi.animesource.model

/** An external subtitle or audio track. [ffmpegStreamArgs] are for the FFmpeg that Aniyomi downloads with. */
data class Track(
    val url: String,
    val lang: String,
    val ffmpegStreamArgs: List<Pair<String, String>> = emptyList(),
) {
    @Deprecated("Binary compatibility with extensions-lib 17 and older only", level = DeprecationLevel.HIDDEN)
    constructor(url: String, lang: String) : this(url, lang, emptyList())

    @Deprecated("Binary compatibility with extensions-lib 17 and older only", level = DeprecationLevel.HIDDEN)
    fun copy(url: String = this.url, lang: String = this.lang): Track = copy(
        url = url,
        lang = lang,
        ffmpegStreamArgs = ffmpegStreamArgs,
    )
}
