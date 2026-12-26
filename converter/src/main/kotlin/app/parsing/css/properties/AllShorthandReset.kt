package app.parsing.css.properties

/**
 * `all: <css-wide keyword>` resets every declaration written before it in the
 * same block (css-cascade-4 §3.1 and §6.4). The runtimes apply that rule when
 * they style a component, but layout steps that read the raw property list
 * (margins, floats, widths) still saw the overridden values: css-cascade/
 * all-prop-001 kept `margin: 10em` and `width: .5em`. So the overridden
 * declarations never reach the wire. `All` itself stays: the runtimes need it
 * to cut inheritance.
 *
 * Not covered: `all: initial | unset` also makes the box `display: inline`. The
 * runtimes keep the tag's own display (a `<div>` stays a block). Stating it here
 * waits for Compose, whose inline host loses the text behind an inline child it
 * cannot fold into one paragraph.
 */
internal object AllShorthandReset {

    /** §3.1: the two properties `all` never touches. */
    private val EXEMPT = setOf("direction", "unicode-bidi")

    /** The values `all` accepts; any other declaration is invalid and resets nothing. */
    private val KEYWORDS = setOf("initial", "inherit", "unset", "revert", "revert-layer")

    /**
     * Remove from [longhands] what the `all` in it overrides. [order] holds the
     * index of the source declaration that last wrote each longhand: the map's
     * own order is not enough, a key written twice keeps its first place.
     */
    fun apply(longhands: MutableMap<String, String>, order: Map<String, Int>) {
        val all = longhands["all"] ?: return
        if (all.trim().lowercase() !in KEYWORDS) return
        val at = order.getValue("all")
        val overridden = longhands.keys.filter { it !in EXEMPT && order.getValue(it) < at }
        if (overridden.isEmpty()) return
        longhands.keys.removeAll(overridden.toSet())
        println("[CSS Parser] 'all: $all' overrides ${overridden.joinToString(", ")}")
    }
}
