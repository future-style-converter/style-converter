package com.styleconverter.runtime.core.renderer

// SlotComposer — the Android COMPOSER of the IR v2 Slot & Placement
// contract (schema/spec/03-children.md). It rebuilds the in-memory render
// tree from the flat component list's `slot` refs so the harness screens
// (ComponentListScreen / ScreenshotCaptureScreen) hand the renderer one
// composed root at a time.
//
// Contract boundaries (design §1.2):
//   - ONLY composers read `slot` — the style engine (ComponentRenderer +
//     appliers) never consults it; engines stay composition-agnostic.
//   - Sibling order rule: relative order of entries sharing a slot.parent
//     in the flat array IS the composition order. The converter's
//     IRFlattener produces the flat array by pre-order walk, so
//     compose() here is its exact inverse — flatten(compose(v2 doc))
//     reproduces the v1 nested tree byte-for-byte (pinned by the
//     conformance suite against the children-nesting golden pair).
//   - Mode B: a v2 document with zero slot fields is valid (composition
//     supplied externally); compose() returns the list untouched, every
//     entry a root. v1 nested documents also pass through untouched —
//     their children arrays are already the tree.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocument
import com.styleconverter.runtime.core.ir.IRLog

object SlotComposer {

    private const val TAG = "SlotComposer"

    /**
     * Build the render tree(s) from a decoded IR document.
     *
     * @return the root components, with `children` populated from slot
     *   refs (v2) or passed through untouched (v1 nested / Mode B flat).
     */
    fun compose(document: IRDocument): List<IRComponent> = compose(document, isPage = null)

    /** @param isPage the tree is drawn as a page (StylePageRules), for the units that count from a font; null when not known. */
    internal fun compose(document: IRDocument, isPage: Boolean?): List<IRComponent> {
        val host = FontUnits.Host(isPage, document.fontFaces.orEmpty().map { it.family.lowercase() }.toSet())
        return composed(document) { ComputedLengths.resolved(it, host) }
    }

    private fun composed(document: IRDocument, lengths: (IRComponent) -> IRComponent): List<IRComponent> =
        // A positioned or sized generated box is an ordinary child from here on.
        // The body is a root of its own beside the others; they inherit from it.
        // Wave 60 (S2): pseudo-elements without `content` have no box.
        composeSlots(document)
            // Wave 60, round 6: `all: unset` takes the tag's own style away, and a hidden box keeps its visible children.
            .map(com.styleconverter.runtime.global.UnsetElement::applied)
            // Wave 61: em, rem and calc() get their pixels before the rewrites below read a length,
            // and once more behind them (ComputedLengths) for the boxes they made.
            .map(lengths)
            // `inherit` of a size takes the parent's, which has its pixels now.
            .map(InheritedSizes::applied)
            .map(com.styleconverter.runtime.table.TableBorderBox::applied)
            .map(com.styleconverter.runtime.table.TablePartLimits::applied)
            .map(com.styleconverter.runtime.visibility.HiddenAround::applied)
            .map(com.styleconverter.runtime.borders.image.BorderImageInstead::applied)
            .map(com.styleconverter.runtime.layout.position.InlineSides::applied)
            .map(com.styleconverter.runtime.typography.inline.TextStyledRuns::applied)
            .map(com.styleconverter.runtime.content.PseudoWithoutBox::applied)
            .map(com.styleconverter.runtime.content.PseudoFont::applied).let { roots ->
            val plain = roots.none {
                it.role == "body-root" && !com.styleconverter.runtime.content.PseudoInlineBox.keepsPlainLine(it) }
            roots.map { com.styleconverter.runtime.content.PositionedPseudo.mounted(it, plain) }
        }
            // Wave 58 (L2 U5): so is generated text beside other content.
            .map(com.styleconverter.runtime.content.ContentsPseudoText::mounted)
            // Wave 58 (L30): the box-tree rules, then the absolute boxes of plain flex boxes.
            // Wave 60: a box of `-webkit-line-clamp` is a block of lines, before anything asks what its children are.
            .map(com.styleconverter.runtime.layout.ClampBox::applied)
            // Round 8: so is bare text between the blocks of a container with columns.
            .map(com.styleconverter.runtime.columns.ColumnTextAmongBlocks::applied)
            // Round 10: and a list there, item by item.
            .map(com.styleconverter.runtime.columns.ColumnListItems::applied)
            // Wave 60: a generated box with a style of its own is a child, before its em are counted.
            .map(com.styleconverter.runtime.content.PseudoSpan::applied)
            // Wave 60: em and rem lengths get their pixels before anything reads them.
            // Wave 60, round 3: before that the side margins of HTML's sheet, after it the sizes beside table cells.
            .map(com.styleconverter.runtime.spacing.SheetSideMargins::applied)
            .map(lengths)
            .map(com.styleconverter.runtime.spacing.UAItemMargins::applied)
            .map(com.styleconverter.runtime.table.MiddleCell::applied)
            .map(com.styleconverter.runtime.table.PageTableSizes::applied)
            .map(com.styleconverter.runtime.images.PagePictures::applied)
            // Wave 60: controls that their author styled are ordinary boxes.
            .map(com.styleconverter.runtime.widgets.StyledControl::applied)
            // Wave 64: and the text that a flex box moves along its line is an item.
            .map(com.styleconverter.runtime.core.ir.GridTextItem::applied)
            .let(ComposedTreeRules::applied)
            // Wave 59 (L8 U2): flex lines with auto margins in boxes that shrink to fit.
            .map(com.styleconverter.runtime.layout.flexbox.FlexAutoMarginHug::applied)
            .map(com.styleconverter.runtime.layout.position.AbsposStaticRehome::applied)
            // Wave 60: blocks whose text goes around floats.
            .let(com.styleconverter.runtime.layout.FloatFlowHost::applied)
            // Wave 60: the lines of inline children without text around them.
            .map(com.styleconverter.runtime.core.ir.AnonymousLine::applied)

