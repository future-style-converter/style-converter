package app.parsing.css.properties.shorthands

// The ONE shared "is this colour syntax?" test (named / hex / rgb / hsl /
// every CSS Color 4-5 function), backed by ColorConversion's complete named
// table. It replaces the private 26-name list that used to misclassify
// `background: skyblue` as an image.
// A6#14 — clone consolidation: this expander used to carry private
//   `splitByTopLevelComma` (1 copy), byte-identical to TokenizationUtils.splitByTopLevelComma
//   — its 1 call site now calls the shared utility instead.
// One tokenizer rule, one body: a per-expander copy is exactly how the
// wave-47 border-shorthand defect (fix one, miss six) became possible.
import app.parsing.css.properties.primitiveParsers.TokenizationUtils
import app.parsing.css.properties.primitiveParsers.ColorSyntaxClassifier

/**
 * Expands the `background` shorthand property into its longhand equivalents.
 *
 * Supports:
 * - Simple colors: "red", "#fff", "rgb(...)", "hsl(...)"
 * - Gradients: "linear-gradient(...)", "radial-gradient(...)"
 * - Images: "url(...)"
 * - Multiple backgrounds separated by commas
 * - Combined values: "url(...) no-repeat center/cover"
 */
object BackgroundExpander : ShorthandExpander {

    private val repeatKeywords = setOf(
        "repeat", "repeat-x", "repeat-y", "no-repeat", "space", "round"
    )

    private val attachmentKeywords = setOf(
        "scroll", "fixed", "local"
    )

    private val positionKeywords = setOf(
        "top", "right", "bottom", "left", "center"
    )

    private val boxKeywords = setOf(
        "border-box", "padding-box", "content-box"
    )

    override fun expand(value: String): Map<String, String> {
        val trimmed = value.trim()

        // Handle global keywords
        if (trimmed in setOf("inherit", "initial", "unset", "revert")) {
            return mapOf(
                "background-color" to trimmed,
                "background-image" to trimmed,
                "background-position" to trimmed,
                "background-size" to trimmed,
                "background-repeat" to trimmed,
                "background-attachment" to trimmed,
                "background-origin" to trimmed,
                "background-clip" to trimmed
            )
        }

        // Handle "none"
        if (trimmed == "none") {
            return mapOf("background-image" to "none")
        }

        // Check if it's a simple color value. The classifier only looks at how a value STARTS
        // (`#…`, `rgb(…`), so it may be asked about the whole value only when that value is a
        // single component: `#CCC url(a.png) top left / 100% auto` starts like a colour and was
        // swallowed whole into one unparseable background-color (WPT background-334).
        if (isSingleComponent(trimmed) && isSimpleColor(trimmed)) {
            return mapOf("background-color" to trimmed)
        }

        // Check if it's ONLY a gradient or image (no other values like position/repeat)
        if (isPureGradientOrImage(trimmed)) {
            return mapOf("background-image" to trimmed)
        }

        // Parse complex background value
        return parseComplexBackground(trimmed)
    }

    /**
     * Single membership test for "is this token a colour?", shared by the
     * whole-value path in [expand] and the per-token path in
     * [parseSingleLayerBackground].
     *
     * Previously this consulted a private 26-name list, so every other CSS
     * named colour (`skyblue`, `rebeccapurple`, `gold`, …) fell through to
     * `background-image`, which is invalid CSS and painted nothing. It now
     * delegates to the one shared [ColorSyntaxClassifier], which reads
     * ColorConversion's complete named-colour table — the same table
     * ColorParser uses — so named / hex / rgb / hsl / CSS Color 4-5 function
     * notations all agree with the longhand parser.
     */
    private fun isSimpleColor(value: String): Boolean {
        // var() keeps its pre-existing precedence: unresolvable substitutions
        // stay on the background-image path (isGradientOrImage claims them),
        // so the wave-6 VarCalcPreservation contract is untouched. This guard
        // is background-specific, hence here rather than in the classifier.
        if (value.lowercase().contains("var(")) return false
        // Everything else goes through the shared syntactic classifier, which
        // returns false for the layout idents (repeat / cover / fixed / …)
        // that the other token roles in this expander claim.
        return ColorSyntaxClassifier.isColorValue(value)
    }

