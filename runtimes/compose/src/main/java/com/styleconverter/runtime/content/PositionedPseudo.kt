package com.styleconverter.runtime.content

// The positioned half of the generated-box bridge (PseudoGeneratedBox.claim):
// a `::before` / `::after` with `position: absolute | fixed`.
// Twin: StyleEngine/content/PositionedPseudo.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal object PositionedPseudo {

    /** A raw declaration, trimmed and lower-cased. */
    private fun raw(decls: JsonObject, name: String): String? =
        (decls[name] as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()

    /** "ABSOLUTE" / "FIXED" for a box out of flow, null for any other position. */
    fun keyword(decls: JsonObject): String? =
        raw(decls, "position")?.takeIf { it == "absolute" || it == "fixed" }?.uppercase()

    /**
     * The display of an out-of-flow box that does not declare a block-level one:
     * CSS 2.1 §9.7 makes it `block`. Null leaves the ordinary rule in charge: no
     * position, a block-level value of its own, or `none` / `contents` (no box
     * at all, before-dynamic-display-none).
     */
    fun display(decls: JsonObject, position: String?): String? {
        if (position == null) return null
        return when (raw(decls, "display")) {
            // Undeclared, or inline-level: blockified.
            null, "inline", "inline-block", "block" -> "BLOCK"
            else -> null
        }
    }

    /** Is there a box at all? `content: normal | none` (or none declared)
     *  generates nothing (css-content-3 §2). */
    fun generates(decls: JsonObject): Boolean =
        raw(decls, "content") !in setOf(null, "none", "normal")

    /**
     * [root] with every positioned generated box as a real child, in CSS 2.1
     * §12.1 order. Done on the whole tree, before the renderer, because a box
     * whose containing block is the page is lifted by a walk over the tree
     * (CanvasRootHoist) that a box made during rendering would miss.
     *
     * @param plainLine no ancestor sets up its lines (PseudoInlineBox needs it).
     */
    fun mounted(root: IRComponent, plainLine: Boolean = true): IRComponent {
        val plain = plainLine && PseudoInlineBox.keepsPlainLine(root)
        val children = root.children?.map { mounted(it, plain) }
        // Untouched children keep the instance: render keys and frozen captures.
        val host = if (children == null || children.indices.all { children[it] === root.children!![it] }) root
        else root.copy(children = children)
        val bucket = host.pseudos ?: return host
        val pseudos = PseudoPercentages.resolved(host, bucket)
        val roles = listOf("before", "after").filter { role ->
            PseudoGeneratedBox.claim(pseudos[role] as? JsonObject, role, host.role)
                ?.properties?.any { it.type == "Position" } == true
        }
        if (roles.isEmpty()) return if (plain) PseudoInlineBox.resolve(host) else host
        val folded = PseudoBoxFold.resolve(host.copy(pseudos = JsonObject(pseudos.filterKeys { it in roles })))
        // The fold refuses a host with meta.runs (and says so): leave it whole.
        if (folded.children?.size == host.children?.size) return host
        // The bucket is used up, or the renderer's own fold would draw it again.
        return folded.copy(pseudos = JsonObject(pseudos - roles.toSet()).takeIf { it.isNotEmpty() })
    }

    /**
     * Does the box declare `inset` and a side of its own as well? The later of the two holds, and the
     * wire does not say which that is: its keys stand in the order of their FIRST appearance.
     */
    fun insetMeetsSide(decls: JsonObject): Boolean {
        val names = decls.keys.map { it.trim().lowercase() }
        return "inset" in names && names.any { it in setOf("top", "right", "bottom", "left") }
    }

    /** `inset: 0 10px` as the four sides, in the shorthand's own order (CSS 2.1 §8.3 fill-in rule);
     *  null when one of them is not in px (css-anchor-position/anchor-fixed-pos-descendant). */
    fun insets(value: String): List<IRProperty>? {
        val parts = value.trim().split(Regex("\\s+"))
        if (parts.size !in 1..4) return null
        val top = parts[0]
        val right = parts.getOrElse(1) { top }
        val sides = listOf("top" to top, "right" to right,
            "bottom" to parts.getOrElse(2) { top }, "left" to parts.getOrElse(3) { right })
        return sides.map { (name, side) -> inset(name, side) ?: return null }
    }

    /** `top: 10px` as the wire's `{"px": 10}`; null for any other unit. */
    fun inset(name: String, value: String): IRProperty? {
        val text = value.trim().lowercase()
        // A bare 0 is a legal length (css-values-4 §6).
        val px = if (text == "0") 0.0
        else text.takeIf { it.endsWith("px") }?.removeSuffix("px")?.toDoubleOrNull() ?: return null
        val type = name.trim().lowercase().replaceFirstChar { it.uppercase() }
        return IRProperty(type = type, data = buildJsonObject { put("px", px) })
    }
}
