package app.parsing.css.properties.primitiveParsers

/**
 * Finds the type of a CSS math function (css-values-4 §10.2, "Type Checking") without computing it.
 *
 * A property that takes a `<length>` takes `calc(1em + 2px)` too, but not `calc(2)` (a number) or
 * `calc(90deg)`. The converter cannot compute the first one (it needs a font size), yet it must know
 * that it IS a length before it writes `{"expr": …}` where a length stands. Everything this checker
 * does not understand has no type (null), and the caller keeps its earlier behaviour.
 */
object MathFunctionType {

    /**
     * @property dims exponent per dimension (`length` 1 for a length; empty for a number)
     * @property percent a `%` takes part, so the value needs a basis
     * @property open a `var()`, `env()` or `attr()` takes part: its type is only known at runtime
     */
    data class Type(val dims: Map<String, Int> = emptyMap(), val percent: Boolean = false, val open: Boolean = false) {
        /** True when the result can stand where a `<length>` (or, with `%`, a `<length-percentage>`) stands. */
        val isLength: Boolean get() = open || dims == LENGTH

        /** The two a shorthand has to tell apart from its names (`animation: spin calc(1s * 2)`); an open one is neither. */
        val isTime: Boolean get() = !open && dims == TIME
        val isNumber: Boolean get() = !open && dims.isEmpty()
    }

    private val LENGTH = mapOf("length" to 1)
    private val ANGLE = mapOf("angle" to 1)
    private val TIME = mapOf("time" to 1)
    private val NUMBER = Type()

    /** The functions that open a math function as a whole value (css-values-4 §10, css-values-5 `progress()`). */
    private val FUNCTIONS = setOf(
        "calc", "-webkit-calc", "min", "max", "clamp", "round", "mod", "rem", "abs", "sign", "hypot",
        "sin", "cos", "tan", "asin", "acos", "atan", "atan2", "pow", "sqrt", "log", "exp", "progress"
    )

    /** Functions whose own arguments are no calculation; their type is only known at runtime (css-values-5, css-anchor-position-1). */
    private val OPEN = setOf("var", "env", "attr", "anchor", "anchor-size", "sibling-index", "sibling-count", "random", "if")

    /**
     * May the expression [value] stand where a `<length-percentage>` does? A math function must give a
     * length: `calc(2)`, `calc(1s)`, `calc(1em+2px)` and `calc(1em)) 3px` are invalid, and the browser
     * drops such a declaration. A `var()`, `env()` or `attr()` as the head is only known at runtime.
     */
    fun fitsLength(value: String): Boolean {
        val head = value.trim().substringBefore('(').lowercase()
        return if (head in FUNCTIONS) of(value)?.isLength == true else true
    }

    /** True when [value] is ONE math function from its first to its last character. */
    fun isMathFunction(value: String): Boolean {
        val v = value.trim()
        val open = v.indexOf('(')
        return open > 0 && v.substring(0, open).lowercase() in FUNCTIONS &&
            TokenizationUtils.findMatchingCloseParen(v, open) == v.length - 1
    }

    /** The type of the math function [value], or null when it is none or does not type-check. */
    fun of(value: String): Type? {
        if (!isMathFunction(value)) return null
        val reader = Reader(value.trim())
        val type = reader.value() ?: return null
        return if (reader.atEnd()) type else null
    }

    /** §10.2: a sum, `min()`, `clamp()` … needs one type on all sides; `%` counts as the length beside it. */
    private fun same(types: List<Type?>): Type? {
        val known = types.map { it ?: return null }
        val shapes = known.filter { !it.open }.map { it.dims }.toSet()
        if (shapes.size > 1) return null
        return Type(shapes.firstOrNull().orEmpty(), known.any { it.percent }, known.any { it.open })
    }

    private fun product(a: Type, b: Type, sign: Int): Type {
        val dims = (a.dims.keys + b.dims.keys).associateWith { (a.dims[it] ?: 0) + sign * (b.dims[it] ?: 0) }
        return Type(dims.filterValues { it != 0 }, a.percent || b.percent, a.open || b.open)
    }

    /** What a function gives back for its (already typed) arguments; null when they do not fit. */
    private fun call(name: String, args: List<Type?>): Type? {
        val all = same(args)
        fun numberFrom(vararg dims: Map<String, Int>) = all?.takeIf { it.open || it.dims in dims }?.let { NUMBER }
        return when (name) {
            "calc", "-webkit-calc", "abs" -> all?.takeIf { args.size == 1 }
            "min", "max", "hypot" -> all
            "clamp" -> all?.takeIf { args.size == 3 }
            // Without a step only a number can be rounded (css-values-4 §10.3).
            "round" -> all?.takeIf { args.size == 2 || args.size == 1 && (it.open || it.dims.isEmpty()) }
            "mod", "rem" -> all?.takeIf { args.size == 2 }
            "sign" -> all?.takeIf { args.size == 1 }?.let { NUMBER }
            "progress" -> all?.takeIf { args.size == 3 }?.let { NUMBER }
            "sin", "cos", "tan" -> if (args.size == 1) numberFrom(emptyMap(), ANGLE) else null
            "asin", "acos", "atan" -> if (args.size == 1) numberFrom(emptyMap())?.let { Type(ANGLE) } else null
            "atan2" -> all?.takeIf { args.size == 2 }?.let { Type(ANGLE) }
            "pow" -> if (args.size == 2) numberFrom(emptyMap()) else null
            "sqrt", "exp" -> if (args.size == 1) numberFrom(emptyMap()) else null
            "log" -> if (args.size in 1..2) numberFrom(emptyMap()) else null
            else -> if (name in OPEN) Type(open = true) else null
        }
    }

