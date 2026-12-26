package app.parsing.css.properties

/**
 * `continue: collapse` discards everything after the clamp point (css-overflow-4 §5.1). With a
 * `max-height` of a whole number of `lh` the clamp point is that height exactly, so it is also
 * written as `overflow-y: clip`. Web and SwiftUI then show the first lines. KNOWN GAP: Compose
 * centres overfull text in the max-height box, so it still shows the middle lines (continue-001:
 * 2-4). Any other max-height could cut a line in half, so nothing is added there.
 */
object ContinueCollapseClip {
    private val WHOLE_LINES = Regex("""[1-9]\d*lh""")

    fun apply(declarations: Map<String, String>): Map<String, String> {
        if (declarations["continue"]?.trim()?.lowercase() != "collapse") return declarations
        val maxHeight = declarations["max-height"]?.trim()?.lowercase() ?: return declarations
        if (!WHOLE_LINES.matches(maxHeight)) return declarations
        // An author's own overflow other than the initial `visible` already decides what shows.
        val overflow = declarations["overflow-y"]?.trim()?.lowercase()
        if (overflow != null && overflow != "visible") return declarations
        return declarations + ("overflow-y" to "clip")
    }
}