    /**
     * True when [value] is one top-level component: no second token beside it and no second
     * layer after a comma. Spaces and commas inside parentheses do not count, so
     * `rgb(0 0 0 / 50%)` and `color-mix(in srgb, red, blue)` are single components.
     */
    private fun isSingleComponent(value: String): Boolean =
        tokenize(value).size == 1 && TokenizationUtils.splitByTopLevelComma(value).size == 1

    private fun isGradientOrImage(value: String): Boolean {
        val lower = value.lowercase()
        return lower.startsWith("url(") ||
               // image() notation (wave-48 lane W5, css-images-4 §2.5) —
               // WPT css-image-fallbacks-and-annotations declares it through
               // the `background:` shorthand; without this membership the
               // whole declaration fell into the complex-background token
               // walk and the layer was lost.
               lower.startsWith("image(") ||
               lower.startsWith("linear-gradient(") ||
               lower.startsWith("radial-gradient(") ||
               lower.startsWith("conic-gradient(") ||
               lower.startsWith("repeating-linear-gradient(") ||
               lower.startsWith("repeating-radial-gradient(") ||
               lower.startsWith("repeating-conic-gradient(") ||
               lower.contains("var(")
    }

    /**
     * Check if value is ONLY a gradient or image with no additional tokens.
     * e.g., "url('image.png')" → true
     *       "url('image.png') no-repeat" → false
     *       "linear-gradient(red, blue)" → true
     *       "linear-gradient(red, blue), url('bg.png')" → false (multiple images)
     */
    private fun isPureGradientOrImage(value: String): Boolean {
        val lower = value.lowercase()

        // Check if it starts with a gradient or url
        if (!isGradientOrImage(value)) return false

        // Count parentheses to find where the function ends
        var depth = 0
        var i = 0
        for (char in lower) {
            when (char) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) {
                        // Check if there's anything after the closing parenthesis
                        val remaining = value.substring(i + 1).trim()
                        // Empty or only whitespace = pure image
                        return remaining.isEmpty()
                    }
                }
            }
            i++
        }

        return false // Unbalanced parentheses
    }

    private fun parseComplexBackground(value: String): Map<String, String> {
        val result = mutableMapOf<String, String>()

        // If it contains var(), keep the whole value as background-image
        if (value.contains("var(")) {
            result["background-image"] = value
            return result
        }

        // Split by top-level commas for multiple backgrounds
        val layers = TokenizationUtils.splitByTopLevelComma(value)

        if (layers.size > 1) {
            // Multiple backgrounds - extract just the images from each layer
            val images = mutableListOf<String>()
            val positions = mutableListOf<String>()
            val repeats = mutableListOf<String>()
            val sizes = mutableListOf<String>()

            // The lists are matched to the images by their place (css-backgrounds-3 §2.1), so a layer
            // that says nothing takes the initial value; without it `url(a) no-repeat, url(b)`
            // stopped the second image from repeating too. A position list stays as it is: every
            // runtime reads its first entry only.
            val parsed = layers.map { parseSingleLayerBackground(it) }
            val anyRepeat = parsed.any { "background-repeat" in it }
            val anySize = parsed.any { "background-size" in it }
            for (layerResult in parsed) {
                layerResult["background-image"]?.let { images.add(it) }
                layerResult["background-position"]?.let { positions.add(it) }
                if ("background-image" !in layerResult) continue          // the colour alone
                if (anyRepeat) repeats.add(layerResult["background-repeat"] ?: "repeat")
                if (anySize) sizes.add(layerResult["background-size"] ?: "auto")
            }

            if (images.isNotEmpty()) result["background-image"] = images.joinToString(", ")
            if (positions.isNotEmpty()) result["background-position"] = positions.joinToString(", ")
            if (repeats.isNotEmpty()) result["background-repeat"] = repeats.joinToString(", ")
            if (sizes.isNotEmpty()) result["background-size"] = sizes.joinToString(", ")
            // Only the last layer may hold a colour (§2.10); it lies under all images.
            parsed.last()["background-color"]?.let { result["background-color"] = it }

            return result
        }

        // Single background - delegate to single layer parser
        return parseSingleLayerBackground(value)
    }

    /**
     * Parse a single background layer (no commas).
     */
    private fun parseSingleLayerBackground(value: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val tokens = tokenize(value)

        var image: String? = null
        var position: String? = null
        var size: String? = null
        var repeat: String? = null
        var attachment: String? = null
        var origin: String? = null
        var clip: String? = null
        var color: String? = null

        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            val lower = token.lowercase()

            when {
                // Gradient or url
                isGradientOrImage(token) -> image = token

                // Repeat keywords
                lower in repeatKeywords -> {
                    repeat = if (repeat == null) token else "$repeat $token"
                }

                // Attachment
                lower in attachmentKeywords -> attachment = token

                // Box keywords (origin or clip)
                lower in boxKeywords -> {
                    if (origin == null) origin = token
                    else clip = token
                }

                // Position keywords or values
                lower in positionKeywords || isLengthOrPercent(token) -> {
                    val posTokens = mutableListOf(token)
                    // Collect position tokens
                    while (i + 1 < tokens.size &&
                           (tokens[i + 1].lowercase() in positionKeywords || isLengthOrPercent(tokens[i + 1]))) {
                        i++
                        posTokens.add(tokens[i])
                    }
                    // Check for size after /
                    if (i + 1 < tokens.size && tokens[i + 1] == "/") {
                        i++ // skip /
                        position = posTokens.joinToString(" ")
                        // Collect size tokens
                        val sizeTokens = mutableListOf<String>()
                        while (i + 1 < tokens.size &&
                               (tokens[i + 1].lowercase() in setOf("cover", "contain", "auto") ||
                                isLengthOrPercent(tokens[i + 1]))) {
                            i++
                            sizeTokens.add(tokens[i])
                        }
                        if (sizeTokens.isNotEmpty()) {
                            size = sizeTokens.joinToString(" ")
                        }
                    } else {
                        position = posTokens.joinToString(" ")
                    }
                }

                // Size keywords without position
                lower in setOf("cover", "contain", "auto") -> size = token

                // Color
                isSimpleColor(token) -> color = token
            }

            i++
        }

        // Build result map
        image?.let { result["background-image"] = it }
        position?.let { result["background-position"] = it }
        size?.let { result["background-size"] = it }
        repeat?.let { result["background-repeat"] = it }
        attachment?.let { result["background-attachment"] = it }
        origin?.let { result["background-origin"] = it }
        // css-backgrounds-3 §2.10: ONE box keyword in the shorthand sets origin AND clip;
        // only with two is the second the clip. The longhand background-origin, written
        // alone, never passes here and so leaves the clip alone.
        (clip ?: origin)?.let { result["background-clip"] = it }
        color?.let { result["background-color"] = it }

        // If nothing was parsed, treat the whole value as background-image
        if (result.isEmpty()) {
            result["background-image"] = value
        }

        return result
    }

    private fun isLengthOrPercent(token: String): Boolean {
        val lower = token.lowercase()
        return lower.matches(Regex("-?[\\d.]+(%|px|em|rem|vh|vw|vmin|vmax|ch|ex|cm|mm|in|pt|pc)?")) ||
               lower.startsWith("calc(") || lower.startsWith("var(")
    }

    private fun tokenize(value: String): List<String> {
        val tokens = mutableListOf<String>()
        var current = StringBuilder()
        var depth = 0

        for (char in value) {
            when {
                char == '(' -> {
                    depth++
                    current.append(char)
                }
                char == ')' -> {
                    depth--
                    current.append(char)
                }
                char == ' ' && depth == 0 -> {
                    if (current.isNotEmpty()) {
                        tokens.add(current.toString())
                        current = StringBuilder()
                    }
                }
                char == '/' && depth == 0 -> {
                    if (current.isNotEmpty()) {
                        tokens.add(current.toString())
                        current = StringBuilder()
                    }
                    tokens.add("/")
                }
                else -> current.append(char)
            }
        }

        if (current.isNotEmpty()) {
            tokens.add(current.toString())
        }

        return tokens
    }

}