    /** `<input type="hidden">` has no box (HTML §15.3.1: `display: none !important`). Twin: IRComposer.isHiddenInput. */
    private fun isHiddenInput(c: IRComponent): Boolean = c._tag.equals("input", ignoreCase = true) && c.attrs?.type.equals("hidden", ignoreCase = true)

    /** [all] without them, and without their places in the line of text around them. */
    private fun withoutHiddenInputs(all: List<IRComponent>): List<IRComponent> {
        val gone = all.filter(::isHiddenInput).flatMapTo(HashSet()) { listOf(it.id, it.name) }
        if (gone.isEmpty()) return all
        return all.filterNot(::isHiddenInput).map { c -> if (c.runs.orEmpty().none { it.child in gone }) c else c.copy(runs = c.runs?.filterNot { it.child in gone }) }
    }

    /** The slot half: flat entries to trees (see [compose]). */
    private fun composeSlots(document: IRDocument): List<IRComponent> {
        val components = withoutHiddenInputs(document.components)
        // Fast path: no slot refs anywhere → nothing to compose. Covers
        // BOTH v1 nested documents (children already in place) and v2
        // Mode B documents (composition is external; all entries root).
        if (components.none { it.slot != null }) return components

        // Duplicate ids make slot.parent ambiguous — the converter
        // already hard-errors (IRFlattener), so a duplicate here means a
        // hand-edited or corrupted document. Loud error, not a guess.
        val seen = HashSet<String>(components.size)
        for (c in components) {
            require(seen.add(c.id)) {
                "duplicate component id '${c.id}' — slot.parent references are ambiguous (spec 03 duplicate-id rule)"
            }
        }

        // Bucket children under their parent id, PRESERVING flat-array
        // order within each bucket (the sibling-order rule). slot.name is
        // decoded and retained on each child; with only the default
        // "content" slot defined today, all names funnel into the single
        // children list (multi-slot containers are a v2 reservation).
        val childrenOf = LinkedHashMap<String, MutableList<IRComponent>>()
        val roots = mutableListOf<IRComponent>()
        val ids = components.mapTo(HashSet()) { it.id }
        for (c in components) {
            val parentId = c.slot?.parent
            when {
                // No slot → root (design §1.2: roots omit slot).
                parentId == null -> roots.add(c)
                // Dangling slot.parent is NOT a decode error — the design
                // assigns it to the composer: treat as root + warning.
                parentId !in ids -> {
                    IRLog.warn(TAG, "dangling slot.parent '$parentId' on '${c.id}' — treating as root (spec 03)")
                    roots.add(c)
                }
                else -> childrenOf.getOrPut(parentId) { mutableListOf() }.add(c)
            }
        }

        // Cycle guard: components whose parent chain never reaches a root
        // (a→b→a) would silently vanish from the output. The converter
        // cannot emit cycles (it flattens real trees), so this is a
        // corrupted-document path: break each cycle at its first member
        // in flat-array order, promoting it to a root with a warning.
        val reachable = HashSet<String>()
        fun markReachable(c: IRComponent) {
            if (!reachable.add(c.id)) return
            childrenOf[c.id]?.forEach(::markReachable)
        }
        roots.forEach(::markReachable)
        if (reachable.size < components.size) {
            for (c in components) {
                if (c.id in reachable) continue
                IRLog.warn(TAG, "slot cycle detected at '${c.id}' — breaking cycle, treating as root")
                // Detach from its parent bucket and promote to root, then
                // everything below it becomes reachable again.
                childrenOf[c.slot!!.parent]?.remove(c)
                roots.add(c)
                markReachable(c)
            }
        }

        // Recursive assembly. Depth is bounded by the (acyclic, verified
        // above) parent chains; fixtures are shallow (3-5 levels).
        fun build(c: IRComponent): IRComponent {
            val kids = childrenOf[c.id] ?: return c
            return c.copy(children = kids.map(::build))
        }
        return roots.map(::build)
    }
}
