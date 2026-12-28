package app.parsing.css.properties.shorthands

/**
 * A shorthand sets every one of its longhands: those its value does not mention
 * go back to their initial value (css-cascade-5 §2.2, "omitted sub-properties are
 * set to their initial value"). The expanders write only what the value says, so a
 * longhand declared BEFORE the shorthand used to survive it:
 * `background-image: linear-gradient(red, red); background: green` stayed red.
 *
 * The earlier longhand is taken away instead of being written as its initial value:
 * for these properties, none of which is inherited, an absent property IS the initial
 * value on every runtime, and the wire of all other documents stays as it was. The
 * longhands of `list-style` are inherited: there the initial value is written ([INHERITED]).
 */
object ShorthandReset {
    private val BACKGROUND = listOf("color", "image", "position", "position-x", "position-y", "position-block",
        "position-inline", "size", "repeat", "repeat-x", "repeat-y", "attachment", "origin", "clip").map { "background-$it" }
    private val GRID_TEMPLATE = setOf("grid-template-rows", "grid-template-columns", "grid-template-areas")
    private val BORDER_IMAGE = listOf("source", "slice", "width", "outset", "repeat").map { "border-image-$it" }

    private val RESETS: Map<String, Set<String>> = mapOf(
        "background" to BACKGROUND.toSet(),
        "background-position" to BACKGROUND.filter { it.startsWith("background-position") }.toSet(),
        "grid-template" to GRID_TEMPLATE,
        "grid" to GRID_TEMPLATE + setOf("grid-auto-rows", "grid-auto-columns", "grid-auto-flow"),
        "mask" to listOf("image", "mode", "position", "position-x", "position-y", "size", "repeat", "origin", "clip", "composite")
            .map { "mask-$it" }.toSet(),
        // css-backgrounds-3 §3.4: `border` also resets `border-image`, which it cannot set.
        "border" to BORDER_IMAGE.toSet(),
        "border-image" to BORDER_IMAGE.toSet(),
        "animation" to listOf("name", "duration", "timing-function", "delay", "iteration-count", "direction", "fill-mode",
            "play-state", "timeline", "range-start", "range-end", "composition").map { "animation-$it" }.toSet(),
        "transition" to listOf("property", "duration", "timing-function", "delay", "behavior").map { "transition-$it" }.toSet(),
        "outline" to setOf("outline-color", "outline-style", "outline-width"),
        // css-text-decor-4 §2.5.
        "text-decoration" to setOf("text-decoration-line", "text-decoration-style", "text-decoration-color", "text-decoration-thickness"),
        "columns" to setOf("column-width", "column-count", "column-height", "column-wrap"),
    )

    /** css-lists-3, the `list-style` shorthand: what it resets, with the initial values. */
    private val INHERITED: Map<String, Map<String, String>> = mapOf(
        "list-style" to mapOf("list-style-type" to "disc", "list-style-position" to "outside", "list-style-image" to "none"),
    )

    /**
     * Takes away from [declared] what [shorthand] resets and [expanded] does not set. An expansion that gave
     * nothing (a value the expander could not read) resets nothing: the browser may well refuse it too.
     */
    fun apply(shorthand: String, expanded: Map<String, String>, declared: MutableMap<String, String>, index: MutableMap<String, Int>) {
        if (expanded.isEmpty()) return
        for ((longhand, initial) in INHERITED[shorthand].orEmpty()) {
            if (longhand in expanded || longhand !in declared) continue
            declared[longhand] = initial
            println("[CSS Parser] '$shorthand' sets the earlier '$longhand' to its initial value '$initial' (css-cascade-5 §2.2)")
        }
        for (longhand in RESETS[shorthand] ?: return) {
            if (longhand in expanded || declared.remove(longhand) == null) continue
            index.remove(longhand)
            println("[CSS Parser] '$shorthand' takes the earlier '$longhand' back to its initial value (css-cascade-5 §2.2)")
        }
    }
}
