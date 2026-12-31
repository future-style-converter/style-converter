package com.styleconverter.runtime.content

// The positioned half of the generated-box bridge (PseudoGeneratedBox.claim):
// a `::before` / `::after` with `position: absolute | fixed`.
// Twin: StyleEngine/content/PositionedPseudo.swift.

import com.styleconverter.runtime.core.ir.AnonymousLine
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
    fun mounted(root: IRComponent, plainLine: Boolean = true): IRComponent = mounted(root, plainLine, null, null)

    /** [ground]: the opaque ground round [root] that no stacking context lies on (PseudoUnderGround). */
    private fun mounted(root: IRComponent, plainLine: Boolean, parent: IRComponent?, ground: PseudoUnderGround.Room?): IRComponent {
        val plain = plainLine && PseudoInlineBox.keepsPlainLine(root)
        val over = PseudoUnderGround.over(root, parent, ground)
        val children = root.children?.let { all -> PseudoUnderGround.inside(root, over).let { room -> all.map { mounted(it, plain, root, room) } } }
        // Untouched children keep the instance: render keys and frozen captures.
        val host = if (children == null || children.indices.all { children[it] === root.children!![it] }) root
        else root.copy(children = children)
        val bucket = host.pseudos ?: return host
        val given = PseudoPercentages.resolved(host, bucket)
        val hidden = if (over == null) emptySet() else setOf("before", "after").filterTo(HashSet()) { role ->
            PseudoGeneratedBox.claim(given[role] as? JsonObject, role, host.role)?.let { PseudoUnderGround.hides(it, over) } == true }
        if (hidden.isNotEmpty()) return mounted(host.copy(pseudos = JsonObject(given - hidden).takeIf { it.isNotEmpty() }), plainLine, parent, ground)
        val pseudos = given
        val roles = listOf("before", "after").filter { role ->
            PseudoGeneratedBox.claim(pseudos[role] as? JsonObject, role, host.role)
                ?.properties?.any { it.type == "Position" } == true
        }
        if (roles.isEmpty()) return if (plain) PseudoInlineBox.resolve(host) else host
        // Wave 60: beside a sentence of runs, which goes into the anonymous block it is anyway (CSS 2.1 §9.2.1.1).
        if (!host.runs.isNullOrEmpty()) (besideLine(host, pseudos, roles) ?: besideRuns(host, pseudos, roles))?.let { return it }
        // Wave 62: a box behind the text without a `top` stands on its last line, where the words end.
        if (host.runs == null && host.children.isNullOrEmpty() && !host._text.isNullOrBlank() && host.textStyles.isNullOrEmpty() &&
            host.markerText == null && "after" in roles) onTheLine(host, pseudos, roles)?.let { return it }
        // Wave 60, round 3: a box before the text without a `top` stands where the text starts (CSS 2.1 §10.6.4).
        if (host.runs == null && host.children.isNullOrEmpty() && !host._text.isNullOrBlank() && "before" in roles && host.markerText == null &&
            AnonymousLine.display(host).let { it == null || it == "BLOCK" || it == "LIST_ITEM" }) {
            val claim = PseudoGeneratedBox.claim(pseudos["before"] as? JsonObject, "before", host.role)
            if (claim != null && claim.properties.none { it.type == "Top" || it.type == "Bottom" }) {
                val line = com.styleconverter.runtime.typography.inline.TextRanges.taken(source = host, box = AnonymousLine.line(host, null, host._text, null, host.lang))
                fun box(role: String) = PseudoGeneratedBox.claim(pseudos[role] as? JsonObject, role, host.role)?.takeIf { role in roles }?.let { PseudoBoxFold.boxComponent(host, role, it) }
                return host.copy(_text = null, textStyles = null, children = listOfNotNull(box("before"), line, box("after")),
                    pseudos = JsonObject(pseudos - roles.toSet()).takeIf { it.isNotEmpty() })
            }
        }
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

    /** `inset: 0 10px` as the four sides, in the shorthand's own order (CSS 2.1 §8.3 fill-in rule); `auto`, the
     *  initial value, declares nothing (`inset: auto 0 0`, a strip along the bottom). Null when one of them is
     *  neither, nor in px (css-anchor-position/anchor-fixed-pos-descendant). */
    fun insets(value: String): List<IRProperty>? {
        val parts = value.trim().split(Regex("\\s+"))
        if (parts.size !in 1..4) return null
        val top = parts[0]
        val right = parts.getOrElse(1) { top }
        val sides = listOf("top" to top, "right" to right,
            "bottom" to parts.getOrElse(2) { top }, "left" to parts.getOrElse(3) { right })
        return sides.filter { it.second.lowercase() != "auto" }.map { (name, side) -> inset(name, side) ?: return null }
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

    /** [host] with its positioned boxes around one line box that holds its runs; null when the line does not fold. */
    private fun besideLine(host: IRComponent, pseudos: JsonObject, roles: List<String>): IRComponent? {
        val runs = host.runs ?: return null
        val members = host.children ?: return null
        if (!host.textStyles.isNullOrEmpty() || (AnonymousLine.display(host) ?: "BLOCK") !in setOf("BLOCK", "LIST_ITEM", "FLOW_ROOT") ||
            !AnonymousLine.lines(members, runs, host.properties, host.lang)) return null
        val line = AnonymousLine.line(host, members, null, runs, host.lang)
        fun boxes(role: String): List<IRComponent> = if (role !in roles) emptyList() else
            listOfNotNull(PseudoGeneratedBox.claim(pseudos[role] as? JsonObject, role, host.role)?.let { PseudoBoxFold.boxComponent(host, role, it) })
        return host.copy(_text = null, runs = null, children = boxes("before") + line + boxes("after"),
            pseudos = JsonObject(pseudos - roles.toSet()).takeIf { it.isNotEmpty() })
    }

    /**
     * [host] with its boxes as members of its line, when the one behind the text has an axis without an inset and was inline before
     * `position` made a block of it (CSS 2.1 §10.6.4: the static position is that of the box it would have been). Else null.
     */
    private fun onTheLine(host: IRComponent, pseudos: JsonObject, roles: List<String>): IRComponent? {
        if (AnonymousLine.display(host) !in setOf(null, "BLOCK", "LIST_ITEM", "INLINE", "INLINE_BLOCK")) return null
        val boxes = roles.associateWith { role ->
            val bucket = pseudos[role] as? JsonObject
            val inline = raw(bucket?.get("properties") as? JsonObject ?: return null, "display").let { it == null || it.startsWith("inline") }
            val claim = PseudoGeneratedBox.claim(bucket, role, host.role) ?: return null
            val box = PseudoBoxFold.boxComponent(host, role, claim)
            // A span on a line, as the element `<span>` in its place would be.
            if (inline) box.copy(_tag = "span", properties = box.properties.filter { it.type != "Display" }) else if (role == "after") return null else box
        }
        val sides = boxes.getValue("after").properties.mapTo(HashSet()) { it.type }
        if (("Top" in sides || "Bottom" in sides) && ("Left" in sides || "Right" in sides)) return null
        fun run(role: String) = listOfNotNull(boxes[role]?.let { com.styleconverter.runtime.core.ir.IRRun(child = it.name) })
        return host.copy(_text = null, children = listOfNotNull(boxes["before"], boxes["after"]),
            runs = run("before") + com.styleconverter.runtime.core.ir.IRRun(text = host._text) + run("after"),
            pseudos = JsonObject(pseudos - roles.toSet()).takeIf { it.isNotEmpty() })
    }

    /**
     * [host] with its positioned boxes beside its runs, which keep their order: `<aside><h4>…</h4>words</aside>` has a block
     * among them and is not one line. The boxes are in no run; AbsoluteLayer lays the rest out without them. Null when it cannot.
     */
    private fun besideRuns(host: IRComponent, pseudos: JsonObject, roles: List<String>): IRComponent? {
        fun box(role: String) = PseudoGeneratedBox.claim(pseudos[role] as? JsonObject, role, host.role)?.takeIf { role in roles }?.let { PseudoBoxFold.boxComponent(host, role, it) }
        val whole = host.copy(children = listOfNotNull(box("before")) + host.children.orEmpty() + listOfNotNull(box("after")),
            pseudos = JsonObject(pseudos - roles.toSet()).takeIf { it.isNotEmpty() })
        return whole.takeIf { com.styleconverter.runtime.layout.position.AbsoluteLayer.split(it) != null }
    }
}
