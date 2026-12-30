package app.parsing.css.properties.primitiveParsers

/**
 * Finds the values that are worked out at runtime: the math functions of css-values-4 §10 and `var()`,
 * `env()`, `attr()`. The converter cannot turn them into a number, so a property keeps the author's text.
 *
 * Every property asks here, in any spelling (`CALC(`, `round(`, `-webkit-calc(`): one with a form of its
 * own for `calc()` has the same form for all of them. `minmax(` is no math function.
 */
object ExpressionDetector {

    private val SUBSTITUTED = """(?<![\w-])(?:var|env|attr)\(""".toRegex(RegexOption.IGNORE_CASE)

    private val QUOTED = """"[^"]*"|'[^']*'""".toRegex()

    /** Does an expression stand anywhere in [value] (`10px calc(1em + 2px)`)? */
    fun containsExpression(value: String): Boolean = value.containsMath() || SUBSTITUTED.containsMatchIn(value)

    /** The same for a value with shown text in it: `content: "min(1, 2)"` shows these letters. */
    fun containsExpressionOutsideQuotes(value: String): Boolean = containsExpression(value.replace(QUOTED, ""))

    /** Does [value] begin with an expression (`calc(100vh - 60px)`)? */
    fun startsWithExpression(value: String): Boolean {
        val head = value.trimStart()
        return head.startsWithMath() || SUBSTITUTED.matchesAt(head, 0)
    }

    /** Another name of [startsWithExpression]. */
    fun isExpression(value: String): Boolean = startsWithExpression(value)
}
