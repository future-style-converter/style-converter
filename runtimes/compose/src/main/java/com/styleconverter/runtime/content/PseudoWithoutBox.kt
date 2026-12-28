package com.styleconverter.runtime.content

// ── Wave 60 — `::before` / `::after` without `content` ───────────────────
//
// `*, *::before, *::after { box-sizing: border-box }` puts a `before` and an
// `after` entry on every element of a page. Without `content` neither makes a
// box (css-content-3 §2: `normal` computes to `none` there), but many readers
// ask only whether an entry is there, and then leave their path: no line for a
// sentence, no rule for an empty block, no corner of its own.
// So such entries go away once, when the tree is composed.
//
// `content: ""` does make a box and stays. `marker` is not touched: it exists
// without `content` (css-lists-3 §3).
//
// Twin: StyleEngine/content/PseudoWithoutBox.swift on SwiftUI, same rules.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.FloatClearfix
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object PseudoWithoutBox {

    private val ROLES = setOf("before", "after")

    /** The whole tree without the entries that generate nothing. */
    fun applied(root: IRComponent): IRComponent {
        val own = dropped(root)
        val before = own.children ?: return own
        val after = before.map(::applied)
        // The same instance when nothing changed below.
        return if (after.indices.all { after[it] === before[it] }) own else own.copy(children = after)
    }

    /** The dot of an old clearfix, `content: "."; height: 0; visibility: hidden` in a block:
     *  it paints nothing and takes no room (CSS 2.1 §11.2). What its `clear` does is for the floats. */
    private fun isUnseen(declarations: JsonObject): Boolean {
        fun raw(name: String) = (declarations[name] as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()
        return raw("visibility") == "hidden" && raw("display") == "block" && raw("height") in setOf("0", "0px")
    }

    /** [component] without them; the same instance when there are none. */
    fun dropped(component: IRComponent): IRComponent {
        val bag = component.pseudos ?: return component
        val kept = bag.filter { (role, entry) ->
            if (role !in ROLES || entry !is JsonObject) return@filter true
            // The bucket is `{ properties: { content: … }, _text }`.
            val declarations = entry["properties"] as? JsonObject ?: entry
            PositionedPseudo.generates(declarations) && !isUnseen(declarations)
        }
        if (kept.size == bag.size) return component
        // The dot clears: the box ends below its floats all the same (CSS 2.1 §10.6.7).
        return component.copy(pseudos = JsonObject(kept).takeIf { it.isNotEmpty() },
            holdsFloats = component.holdsFloats || FloatClearfix.clears(component.pseudos) && "after" !in kept)
    }
}
