package com.styleconverter.runtime.core.renderer

// Wave 18 (RC6) — `display: contents` unboxing, css-display-3 §2.5: the
// element itself generates NO box; its contents (text run + children)
// render as if the element were replaced by them in its parent. Before
// this file neither native unboxed: the wrapper became a real block box,
// so (a) its border/background/margin painted (display-contents-button /
// -details drew spurious 10px red borders on iOS; -block-002 applied a
// giant margin on both natives) and (b) in a grid/flex parent the WRAPPER
// became the item, so the container's justify-items/align-items never
// reached the grandchildren (display-contents-alignment-002: Android
// left-flushed the square the ref centers).
//
// The unboxing is a PURE IR tree rewrite applied at the renderer's entry
// (both natives, parallel files — iOS twin: Renderer/ContentsUnboxing.swift)
// so EVERY child-collection path (block flow, positioned overlay, flex,
// grid item collection) sees the spliced children without per-branch code.

// IR model — the rewrite is pure over the IR (JVM-pinned by
// ContentsUnboxingTest, no Robolectric).
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.position.PositionExtractor
import com.styleconverter.runtime.layout.position.PositionType

object ContentsUnboxing {

    /** The wire keyword the CSS reader emits for `display: contents`. */
    private const val CONTENTS_KEYWORD = "CONTENTS"

