package com.styleconverter.runtime.layout.position

// Wave 62 — an absolute box goes to its containing block.
//
// CSS 2.1 §10.1 (4): the insets of an absolute box count from the padding box of
// the nearest POSITIONED ancestor. The runtime draws a child inside its parent,
// so with a plain wrapper in between (`.card > .body > .badge`) `right`, `bottom`
// and `inset` counted from the wrapper: a caption at the foot of a card stood
// above the card and an overlay had no size. Here the box becomes a child of
// the ancestor, before anything below reads the tree.
//
// An axis without an inset keeps the STATIC position (§10.3.7, §10.6.4), which
// only the wrapper knows: a box without size stays there and reports it
// (StaticPlace). A box without any inset stays whole where it is, unless words stand
// before it on its line: there it would begin a line of its own.
//
// SwiftUI twin: AncestorLift.swift.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.color.ColorExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.spacing.InlineLevel
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.transforms.Space3D
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object AncestorLift {

    /** The id of the box that stays at the static place of box X is `X#place`. */
    const val PLACE = "#place"

    /** A wrapper that paints its descendants as one group: a box taken out of it would lose that. */
    const val GROUPED_BREADCRUMB = "AncestorLift[box-stays-in-painted-group]"

    /** A turned or moved box below a plain wrapper of a 3D scene. */
    const val SPACE_BREADCRUMB = "AncestorLift[box-stays-in-flat-wrapper-of-3d-space]"

    /** A box with a negative `z-index` in a wrapper that is a stacking context. */
    const val LEVEL_BREADCRUMB = "AncestorLift[negative-box-stays-in-stacking-wrapper]"

    /** A box with an animation of its own in a wrapper that fades by one. */
    const val FADE_BREADCRUMB = "AncestorLift[animated-box-stays-in-fading-wrapper]"

    /** A box in a cell whose containing block is the table. */
    const val TABLE_BREADCRUMB = "AncestorLift[box-stays-in-cell-of-positioned-table]"

    /** A box that AbsoluteLayer cannot place, in a host whose children would then lie on one spot. */
    const val LAYER_BREADCRUMB = "AncestorLift[box-stays-where-no-layer-places-it]"

    private val BLOCKS = setOf("BLOCK", "FLOW_ROOT", "INLINE_BLOCK", "LIST_ITEM")
    private val TABLE_TAGS = setOf("table", "tr", "tbody", "thead", "tfoot")
    private val ITEMS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")
    private val INSETS_X = listOf("Left", "Right", "InsetInlineStart", "InsetInlineEnd")
    private val INSETS_Y = listOf("Top", "Bottom", "InsetBlockStart", "InsetBlockEnd")

    /**
     * [component] with the absolute boxes below its plain wrappers as its own
     * children; the same instance when there are none (almost every component).
     * [layered]: AbsoluteLayer will place them. Without it a child under a block keeps its old place.
     */
    fun resolve(component: IRComponent, force: PlacedInForce = PlacedInForce(), layered: Boolean = true): IRComponent {
        if (component.children == null) return component
        return lifted(placed(component, force), force, layered)
    }

    /** [component] and its children with what their active blocks say about their place: its own may position it, theirs may place them. */
    private fun placed(component: IRComponent, force: PlacedInForce): IRComponent {
        val host = force.of(component)
        val own = host.children?.map(force::of) ?: return host
        val same = host === component && own.indices.all { own[it] === host.children[it] }
        return if (same) component else host.copy(children = own)
    }

    /** As [resolve], but the boxes stay in their wrappers where the host has no way to place them. */
    fun resolvePlaceable(component: IRComponent, force: PlacedInForce, layered: Boolean, pageTakesFixed: Boolean = false): IRComponent {
        // The layer works in horizontal lines; the box may have inherited others (css-writing-modes-4 §3.2).
        val mode = (component.properties + force.around.filter { a -> component.properties.none { it.type == a.type } }).lastOrNull { it.type == "WritingMode" }
        val layer = layered && (ValueExtractors.extractKeyword(mode?.data)?.uppercase()?.replace('-', '_') ?: "HORIZONTAL_TB") == "HORIZONTAL_TB"
        val whole = resolve(component, force, layer)
        if (whole.children?.size == component.children?.size || layer && AbsoluteLayer.split(whole, pageTakesFixed) != null) return whole
        val before = placed(component, force)
        // Without the layer the older branch places it, and that one knows relative blocks only: under any other host
        // the box would be one more item, or stand below the content. And beside a list, words, a float or a child
        // with a `z-index` it lays ALL children on one spot (PositionedBoxStack), not only this one.
        fun onOneSpot(c: IRComponent) = PositionedBoxStack.mode(c, clearanceCovers = false) == PositionedBoxStack.Mode.OVERLAY
        val floats = whole.children.orEmpty().any { (keyword(it, "Float") ?: "NONE") != "NONE" }
        if (keyword(component, "Position") == "RELATIVE" && !isTablePart(component) && !hasItems(whole) && !floats && (!onOneSpot(whole) || onOneSpot(before))) return whole
        PropertyTracker.markUnhandled(LAYER_BREADCRUMB)
        return before
    }

    private fun lifted(component: IRComponent, force: PlacedInForce, layered: Boolean): IRComponent {
        val children = component.children ?: return component
        fun marked(c: IRComponent) = besideWords(c, component) || layered && underBlock(c, component)
        if (children.none { it.children != null || marked(it) }) return component
        // A transform (and its like) holds fixed boxes too (css-transforms-1 §3).
        val holdsFixed = CanvasRootHoist.establishesTransformContainingBlock(component.properties)
        if (!holdsFixed && !CanvasRootHoist.establishesContainingBlock(component.properties)) return component
        // The rows of a table are laid out by its own code, which knows no box beside them: only the layer keeps the two apart.
        if (isTablePart(component) && !(layered && isTable(component))) {
            if (children.any { holdsLeaving(it, holdsFixed) }) PropertyTracker.markUnhandled(TABLE_BREADCRUMB)
            return component
        }
        val inSpace = Space3D.preserves3d(component.properties)
        val direction = component.properties.lastOrNull { it.type == "Direction" } ?: force.around.lastOrNull { it.type == "Direction" }
        var changed = false
        val renamed = HashMap<String, String?>()
        val out = children.flatMap { child ->
            // `Inbox <span>9</span>` with one inset: the other axis asks where the words end.
            if (marked(child)) {
                val place = StaticPlace(x = !declares(child, INSETS_X), y = !declares(child, INSETS_Y),
                    share = StaticShare.of(child, component, listOfNotNull(direction)))
                changed = true
                listOf(child.name, child.id).forEach { renamed[it] = child.name + PLACE }
                // Here it is a box of the flow: the layer takes every positioned child for one of its own.
                return@flatMap listOf(marker(child, place, component).let { m -> m.copy(properties = m.properties.filterNot { it.type == "Position" }) },
                    child.copy(staticPlace = place))
            }
            val lifted = mutableListOf<IRComponent>()
            // In a shared 3D space a box that hides its back face contains absolute boxes too (css-transforms-2 §5).
            if (inSpace && keyword(child, "BackfaceVisibility") == "HIDDEN") return@flatMap listOf(child)
            val rest = without(child, component, Above(force, holdsFixed, inSpace, direction), lifted)
            if (lifted.isEmpty()) listOf(child) else { changed = true; listOf(rest) + lifted }
        }
        return if (changed) component.copy(children = out, runs = runs(component.runs, renamed), paintOrder = PaintedItem.inOrder(component)) else component
    }

    /** `<p>…</p><span class=menu>` without `top` and `bottom`: it asks where what stands before it ends. */
    private fun underBlock(c: IRComponent, host: IRComponent): Boolean {
        // One that has its place already is done: the tree is read again after every lift.
        if (c.staticPlace != null || keyword(c, "Position") != "ABSOLUTE" || declares(c, INSETS_Y)) return false
        if ((keyword(host, "Display") ?: "BLOCK") !in BLOCKS || (keyword(host, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB") return false
        if (!host._text.isNullOrBlank() || !host.runs.isNullOrEmpty() || host.properties.any { it.type == "ColumnCount" || it.type == "ColumnWidth" }) return false
        val last = host.children.orEmpty().takeWhile { it !== c }.lastOrNull {
            !ComponentRenderer.isOutOfFlowChild(it.properties) && keyword(it, "Display") != "NONE" } ?: return false
        // After a button or a picture a block begins a new line below it; an inline box would stand beside it.
        return (!InlineLevel.holds(last) || !InlineLevel.holds(c)) && (keyword(last, "Float") ?: "NONE") == "NONE"
    }

    /** A table, a row or a group of rows; a cell and a caption hold blocks like any other box. */
    private fun isTablePart(c: IRComponent): Boolean = keyword(c, "Display")?.let {
        it == "INLINE_TABLE" || it.startsWith("TABLE") && it != "TABLE_CELL" && it != "TABLE_CAPTION"
    } ?: (c._tag?.lowercase() in TABLE_TAGS)

    private fun isTable(c: IRComponent): Boolean = (keyword(c, "Display") ?: c._tag?.uppercase()) == "TABLE"

    /** A box on a line of [host]'s own words, which must say where it stands on one axis or on both. */
    private fun besideWords(c: IRComponent, host: IRComponent): Boolean = c.staticPlace == null && keyword(c, "Position") == "ABSOLUTE" &&
        !(declares(c, INSETS_X) && declares(c, INSETS_Y)) && amongWords(c, host)

    /** What the wrappers between the containing block and a box hand down to it. */
    private class Above(
        val force: PlacedInForce,
        val holdsFixed: Boolean,
        /** The containing block opens a shared 3D space, to which a box below a plain wrapper does not belong. */
        val inSpace: Boolean,
        /** Of the containing block: a static place starts on this side when no wrapper says otherwise. */
        val direction: IRProperty?,
        /** Inheritance goes by the tree, not by the containing block (css-cascade-4 §7.1). */
        val inherited: List<IRProperty> = emptyList(),
        /** `opacity` applies to the whole subtree (css-color-4 §3.2). */
        val opacity: Float = 1f,
        /** The wrappers so far that hand something down, outermost first (HandedDown). */
        val shells: List<IRComponent> = emptyList(),
        /** The `z-index` of the outermost wrapper that is a stacking context: nothing in it leaves its level (CSS 2.2 appendix E). */
        val level: Int? = null,
        /** The animation of a wrapper that fades: the box fades with it. */
        val fade: List<IRProperty>? = null,
        /** More than one of them; the box can run only one. */
        val fadesTwice: Boolean = false,
    ) {
        fun below(wrapper: IRComponent, isItem: Boolean) = Above(
            force, holdsFixed, inSpace, direction,
            ContentsUnboxing.inheritableSubset(ComponentRenderer.mergeInherited(wrapper.properties, inherited)),
            opacity * opacityOf(wrapper.properties),
            HandedDown.shell(wrapper)?.let { shells + it } ?: shells,
            level ?: ItemPlacementExtractor.zIndex(wrapper.properties).takeIf { isItem } ?: if (StackingContext.isRoot(wrapper.properties)) 0 else null,
            if (force.fades(wrapper)) wrapper.properties.filter { it.type.startsWith("Animation") } else fade,
            fadesTwice || fade != null && force.fades(wrapper))
    }

    /** [wrapper] without the boxes that leave it; those go to [out] in document order. */
    private fun without(wrapper: IRComponent, parent: IRComponent, above: Above, out: MutableList<IRComponent>): IRComponent {
        val children = wrapper.children ?: return wrapper
        if (!isPassedThrough(wrapper, above)) return wrapper
        val before = out.size
        val handed = above.below(wrapper, isItem = keyword(parent, "Display") in ITEMS)
        val renamed = HashMap<String, String?>()
        val rest = children.map(above.force::of).mapNotNull { child ->
            when {
                !leaves(child, above.holdsFixed) && !besideWords(child, wrapper) || above.inSpace && staysFlat(child) || staysInLevel(child, handed) || staysFaded(child, handed) -> without(child, wrapper, handed, out)
                else -> {
                    val x = declares(child, INSETS_X)
                    val y = declares(child, INSETS_Y)
                    val place = if (x && y) null else StaticPlace(x = !x, y = !y, share = StaticShare.of(child, wrapper, listOfNotNull(handed.direction) + handed.inherited))
                    out += carrying(child, handed, place)
                    // A line names its children by name or by id (InlineRunPlan).
                    listOf(child.name, child.id).forEach { renamed[it] = place?.let { child.name + PLACE } }
                    place?.let { marker(child, it, wrapper) }
                }
            }
        }
        if (out.size == before) return wrapper
        return wrapper.copy(children = rest.ifEmpty { null }, runs = runs(wrapper.runs, renamed))
    }

    /** Does an absolute box in [c] belong to a box further out? */
    private fun isPassedThrough(c: IRComponent, above: Above): Boolean {
        val holdsFixed = above.holdsFixed
        if (CanvasRootHoist.establishesContainingBlock(c.properties) ||
            CanvasRootHoist.establishesTransformContainingBlock(c.properties)) return false
        // While it moves it contains them (PlacedInForce), and they move with it.
        if (above.force.moves(c)) return false
        // `display: none` has no boxes at all.
        if (keyword(c, "Display") == "NONE") return false
        // The box around a title over all columns is the multicol box, not its parent (css-multicol-1 §6).
        if (keyword(c, "ColumnSpan") == "ALL") return false
        // The multicol rule has its own lift, with the columns' static places.
        if (c.properties.any { it.type == "ColumnCount" || it.type == "ColumnWidth" }) return false
        val grouped = (CanvasRootHoist.establishesUnescapableClip(c.properties) ||
            c.properties.any { it.type == "MaskImage" && keyword(c, it.type) != "NONE" ||
                it.type == "MixBlendMode" && keyword(c, it.type) != "NORMAL" })
        if (grouped && holdsLeaving(c, holdsFixed)) PropertyTracker.markUnhandled(GROUPED_BREADCRUMB)
        return !grouped
    }

    /** Lifted into the space, the box would take part in it with its own depth: it stays in its wrapper, which is one flat plane. */
    private fun staysFlat(c: IRComponent): Boolean = c.properties.any { it.type in TRANSFORMS }.also {
        if (it) PropertyTracker.markUnhandled(SPACE_BREADCRUMB)
    }

    private val TRANSFORMS = setOf("Transform", "Translate", "Rotate", "Scale")

    private fun holdsLeaving(c: IRComponent, holdsFixed: Boolean): Boolean =
        c.children.orEmpty().any { leaves(it, holdsFixed) || holdsLeaving(it, holdsFixed) }

    /** Behind the words of a wrapper that is a stacking context, but above its ground: only the wrapper can draw that. */
    private fun staysInLevel(c: IRComponent, above: Above): Boolean =
        (above.level != null && (ItemPlacementExtractor.zIndex(c.properties) ?: 0) < 0).also {
            if (it && leaves(c, above.holdsFixed)) PropertyTracker.markUnhandled(LEVEL_BREADCRUMB)
        }

    /** A box that has its own animation or its own `opacity` cannot take over the fading of its wrapper. */
    private fun staysFaded(c: IRComponent, above: Above): Boolean = (above.fade != null &&
        (above.fadesTwice || c.properties.any { it.type == "AnimationName" } || opacityOf(c.properties) != 1f)).also {
            if (it && leaves(c, above.holdsFixed)) PropertyTracker.markUnhandled(FADE_BREADCRUMB)
        }

    private fun leaves(c: IRComponent, holdsFixed: Boolean): Boolean {
        val position = keyword(c, "Position")
        if (position != "ABSOLUTE" && !(holdsFixed && position == "FIXED")) return false
        return declares(c, INSETS_X) || declares(c, INSETS_Y)
    }

    /** [c] as a child of its containing block, which reads the merged list; the box itself is resolved in its shells. */
    private fun carrying(c: IRComponent, above: Above, place: StaticPlace?): IRComponent {
        var own = c.properties
        if (above.opacity != 1f) own = own.filter { it.type != "Opacity" } +
            IRProperty("Opacity", JsonObject(mapOf("alpha" to JsonPrimitive(above.opacity * opacityOf(c.properties)))))
        if (above.level != null && (ItemPlacementExtractor.zIndex(own) ?: 0) != above.level) own = own.filter { it.type != "ZIndex" } +
            IRProperty("ZIndex", JsonObject(mapOf("value" to JsonPrimitive(above.level))))
        above.fade?.let { fade -> own = own.filterNot { it.type.startsWith("Animation") } + fade }
        // The blocks in force are in [own] already; laid over once more they would undo what the wrappers added.
        val taken = own.filterNot { it in c.properties }.mapTo(HashSet()) { it.type }
        val media = if (taken.isEmpty()) c.media else c.media.map { b -> b.copy(properties = b.properties.filterNot { it.type in taken }) }
        return c.copy(properties = ComponentRenderer.mergeInherited(own, above.inherited), media = media, staticPlace = place,
            selectors = c.selectors.map { it.copy(properties = inState(it.properties, above)) },
            handedDown = above.shells.takeIf { it.isNotEmpty() }?.let { HandedDown(it, own) })
    }

    /** What a state of the box (`:active { opacity: .8 }`) says, with the share of the wrappers: it replaces what [carrying] wrote. */
    private fun inState(state: List<IRProperty>, above: Above): List<IRProperty> = state.mapNotNull { p ->
        when {
            p.type == "Opacity" && above.opacity != 1f ->
                IRProperty("Opacity", JsonObject(mapOf("alpha" to JsonPrimitive(above.opacity * opacityOf(listOf(p))))))
            p.type == "ZIndex" && above.level != null || p.type.startsWith("Animation") && above.fade != null -> null
            else -> p
        }
    }

    /** The box without size that stays. Where alignment puts it, [StaticShare] knows how much of the real box lies before that point. */
    private fun marker(c: IRComponent, place: StaticPlace, wrapper: IRComponent): IRComponent = IRComponent(
        id = c.id + PLACE, name = c.name + PLACE, staticPlace = place, _tag = c._tag,
        properties = if (amongWords(c, wrapper)) ON_A_LINE else c.properties.filter { it.type in KEPT_BY_MARKER } + NO_SIZE)

    /** Would [c] stand on a line with the words of [wrapper]? */
    private fun amongWords(c: IRComponent, wrapper: IRComponent): Boolean = InlineLevel.holds(c) &&
        wrapper.runs.orEmpty().let { runs -> runs.any { !it.text.isNullOrBlank() } && runs.any { it.child == c.name || it.child == c.id } }

    private val ZERO = JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(0)))

    private val NO_SIZE = listOf(IRProperty("Width", ZERO), IRProperty("Height", ZERO))

    /** The marker behind a word: a box of no size at the top of the line (LinePieces puts it there). */
    private val ON_A_LINE = listOf(
        IRProperty("Display", JsonPrimitive("INLINE_BLOCK")), IRProperty("VerticalAlign", JsonPrimitive("TOP"))) + NO_SIZE

    /** Are the children of [c] flex or grid items? */
    internal fun hasItems(c: IRComponent): Boolean = keyword(c, "Display") in ITEMS

    /** Is this the marker of a box that left? */
    fun isPlace(c: IRComponent?): Boolean = c?.id?.endsWith(PLACE) == true

    private val KEPT_BY_MARKER = setOf("Position", "Display", "AlignSelf", "JustifySelf", "Order",
        "GridRowStart", "GridRowEnd", "GridColumnStart", "GridColumnEnd")

    /** A line without the boxes that left it: `null` = gone, a name = the marker in its place. */
    private fun runs(runs: List<IRRun>?, renamed: Map<String, String?>): List<IRRun>? {
        if (runs == null || runs.none { it.child in renamed }) return runs
        val rest = runs.mapNotNull { run ->
            if (run.child == null || run.child !in renamed) run else renamed[run.child]?.let { run.copy(child = it) }
        }
        // Only words are left: they are the box's text, which it has already.
        return if (rest.none { it.child != null }) null else rest
    }

    /** Any inset of the axis that is not `auto`. */
    private fun declares(c: IRComponent, types: List<String>): Boolean = types.any { type ->
        val data = c.properties.lastOrNull { it.type == type }?.data ?: return@any false
        ValueExtractors.extractKeyword(data)?.lowercase() != "auto"
    }

    private fun opacityOf(properties: List<IRProperty>): Float =
        properties.lastOrNull { it.type == "Opacity" }?.let { ColorExtractor.extractOpacity(it.data) } ?: 1f

    private fun keyword(c: IRComponent, type: String): String? =
        (c.properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.contentOrNull?.uppercase()?.replace('-', '_')
}
