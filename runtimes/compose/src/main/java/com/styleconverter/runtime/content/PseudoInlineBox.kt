package com.styleconverter.runtime.content

// Wave 58 (L9 U3): a `::before` / `::after` with `display: inline-block` and a
// px size, on one line with the element's text.
//
// The text bridges refuse such a bucket (a text run has no size or
// background), so css-cascade/scope-pseudo-element lost its red A and B boxes.
//
// THE SHAPE, and why it is exact: beside a text of ONE word both members of the
// line are atomic, and they stand side by side on the baseline (CSS 2.1 §9.4.2,
// §10.8.1). The box's own content is one word in the same font, at its top, so
// equal baselines are equal tops: the element becomes a flex row with
// `align-items: flex-start`. (`baseline` is centred on Android and wrapped flex
// items fill the line there, so neither is used.) A longer text can break inside
// itself, which a flex item cannot follow, and the baseline of an empty box is
// its bottom edge (§10.8.1): those stay with the text bridge, which refuses the
// bucket and names it.
// TODO: a line too narrow for the box and the word overflows here; CSS puts the
// second one on a new line. Done on the tree, because `text-align` and
// `direction` come from above. Twin: PseudoInlineBox.swift; the extractor keeps
// the word space for the same shape (tools/titan/generated-space.mjs).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object PseudoInlineBox {

    /** Inherited properties that place or shape a line in a way a flex row does not know. */
    private val LINE_SETTERS =
        setOf("TextAlign", "TextAlignLast", "TextIndent", "Direction", "WritingMode", "WhiteSpace", "LineHeight")

    /** The displays of an element whose content is lines of text. */
    private val LINE_HOSTS = setOf(null, "BLOCK", "INLINE_BLOCK", "FLOW_ROOT")

    /** All a claimed box may declare; the px sizes and the colour are checked by the claim. */
    private val BOX_DECLARATIONS =
        setOf("content", "display", "width", "height", "background", "background-color")

    private val ONE_WORD = Regex("\\S+")

    /** Does [component] leave the lines below it as they are by default? */
    fun keepsPlainLine(component: IRComponent): Boolean =
        component.properties.none { it.type in LINE_SETTERS }

    /** [host] as a row of its box and its word, or the same instance. */
    fun resolve(host: IRComponent): IRComponent {
        val pseudos = host.pseudos ?: return host
        val text = host._text ?: return host
        // One word, with the spaces the extractor kept beside the box.
        if (!Regex("\\s?\\S+\\s?").matches(text)) return host
        if (host.runs != null || !host.children.isNullOrEmpty()) return host
        val display = host.properties.lastOrNull { it.type == "Display" }
            ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() }
        if (display !in LINE_HOSTS) return host
        // One box: with two, the other bucket would need the same treatment or be lost.
        val role = listOf("before", "after").singleOrNull { pseudos[it] != null } ?: return host
        val claim = claim(pseudos[role] as? JsonObject, role, host.role) ?: return host
        val box = PseudoBoxFold.boxComponent(host, role, claim)
        // No-break spaces: a runtime may trim the ordinary ones off an item's edge.
        val word = com.styleconverter.runtime.typography.inline.TextRanges.taken(source = host, box = IRComponent(
            id = "${host.id}::text", name = "${host.name}::text",
            properties = emptyList(), _text = text.replace(' ', '\u00A0')))
        return host.copy(
            properties = host.properties.filter { it.type != "Display" } + listOf(
                IRProperty("Display", JsonPrimitive(if (display == "INLINE_BLOCK") "INLINE_FLEX" else "FLEX")),
                IRProperty("AlignItems", JsonPrimitive("FLEX_START"))),
            children = if (role == "before") listOf(box, word) else listOf(word, box),
            _text = null,
            pseudos = JsonObject(pseudos - role).takeIf { it.isNotEmpty() })
    }

    /** The box of a sized inline-block bucket, typed by the block bridge: as a
     *  flex item it is blockified anyway (css-flexbox-1 §4). */
    private fun claim(bucket: JsonObject?, role: String, hostRole: String?): PseudoGeneratedBox.Claim? {
        val decls = bucket?.get("properties") as? JsonObject ?: return null
        val display = (decls["display"] as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()
        if (display != "inline-block" || "width" !in decls || "height" !in decls) return null
        if (!BOX_DECLARATIONS.containsAll(decls.keys)) return null
        // One word of its own, see THE SHAPE.
        if (!ONE_WORD.matches((bucket["_text"] as? JsonPrimitive)?.contentOrNull.orEmpty())) return null
        val block = JsonObject(bucket + ("properties" to JsonObject(decls + ("display" to JsonPrimitive("block")))))
        return PseudoGeneratedBox.claim(block, role, hostRole)
    }
}
