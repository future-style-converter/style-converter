package com.styleconverter.runtime.content

// Wave 58 (lane L2, U5) — generated text beside other content.
//
// CSS 2.1 §12.1 puts a ::before / ::after INSIDE its element. The text folds of
// the renderer do that for an element that holds only text. Three shapes of
// css-display/display-contents-fieldset-002 were left:
//  - a `display: contents` element: it has no box, but its generated text stays
//    (css-display-3 §2.5). ContentsUnboxing kept the box to have something that
//    could carry the text, and drew its border;
//  - an ::after behind block children: painted right of a full-width box, one
//    letter per line and outside the page (the 117 px gap under a fieldset);
//  - a ::before AND an ::after in an element with a frame of its own: the
//    ::before stood left of the frame.
// Here the text becomes the element's own text, or an anonymous text child, and
// the bucket is dropped. Done on the whole tree, like PositionedPseudo.
// Twin: StyleEngine/content/ContentsPseudoText.swift.

import com.styleconverter.runtime.borders.FieldsetValues
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.layout.position.PositionExtractor
import com.styleconverter.runtime.layout.position.PositionType
import com.styleconverter.runtime.typography.inline.TextRanges
import kotlinx.serialization.json.JsonObject

internal object ContentsPseudoText {

    private val BLOCK_LEVEL = setOf("BLOCK", "FLOW_ROOT", "FLEX", "GRID", "TABLE", "LIST_ITEM")

    /** [root] with the generated text of the three shapes in its place; the same instance without any. */
    fun mounted(root: IRComponent): IRComponent {
        val children = root.children?.map(::mounted)
        val host = if (children == null || children.indices.all { children[it] === root.children!![it] }) root
        else root.copy(children = children)
        val pseudos = host.pseudos ?: return host
        // `meta.runs` names the content already; the root has its own path.
        if (host.runs != null || host.role == "body-root" || pseudos.isEmpty() || pseudos.keys.any { it != "before" && it != "after" }) return host
        if (host.selectors.isNotEmpty() || host.media.isNotEmpty()) return host
        // Every bucket must be plain text, or the order of the parts would change.
        val text = HashMap<String, String>()
        for ((role, bucket) in pseudos) text[role] = plainText(bucket as? JsonObject, role, host) ?: return host
        val boxless = ContentsUnboxing.isDisplayContents(host.properties)
        if (!(if (boxless) unpositioned(host) else fitsInBox(host, text))) return host
        val own = (text["before"] ?: "") + (host._text ?: "")
        val after = text["after"] ?: ""
        // Ranges of the element's own text stand behind the ::before now.
        val moved = TextRanges.moved(host, text["before"]?.length ?: 0)
        if (host.children.isNullOrEmpty()) return moved.copy(_text = own + after, pseudos = null)
        return moved.copy(
            _text = own.ifEmpty { null }, pseudos = null,
            children = if (after.isEmpty()) host.children else trailing(host.children, after, host),
        )
    }

    /** The text of a bucket without a box or a style of its own, else null. */
    private fun plainText(bucket: JsonObject?, role: String, host: IRComponent): String? {
        if (bucket == null || PseudoGeneratedBox.claim(bucket, role, host.role) != null) return null
        return PseudoTextBridge.inlineRun(bucket, host)?.takeIf { it.styling.isEmpty() }?.text
    }

    /** A positioned contents element keeps its box (ContentsUnboxing.isUnboxable). */
    private fun unpositioned(host: IRComponent): Boolean =
        PositionExtractor.extractPositionConfig(host.properties.map { it.type to it.data }).type == PositionType.STATIC

    /** The two shapes with a box; every other host stays with the renderer's folds. */
    private fun fitsInBox(host: IRComponent, text: Map<String, String>): Boolean {
        val children = host.children.orEmpty()
        // Text on one line with an inline child needs line layout, not a child.
        if (children.isNotEmpty()) return "after" in text && "before" !in text && children.all(::isBlockOrText)
        return text.size == 2 && host.properties.any { p ->
            p.type.startsWith("Border") && p.type.endsWith("Style") &&
                FieldsetValues.keyword(listOf(p), p.type) != "NONE"
        }
    }

    private fun isBlockOrText(c: IRComponent): Boolean = isBoxlessText(c) ||
        FieldsetValues.keyword(c.properties, "Display") in BLOCK_LEVEL

    /** A contents element that is nothing but text (its bucket is folded by now). */
    private fun isBoxlessText(c: IRComponent): Boolean =
        ContentsUnboxing.isUnboxable(c) && c.children.isNullOrEmpty() && !c._text.isNullOrEmpty()

    /** [children] with [after] behind the last one: on its line, or as a line of its own. */
    private fun trailing(children: List<IRComponent>, after: String, host: IRComponent): List<IRComponent> {
        val last = children.last()
        // One uniform run, so nothing the text would inherit may differ.
        if (isBoxlessText(last) && ContentsUnboxing.inheritableSubset(last.properties).isEmpty())
            return children.dropLast(1) + last.copy(_text = last._text + after)
        return children + IRComponent(id = "${host.id}::after", name = "${host.name}::after",
            properties = emptyList(), _text = after)
    }
}
