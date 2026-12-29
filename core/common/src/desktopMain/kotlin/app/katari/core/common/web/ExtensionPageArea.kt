package app.katari.core.common.web

/** A part of an [ExtensionPage], in its CSS pixels from its window's top left corner; never empty. */
data class ExtensionPageArea(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)