    /** True when the BASE declarations compute `display: contents`. */
    internal fun isDisplayContents(properties: List<IRProperty>): Boolean =
        properties.lastOrNull { it.type == "Display" }
            // Same keyword decoder the display extractors use — one wire
            // reader, so unboxing can never disagree with layout mapping.
            ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() == CONTENTS_KEYWORD }
            ?: false

    /**
     * The unboxing gate (pin C1/C3). A component unboxes only when ALL of:
     *  - its base Display computes to `contents`;
     *  - it is NOT positioned (any non-static `position` keeps the box —
     *    see the containing-block reason inside). Wave 52 (lane L3, fix
     *    F2): a FLOATED contents element DOES unbox — css-display-3 §2.7's
     *    blockification sentence ends "…has no effect on display types
     *    that generate no box at all (none, contents)", so `float` never
     *    conjures a box for it. The wave-18 Float clause was a misread of
     *    that section: on css-display/display-contents-float-001
     *    (`display:contents; float:right; background:red` around "PASS")
     *    the kept box painted a full-width RED bar behind the word —
     *    wave51-fix ios f 0.9417 · android f 0.941 against a ref that is
     *    the word "PASS" alone (web P 1.0000: Chrome unboxes it);
     *  - it carries NO ::before/::after payload — a contents element's
     *    pseudo-elements DO render (treated as its first/last children,
     *    css-display-3 §2.5), and our pseudo machinery hangs off the
     *    component box; such elements keep the legacy block-wrapper
     *    approximation (documented TODO, pinned: the four currently-green
     *    display-contents-before-after tests stay byte-identical);
     *  - it carries NO selector/media buckets — a bucket could flip
     *    `display` at runtime, and the static rewrite cannot follow
     *    (same conservatism as CanvasRootHoist's base-declaration rule).
     */
    internal fun isUnboxable(component: IRComponent): Boolean {
        if (!isDisplayContents(component.properties)) return false
        // §2.7 blockification: out-of-flow boxes never stay `contents`.
        // Deliberately WIDER than the spec here: ANY non-static position
        // keeps the box. Spec-wise a `position: relative` contents element
        // still unboxes (the offset has no box to move), but this engine's
        // positioned-ancestor threading (CanvasRootHoist's walk mirrors
        // CSS 2.1 §10.1 over the ORIGINAL tree) would then disagree with
        // the composition (which sees the stripped tree) about whether an
        // absolute descendant has a positioned ancestor — and a box with
        // no overlay slot is dropped outright. Keeping the wrapper is the
        // safe, honest approximation (documented, pinned).
        val position = PositionExtractor
            .extractPositionConfig(component.properties.map { it.type to it.data }).type
        if (position != PositionType.STATIC) return false
        // NO float clause (wave 52, lane L3, fix F2): css-display-3 §2.7
        // blockifies floated elements but explicitly exempts display types
        // that generate no box (none, contents) — a floated contents
        // element still has no box to float, and its `Float` declaration
        // is dropped with the box by inheritableSubset (float does not
        // inherit). Census: exactly ONE of the 1435 wave51-fix per-test IR
        // docs carries Display=CONTENTS with a non-none Float (the
        // display-contents-float-001 target), so the blast radius is that
        // single cell pair. Pinned by ContentsUnboxingTest (mutation: re-add
        // the clause → the float row fails).
        // Pseudo payloads render through the component box — keep it.
        if (component.pseudos != null) return false
        // Dynamic buckets could flip display — conservative keep.
        return component.selectors.isEmpty() && component.media.isEmpty()
    }

    /**
     * The inheritable subset of a contents element's declarations —
     * css-display-3 §2.5: `display: contents` removes the BOX, not the
     * ELEMENT, so inheritance still flows through it (its color/font
     * reach the spliced children). Everything non-inherited had only the
     * box to apply to and is dropped (border, background, size, margin,
     * padding, Display itself, `All`, …).
     */
    internal fun inheritableSubset(properties: List<IRProperty>): List<IRProperty> =
        properties.filter { it.type in ComponentRenderer.INHERITED_PROPERTY_TYPES }

    /**
     * Splice one unboxable child into its replacement sequence (pin C1/C2):
     *  - a non-empty text run becomes a synthetic carrier component (the
     *    contents element's text is a real text node the browser keeps —
     *    display-contents-button's "PASS") holding ONLY the inheritable
     *    declarations, so it paints unboxed text with the element's
     *    inherited styling and nothing else;
     *  - then the element's own children, recursively unboxed (contents
     *    inside contents flattens — the -details chain), each with the
     *    element's inheritable declarations merged UNDER its own (the
     *    tree-inheritance hop the splice would otherwise skip) and the
     *    element's custom-property scope merged under its own (shadowing
     *    order preserved, css-variables-1 §2).
     */
    private fun splice(child: IRComponent): List<IRComponent> = buildList {
        val inherited = inheritableSubset(child.properties)
        // The text run carrier — id-suffixed so debug output stays traceable.
        if (!child._text.isNullOrEmpty()) {
            // With its bold and slanted words (TextRanges).
            add(com.styleconverter.runtime.typography.inline.TextRanges.taken(source = child, box = IRComponent(
                id = "${child.id}::contents-text",
                name = child.name,
                properties = inherited,
                _text = child._text,
            )))
        }
        // Grandchildren become the parent's direct children (THE grid/flex
        // item fix: css-display-3 §2.5 — they participate in the grand-
        // parent's formatting context as if the wrapper never existed).
        unboxChildren(child.children)?.forEach { grandchild ->
            // A copy: field by field, its runs, ranges, marker and language were lost.
            add(grandchild.copy(
                // Grandchild declarations win; the wrapper's inheritable
                // set fills the gaps (mergeInherited's documented order).
                properties = ComponentRenderer.mergeInherited(grandchild.properties, inherited),
                // Wrapper scope under the grandchild's own (element wins).
                variables = mergeVariables(child.variables, grandchild.variables),
            ))
        }
    }

    /** Nearest-wins merge of two custom-property scopes (own shadows outer). */
    private fun mergeVariables(
        outer: Map<String, String>?,
        own: Map<String, String>?,
    ): Map<String, String>? = when {
        outer.isNullOrEmpty() -> own
        own.isNullOrEmpty() -> outer
        else -> outer + own
    }

    /**
     * Rewrite a children list, replacing every unboxable `contents` child
     * with its spliced sequence. IDENTITY (the same list instance) when no
     * child unboxes — the frozen-baseline byte-stability rule. An empty
     * result normalizes to null: the decode contract says children is
     * null, never [], when empty (mirrors iOS FixedHoist's rule), so a
     * container whose only child was an empty contents wrapper renders
     * exactly like a wire-decoded childless leaf.
     */
    internal fun unboxChildren(children: List<IRComponent>?): List<IRComponent>? {
        if (children.isNullOrEmpty()) return children
        // Fast path: no contents child anywhere at this level → identity.
        if (children.none { isUnboxable(it) }) return children
        val out = children.flatMap { child ->
            if (isUnboxable(child)) splice(child) else listOf(child)
        }
        return out.ifEmpty { null }
    }

    /**
     * Wave 63: the [roots] of a page with the boxes inside a plain `display: contents` in its place, for a page with a sticky
     * box: that box and what stands beside the wrapper are ordered with each other (StickyPaint), and Compose orders the
     * children of one parent only. With one wrapper round them the next block covered a header that had left the wrapper.
     * One that holds words or phrases keeps its box: they stand on lines together.
     */
    internal fun unboxRoots(roots: List<IRComponent>): List<IRComponent> = if (roots.none(::holdsBlocksOnly)) roots else
        // They are roots now, and no part of another box.
        roots.flatMap { if (holdsBlocksOnly(it)) unboxRoots(splice(it).map { block -> block.copy(slot = null) }) else listOf(it) }

    private fun holdsBlocksOnly(c: IRComponent): Boolean = isUnboxable(c) && c.role == null && c._text.isNullOrBlank() &&
        c.runs.orEmpty().all { it.text.isNullOrBlank() } && !c.children.isNullOrEmpty() &&
        c.children.all { if (isDisplayContents(it.properties)) holdsBlocksOnly(it) else !com.styleconverter.runtime.spacing.InlineLevel.holds(it) }

    /**
     * The renderer entry (pin C4): resolve a component about to render.
     *  - An unboxable component ITSELF (a document ROOT — the parent-side
     *    splice never sees roots) strips to its inheritable declarations +
     *    text + (spliced) children: an undecorated block pass-through.
     *    The residual block box is a documented approximation — at the
     *    canvas root the extra block wrapper is visually inert (block in
     *    block flow, no decoration to paint), while a true splice has no
     *    parent list to splice into.
     *  - Any other component gets its CHILDREN spliced (all layout paths
     *    downstream — block, positioned, flex, grid — consume the result).
     * IDENTITY when nothing changes, so remember{} keys and the whole
     * contents-free corpus stay byte-stable.
     */
    internal fun resolve(component: IRComponent): IRComponent {
        val splicedChildren = unboxChildren(component.children)
        return if (isUnboxable(component)) {
            // Self-strip: no box-generating declarations survive.
            component.copy(
                properties = inheritableSubset(component.properties),
                children = splicedChildren,
                // Wave 58 (L29 U5) — a control without a box is only its text.
                _tag = com.styleconverter.runtime.widgets.UAButtonBox.tagWithoutBox(component),
            )
        } else if (splicedChildren !== component.children) {
            // Children-only rewrite.
            component.copy(children = splicedChildren)
        } else {
            // Identity — the common case.
            component
        }
    }
}