    /** Recursive descent over the grammar of §10.1. */
    private class Reader(private val src: String) {
        private var i = 0

        fun atEnd(): Boolean { blanks(); return i >= src.length }

        /** `<calc-sum>`: §10.1 demands white space on BOTH sides of `+` and `-`. */
        private fun sum(): Type? {
            var acc = product() ?: return null
            while (true) {
                val before = i
                val spaced = blanks()
                val op = src.getOrNull(i)
                if (op != '+' && op != '-') { i = before; return acc }
                i++
                if (!spaced || !blanks()) return null
                acc = same(listOf(acc, product())) ?: return null
            }
        }

        /** `<calc-product>`. */
        private fun product(): Type? {
            var acc = value() ?: return null
            while (true) {
                val before = i
                blanks()
                val op = src.getOrNull(i)
                if (op != '*' && op != '/') { i = before; return acc }
                i++
                acc = product(acc, value() ?: return null, if (op == '*') 1 else -1)
            }
        }

        /** `<calc-value>`: a number with or without unit, a keyword, a function or a parenthesis. */
        fun value(): Type? {
            blanks()
            NUMERIC.matchAt(src, i)?.let { m -> i = m.range.last + 1; return unit(m.groupValues[2].lowercase()) }
            if (src.getOrNull(i) == '(') { i++; return sum().also { if (!close()) return null } }
            val name = NAME.matchAt(src, i)?.value ?: return null
            i += name.length
            val lower = name.lowercase()
            if (src.getOrNull(i) != '(') return if (lower in CONSTANTS) NUMBER else null
            if (lower in OPEN) {                                            // its arguments are no calculation
                i = TokenizationUtils.findMatchingCloseParen(src, i).takeIf { it > 0 }?.plus(1) ?: return null
                return call(lower, emptyList())
            }
            i++
            return call(lower, arguments(lower) ?: return null)
        }

        /** Comma-separated sums up to the closing parenthesis; `round()` may open with a strategy word. */
        private fun arguments(name: String): List<Type>? {
            val out = mutableListOf<Type>()
            var open = 0                                       // bounds of clamp() written as `none`
            while (true) {
                blanks()
                val word = NAME.matchAt(src, i)?.value?.lowercase()
                val skipped = (name == "round" && out.isEmpty() && word in STRATEGIES) || (name == "clamp" && word == "none")
                if (skipped) { i += word!!.length; if (name == "clamp") open++ } else out += sum() ?: return null
                blanks()
                when (src.getOrNull(i++)) {
                    ',' -> continue
                    // `clamp(none, 1em, 10px)`: the open bound has the type of the others.
                    ')' -> return if (out.isEmpty()) out else out + List(open) { out[0] }
                    else -> return null
                }
            }
        }

        private fun close(): Boolean { blanks(); return src.getOrNull(i++) == ')' }

        /** White space, and comments, which do not count as white space (css-syntax-3 §4.3.2). */
        private fun blanks(): Boolean {
            var spaced = false
            while (true) {
                if (src.getOrNull(i)?.isWhitespace() == true) { i++; spaced = true; continue }
                if (!src.startsWith("/*", i)) return spaced
                i = src.indexOf("*/", i + 2).let { if (it < 0) src.length else it + 2 }
            }
        }
    }

    /** The type of a number with the unit [u] (lowercase; empty for a plain number). */
    private fun unit(u: String): Type? = when (u) {
        "" -> NUMBER
        "%" -> Type(LENGTH, percent = true)
        "deg", "grad", "rad", "turn" -> Type(ANGLE)
        "s", "ms" -> Type(TIME)
        else -> if (LengthParser.isLengthUnit(u)) Type(LENGTH) else null
    }

    private val NUMERIC = """([+-]?(?:\d+(?:\.\d+)?|\.\d+)(?:e[+-]?\d+)?)(%|[a-z]+)?""".toRegex(RegexOption.IGNORE_CASE)
    private val NAME = """-?[a-z][a-z0-9-]*""".toRegex(RegexOption.IGNORE_CASE)
    private val CONSTANTS = setOf("e", "pi", "infinity", "-infinity", "nan")
    private val STRATEGIES = setOf("nearest", "up", "down", "to-zero")
}
