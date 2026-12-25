package app.parsing.css.properties

import app.irmodels.IRLength
import app.irmodels.IRProperty
import app.irmodels.MarginValue
import app.irmodels.properties.spacing.*

/**
 * `em` margins on the document BODY, computed to px.
 *
 * The body is drawn as the canvas, not as a box in the tree: the three runtimes read its margin before
 * any font size exists for it and accept px only (`bodyMarginLeafPx` on web, `canvasBodyMargin` on iOS,
 * `resolveComposedCanvasMargin` on Android). `body { margin-left: 5em }` therefore counted as 0 and the
 * whole picture stood 60 to 80px too far left (WPT css-pseudo/first-letter-exclude-*-marker).
 *
 * Only the body is rewritten. An `em` margin of any other element stays an `em` on the wire: the
 * runtimes resolve it themselves, against a font size that a state or media rule may still change.
 */
object BodyMarginEm {
    /** The extractor's marker for the component that aggregates the html/body rules. */
    private const val BODY_ROLE = "body-root"

    /**
     * @param role the component's `_role`; every other value returns [properties] unchanged.
     * @param fontPx the body's OWN computed font size (css-values-4 §6.1.1), null when it is not known
     *   here; the author's `em` then stays as it is instead of being guessed.
     */
    fun resolve(properties: MutableList<IRProperty>, role: String?, fontPx: Double?): MutableList<IRProperty> {
        if (role != BODY_ROLE || fontPx == null) return properties
        return properties.mapTo(ArrayList(properties.size)) { resolveOne(it, fontPx) }
    }

    /** One declaration: any margin longhand, physical or flow-relative; everything else as it is. */
    private fun resolveOne(p: IRProperty, fontPx: Double): IRProperty = when (p) {
        is MarginTopProperty -> settle(p.margin, fontPx)?.let { MarginTopProperty(it) } ?: p
        is MarginRightProperty -> settle(p.margin, fontPx)?.let { MarginRightProperty(it) } ?: p
        is MarginBottomProperty -> settle(p.margin, fontPx)?.let { MarginBottomProperty(it) } ?: p
        is MarginLeftProperty -> settle(p.margin, fontPx)?.let { MarginLeftProperty(it) } ?: p
        is MarginBlockStartProperty -> settle(p.margin, fontPx)?.let { MarginBlockStartProperty(it) } ?: p
        is MarginBlockEndProperty -> settle(p.margin, fontPx)?.let { MarginBlockEndProperty(it) } ?: p
        is MarginInlineStartProperty -> settle(p.margin, fontPx)?.let { MarginInlineStartProperty(it) } ?: p
        is MarginInlineEndProperty -> settle(p.margin, fontPx)?.let { MarginInlineEndProperty(it) } ?: p
        else -> p                                                   // not a margin
    }

    /** The px margin, or null when it is not an `em` length (`auto`, %, calc() and px keep their form). */
    private fun settle(margin: MarginValue, fontPx: Double): MarginValue? {
        val length = (margin as? MarginValue.Length)?.value ?: return null
        if (length.originalUnit != IRLength.LengthUnit.EM) return null
        // The author's `5em` stays beside the number, as it does for pt or cm.
        return MarginValue.Length(length.copy(pixels = length.originalValue * fontPx))
    }
}
