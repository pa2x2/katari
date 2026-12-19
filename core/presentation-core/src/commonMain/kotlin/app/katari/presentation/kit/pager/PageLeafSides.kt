package app.katari.presentation.kit.pager

/**
 * Which sides of a page's leaf run on into the background beside them, as a comic scan's white margins run on into a
 * white background, so nothing shows where the leaf ends there.
 */
data class PageLeafSides(val left: Boolean, val top: Boolean, val right: Boolean, val bottom: Boolean) {
    companion object {
        val None = PageLeafSides(left = false, top = false, right = false, bottom = false)
    }
}
