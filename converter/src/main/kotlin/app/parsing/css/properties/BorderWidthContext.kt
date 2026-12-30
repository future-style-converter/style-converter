package app.parsing.css.properties

import app.irmodels.BorderWidthValue
import app.irmodels.BorderWidthValue.BorderWidthOriginal
import app.irmodels.IRLength
import app.irmodels.IRProperty
import app.irmodels.LineStyle
import app.irmodels.properties.borders.*
import app.irmodels.properties.typography.FontSize.FontSizeOriginal
import app.irmodels.properties.typography.FontSizeProperty

/**
 * Computes the border widths a single declaration cannot settle: `em` and `rem` lengths, `inherit`.
 *
 * The wire carries border widths as a plain pixel number that every runtime trusts
 * ([BorderWidthValue.pixels] is not nullable). A parser that sees one declaration has no font
 * size and no parent, so it wrote 0 for `1em` and 3 for `inherit` (WPT
 * CSS2/cascade/inherit-computed-002: no outer border, a 3px inner one, both should be 16px).
 * This context walks the component tree beside [WritingContext] and carries what is missing.
 *
 * Anything it cannot know stays exactly as the parser wrote it: an unknown font size
 * ([fontSizePx] null) is inherited as unknown, never guessed.
 *
 * @property fontSizePx the element's computed font size in px, null when not decidable here
 * @property widths the element's computed widths per physical side; only sides whose border is
 *   really drawn are listed (see [computedWidths])
 */
