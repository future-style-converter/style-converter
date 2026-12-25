package app.parsing.css.properties.shorthands

/**
 * The two-axis gap-decoration shorthands — CSS Gap Decorations Level 1:
 *
 *   rule-width / rule-style / rule-color  — "sets the column and the row
 *   longhand to the same value";
 *   rule                                  — the same for the whole
 *   `<width> || <style> || <color>` triple.
 *
 * Before this file the names were unknown to `CssPropertyValidator`, so the
 * declaration was removed before parsing and a container kept no rule at all: css-gaps/flex/flex-gap-decorations-019 painted
 * a red cross (its own background) on all three platforms where the browser
 * paints green rules over it. Every renderer already draws both families, so
 * nothing but this expansion was missing.
 */
object RuleComponentExpander {

    /**
     * One expander per component. [component] is the longhand's last word
     * (`width`, `style` or `color`).
     */
    fun of(component: String): ShorthandExpander = object : ShorthandExpander {
        // The value is handed to both longhands untouched: the longhand parsers
        // stay the single source of truth for what a width, a style or a colour
        // is, and a comma list (`<gap-rule-list>` form) becomes the same honest
        // GenericProperty it already becomes when written on the longhand.
        override fun expand(value: String): Map<String, String> = linkedMapOf(
            "column-rule-$component" to value.trim(),   // the main family, first as in the spec text
            "row-rule-$component" to value.trim()       // its row twin, always identical
        )
    }
}

/** `rule: <width> || <style> || <color>` on both axes at once. */
object BothAxesRuleExpander : ShorthandExpander {
    override fun expand(value: String): Map<String, String> =
        // The shared classifier runs once per axis. A value it cannot model (a
        // comma list, a bare var()) comes back under `rule` itself from both
        // calls, and the two equal maps merge into ONE honest generic entry.
        RuleShorthandExpansion.expand(value, prefix = "column-rule", selfName = "rule") +
            RuleShorthandExpansion.expand(value, prefix = "row-rule", selfName = "rule")
}
