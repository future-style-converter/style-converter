package com.styleconverter.runtime.content

// Wave 57, lane L9 (U4, U6) - an element whose only content is generated
// `::before` text, and whose own text properties that text must show.
//
// WHY. ContentApplier paints a ::before as its own Text BESIDE the host, and
// that Text reads the ::before's declarations only. CSS 2.1 12.1 puts the box
// INSIDE the element, inheriting from it. Two shapes lose by it:
//  - a heading: the UA sheet makes an h3 bold and 1.17em (HTML 15.3.2), and
//    css-lists/counter-reset-increment-overflow-underflow (wave57-open) has
//    16px regular digits where Chrome paints 18.72px bold ones;
//  - an element that declares a font or a line height: css-counter-styles/
//    counter-style-at-rule/descriptor-suffix has `p { line-height: 150% }`, so
//    its generated lines are 24px apart, not 20.
// Making the text the element's own text gives it all of that.
//
// Wave 63: and an element with text of its own that is a box to see or stands somewhere: its counter stood outside of its
// margin, border and padding, and beside a sticky heading instead of on it.
//
// WHY NOT EVERY ELEMENT. For the others the wrapper's text already looks
// right, and 28 cells that pass today go through it; a fold there is a change
// of paint path with nothing to win. The iOS runtime folds every ::before
// (PseudoTextFold.swift), so this file has no Swift twin.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRLog
import kotlinx.serialization.json.JsonObject

internal object BeforeAsOwnText {

    /**
     * [component] with its `::before` text as its own text, or the same
     * instance when this fold does not apply. The caller has already ruled
     * out `meta.runs`, the root scope and an `::after`.
     */
    fun resolve(component: IRComponent, pseudos: JsonObject): IRComponent {
        // Only an element with text properties to lose; see the banner.
        val ownFace = component._tag?.lowercase() in HEADINGS ||
            component.properties.any { it.type in FACE_PROPERTIES }
        val hasText = !component._text.isNullOrEmpty()
        if (if (hasText) !isBox(component) else !ownFace) return component
        // With children the wrapper keeps today's order.
        if (!component.children.isNullOrEmpty()) return component
        // No ::before (a ::marker alone, say): nothing to fold.
        val before = pseudos["before"] as? JsonObject ?: return component
        // A generated box is PseudoBoxFold's, by the shared claim.
        if (PseudoGeneratedBox.claim(before, "before", component.role) != null) return component
        // The bridge decides whether a text run can express the bucket, and
        // names what it refuses.
        val run = PseudoTextBridge.inlineRun(before, component) ?: return component
        // A styled ::before keeps the wrapper: its em sizes resolve against
        // the element, which appending to the element's own list would lose.
        if (run.styling.isNotEmpty()) {
            PropertyTracker.markUnhandled("PseudoText::styled-before-as-own-text")
            IRLog.warn("BeforeAsOwnText", "a styled ::before is not folded into its element")
            return component
        }
        // `before` leaves the copy's pseudos so the wrapper cannot paint it a
        // second time; the map stays non-null because other gates read that.
        return com.styleconverter.runtime.typography.inline.TextRanges.moved(component, run.text.length)
            .copy(_text = run.text + component._text.orEmpty(), pseudos = JsonObject(pseudos - "before"))
    }

    /** Is [component] seen as a box, or does it stand somewhere of its own? The wrapper puts the ::before outside of all that. */
    private fun isBox(component: IRComponent): Boolean = component.properties.any { p -> BOX.any(p.type::startsWith) }

    private val BOX = listOf("Margin", "Padding", "Border", "Background", "Outline", "BoxShadow", "Position", "Width", "MinWidth", "MaxWidth",
        "Height", "MinHeight", "InlineSize", "BlockSize", "TextAlign", "Float", "Transform", "Opacity", "Filter")

    /** The heading tags: exactly the block tags with a UA font size. */
    private val HEADINGS = setOf("h1", "h2", "h3", "h4", "h5", "h6")

    /** The declarations that change how a line of the element's text looks.
     *  Visibility (wave 58, L25 U6): the ::before inherits it, and the wrapper
     *  painted the number of a hidden `<li>` (css-lists/
     *  counter-reset-reversed-display-none). */
    private val FACE_PROPERTIES =
        setOf("FontSize", "FontWeight", "FontStyle", "FontFamily", "LineHeight", "Visibility")
}
