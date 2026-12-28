package com.styleconverter.runtime.layout

// Wave 60, round 7. `display: none` makes no box (css-display-3 §2.5): the element and what is in it are not there
// for the layout. A `<noscript>` and a `<template>` between two paragraphs counted as two inline boxes, whose line
// stood between the paragraphs. Taken out of the page's tree before it is drawn; a box that a state, a media query
// or an animation may still show stays.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRRun

internal object NoBox {

    /** [roots] without their descendants that make no box. The roots themselves stay: the page has its own rule for them. */
    fun pruned(roots: List<IRComponent>): List<IRComponent> {
        val out = roots.map(::inside)
        return if (out.indices.all { out[it] === roots[it] }) roots else out
    }

    private fun inside(box: IRComponent): IRComponent {
        val children = box.children ?: return box
        val gone = children.filter(::isGone)
        val kept = (if (gone.isEmpty()) children else children - gone.toSet()).map(::inside)
        if (gone.isEmpty()) return if (kept.indices.all { kept[it] === children[it] }) box else box.copy(children = kept)
        val names = gone.flatMapTo(HashSet()) { listOf(it.name, it.id) }
        return box.copy(children = kept.takeIf { it.isNotEmpty() }, runs = box.runs?.let { joined(it.filter { r -> r.child == null || r.child !in names }) })
    }

    /** The blanks before and after a box that is gone are one blank (css-text-3 §4.1.1). */
    private fun joined(runs: List<IRRun>): List<IRRun> = runs.filterIndexed { i, r ->
        val before = runs.getOrNull(i - 1)
        !(before != null && isBlank(before) && isBlank(r)) }

    private fun isBlank(r: IRRun): Boolean = r.child == null && r.text != null && r.text.isNotEmpty() && r.text.all { it == ' ' }

    private fun isGone(c: IRComponent): Boolean = AnonymousLine.display(c) == "NONE" && c.selectors.isEmpty() && c.media.isEmpty() &&
        c.properties.none { it.type.startsWith("Animation") || it.type.startsWith("Transition") }
}