class BorderWidthContext private constructor(
    val fontSizePx: Double?,
    private val widths: Map<Side, BorderWidthValue>
) {
    /** The four physical sides. Logical sides need a writing mode and are not inherited here. */
    private enum class Side { TOP, RIGHT, BOTTOM, LEFT }

    /** One component's resolved properties plus the context its children resolve against. */
    data class Resolved(val properties: MutableList<IRProperty>, val context: BorderWidthContext)

    /**
     * Resolve [properties] (one component's base declarations, already parsed) with this
     * context as the PARENT's.
     *
     * @param sourceTag the element's tag: some tags have a font size of their own in the
     *   browser's default sheet, which must not be mistaken for the inherited one.
     */
    fun resolve(properties: List<IRProperty>, sourceTag: String?): Resolved {
        val ownFontPx = ownFontSize(properties, sourceTag)
        val out = properties.mapTo(ArrayList<IRProperty>(properties.size)) { resolveOne(it, ownFontPx) }
        return Resolved(out, BorderWidthContext(ownFontPx, computedWidths(out)))
    }

    /** css-fonts-4 §2.5: `em` and `%` in font-size count from the PARENT's computed size. */
    private fun ownFontSize(properties: List<IRProperty>, sourceTag: String?): Double? {
        // Last declaration wins, the rule every runtime extractor applies to this list.
        val declared = properties.lastOrNull { it is FontSizeProperty } as FontSizeProperty?
        if (declared == null) {
            // No author size: the parent's, unless the browser's sheet sets one for this tag.
            return if (sourceTag?.trim()?.lowercase() in UA_SIZED_TAGS) null else fontSizePx
        }
        declared.size.pixels?.let { return it }                     // absolute length or keyword
        val parent = fontSizePx ?: return null                      // relative to something unknown
        return when (val o = declared.size.original) {
            is FontSizeOriginal.Percentage -> parent * o.value / 100.0
            is FontSizeOriginal.Length -> when (o.length.originalUnit) {
                IRLength.LengthUnit.EM -> parent * o.length.originalValue
                IRLength.LengthUnit.PERCENT -> parent * o.length.originalValue / 100.0
                else -> null                                        // rem, vw, ch, …: not known here
            }
            // larger/smaller step a browser table; var()/calc() and CSS-wide words are open.
            else -> null
        }
    }

    /** Rewrite one property when it is a border width this context can settle. */
    private fun resolveOne(p: IRProperty, fontPx: Double?): IRProperty = when (p) {
        is BorderTopWidthProperty -> settle(p.width, Side.TOP, fontPx)?.let { BorderTopWidthProperty(it) } ?: p
        is BorderRightWidthProperty -> settle(p.width, Side.RIGHT, fontPx)?.let { BorderRightWidthProperty(it) } ?: p
        is BorderBottomWidthProperty -> settle(p.width, Side.BOTTOM, fontPx)?.let { BorderBottomWidthProperty(it) } ?: p
        is BorderLeftWidthProperty -> settle(p.width, Side.LEFT, fontPx)?.let { BorderLeftWidthProperty(it) } ?: p
        // Logical longhands: `em` needs no side, `inherit` would need the parent's writing mode.
        is BorderBlockStartWidthProperty -> settle(p.width, null, fontPx)?.let { BorderBlockStartWidthProperty(it) } ?: p
        is BorderBlockEndWidthProperty -> settle(p.width, null, fontPx)?.let { BorderBlockEndWidthProperty(it) } ?: p
        is BorderInlineStartWidthProperty -> settle(p.width, null, fontPx)?.let { BorderInlineStartWidthProperty(it) } ?: p
        is BorderInlineEndWidthProperty -> settle(p.width, null, fontPx)?.let { BorderInlineEndWidthProperty(it) } ?: p
        else -> p
    }

    /** The computed width, or null when the declaration already has its final value. */
    private fun settle(width: BorderWidthValue, side: Side?, fontPx: Double?): BorderWidthValue? =
        when (val o = width.original) {
            // css-values-4 §6.1.1: `em` is the element's OWN font size. The author's unit stays
            // on the wire beside the number, as it does for pt or cm.
            is BorderWidthOriginal.Length -> when (o.length.originalUnit) {
                IRLength.LengthUnit.EM -> fontPx?.let { width.copy(pixels = o.length.originalValue * it) }
                // `rem` counts from the ROOT element's font size, which is no component of its
                // own: the initial 16px, the same number both native runtimes use for `rem`.
                IRLength.LengthUnit.REM -> width.copy(pixels = o.length.originalValue * ROOT_FONT_PX)
                else -> null                                        // vw, ch, …: not known here
            }
            // css-cascade-4 §7.3.2: `inherit` takes the parent's COMPUTED value, so 1em on a 16px
            // parent stays 16px on a 32px child. `this` is the parent's context.
            // A math function is computed by the runtimes, which know every unit in it.
            is BorderWidthOriginal.Expression -> null
            is BorderWidthOriginal.Keyword ->
                if (o.keyword == "inherit" && side != null) widths[side]?.let { width.copy(pixels = it.pixels) }
                else null
        }

    companion object {
        /** The root element's font size: `medium`, the initial value. */
        private const val ROOT_FONT_PX = 16.0

        /** The document root: the initial `medium` font size (16px) and no border. */
        val ROOT = BorderWidthContext(ROOT_FONT_PX, emptyMap())

        /** Tags whose default sheet declares a font-size (HTML §15.3), plus the form controls. */
        private val UA_SIZED_TAGS: Set<String?> = setOf(
            "h1", "h2", "h3", "h4", "h5", "h6", "small", "big", "sub", "sup", "rt",
            // monospace elements switch the browser to its 13px fixed-font default
            "code", "kbd", "samp", "tt", "pre", "listing", "plaintext", "xmp",
            "button", "input", "textarea", "select", "option", "optgroup", "meter", "progress"
        )

        /**
         * The widths children can inherit. A side with no visible style has a used width of 0 and
         * browsers have disagreed on its computed one, so it is left out and an `inherit` below
         * it keeps the parser's value.
         */
        private fun computedWidths(properties: List<IRProperty>): Map<Side, BorderWidthValue> {
            val styles = HashMap<Side, LineStyle>()
            val found = HashMap<Side, BorderWidthValue>()
            for (p in properties) when (p) {                        // in order, so the last one wins
                is BorderTopStyleProperty -> styles[Side.TOP] = p.style
                is BorderRightStyleProperty -> styles[Side.RIGHT] = p.style
                is BorderBottomStyleProperty -> styles[Side.BOTTOM] = p.style
                is BorderLeftStyleProperty -> styles[Side.LEFT] = p.style
                is BorderTopWidthProperty -> found[Side.TOP] = p.width
                is BorderRightWidthProperty -> found[Side.RIGHT] = p.width
                is BorderBottomWidthProperty -> found[Side.BOTTOM] = p.width
                is BorderLeftWidthProperty -> found[Side.LEFT] = p.width
                else -> Unit                                        // not a physical border longhand
            }
            return found.filterKeys { side ->
                styles[side].let { it != null && it != LineStyle.NONE && it != LineStyle.HIDDEN }
            }
        }
    }
}
