package com.styleconverter.runtime.lists

import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement

/**
 * Does a box generate a `::marker` from its OWN `display` — wave 30,
 * lane 3 (fix B1). BYTE-PARALLEL TWIN of
 * runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/lists/
 * ListItemMarkerGate.swift: same three predicates, same names, same
 * citations, so the two natives cannot drift on WHICH boxes get a marker.
 *
 * ## The defect this repairs (measured on the LIVE wave29-final section)
 * Both natives gated marker synthesis on the PARENT alone —
 * `ListStyleExtractor.uaMarkerDefault(parentTag) != null && childTag ==
 * "li"`. css-lists-3 §3.1 is explicit that the marker follows the BOX,
 * not the tag: "an element with `display: list-item` generates a
 * `::marker` pseudo-element". A `<div style="display:list-item">` — which
 * is exactly what `css-lists/change-list-style-position-002` and `-003`
 * are built from — therefore rendered with NO marker on either native
 * while the browser (and the web runtime, which just sets
 * `display:list-item` and lets Chromium generate the box) painted one.
 *
 * Ink columns of
 * tools/titan/runs/wave29-final/sections/css-lists/{screenshots,
 * android-screenshots}/wpt__css-lists__change-list-style-position-003.png:
 *
 * | rows      | web                              | Android / iOS |
 * |-----------|----------------------------------|---------------|
 * | 16–20     | outer border-top                 | outer border-top |
 * | 21–40     | **leading line box + disc @30-34**| — (absent)    |
 * | 41–45     | inner border-top                 | 21–25          |
 * | 46–65     | inner line box + `1.` @50-61     | 26–45 (`text`) |
 *
 * i.e. the whole inner box sits 20px — one line box — too high on both
 * natives, and neither marker is painted at all. min-SSIM 0.9314
 * (Android↔web) / 0.9317 (iOS↔web), the pair's only failing term.
 *
 * ## The placement this gate selects
 * The marker of a `display: list-item` box is that box's FIRST INLINE BOX
 * (css-lists-3 §3.1 first child + §3.5 inside). Its in-flow content on
 * all three runtimes is BLOCK-level — the web runtime renders `_text` through its own
 * placeholder node and the natives through `PlaceholderContent` /
 * `PlaceholderLabel` — so the marker can never share a line with it and
 * ends up owning a LEADING line box of its own. That is what web renders
 * above (`1.` on its own line, `text` on the next), and it is what the
 * natives must render to match. The browser REFERENCE puts `1. text` on
 * ONE line, because there the item's text is a real inline run. Since wave
 * 56 (R1) both natives do the same for an item that holds only text
 * (ListMarkerLinePlacement.sameLinePrefix); web still paints two lines.
 */
object ListItemMarkerGate {

    /**
     * The wire keywords of a list-item box (schema 02-values): `list-item`, and
     * `flow-root list-item`, the same box with a formatting context of its own
     * (css-display-3 §2) — accepted since wave 58 (L9 U5).
     */
    private val LIST_ITEM_KEYWORDS = setOf("list_item", "flow_root_list_item")

    /**
     * Is this box a list item BY ITS OWN `display` (css-lists-3 §3.1)?
     *
     * Last-wins over the property list, matching every other extractor in
     * this package: a later `Display` entry shadows an earlier one.
     * Accepts both wire spellings — the live v2 wire emits the
     * UPPER_SNAKE `"LIST_ITEM"`, a foreign producer tolerated by
     * schema/spec/05-versioning.md may emit the CSS `"list-item"`.
     */
    fun isListItemDisplay(properties: List<Pair<String, JsonElement?>>): Boolean {
        var listItem = false
        for ((type, data) in properties) {
            if (type != "Display") continue
            val keyword = ValueExtractors.extractKeyword(data) ?: continue
            listItem = keyword.lowercase().replace('-', '_').replace(' ', '_') in LIST_ITEM_KEYWORDS
        }
        return listItem
    }

    /**
     * Has an `<li>`'s OWN `display` taken its marker away — wave-52 closing
     * gate. css-lists-3 §3.1 attaches the `::marker` to the BOX ("an
     * element with `display: list-item`"), never to the tag, in BOTH
     * directions: wave 30 taught the natives that a `<div
     * style="display:list-item">` gets one ([isListItemDisplay]); this is
     * the mirror — an `<li>` the author made `display: block` (or `flex`,
     * `inline`, …) gets none. HTML §15.3.7 only gives `li` its `display:
     * list-item` as a UA DEFAULT, so an author declaration replaces it.
     *
     * Measured on the wave52-final gate, css-lists/
     * counter-reset-reversed-nested (`li { display: block }` + an authored
     * `li::before { content: counter(foo) ". " }`): both natives painted a
     * stray native `1.`…`5.` in front of the generated `12.`…`8.` — ink
     * columns 57–65 before the `::before` text at 73 (wave52-calib), and
     * once L6's outside hang landed the stray marker moved to 38–49. Web
     * and the reference paint no marker. The corpus's other carriers are
     * the four css-images/gradient/gradient-powerless-hue-* documents
     * (`li { display: flex }`).
     *
     * TRUE only for an authored `Display` that is not list-item: NO
     * `Display` entry is the UA default and keeps the marker (every other
     * `<li>` in the corpus), and `LIST_ITEM` keeps it explicitly. Last-wins
     * and both wire spellings, exactly as [isListItemDisplay]. The callers
     * are the parent-loop marker gates (ComponentRenderer's two
     * `isListParent` branches; `isListItem` on iOS), which let a BAKED
     * `meta.markerText` through first — the extractor only bakes a marker
     * the browser really generated.
     *
     * KNOWN GAP, unchanged: ListOrdinal still counts such an `<li>` as an
     * item, although css-lists-3 §4.6 increments `list-item` only on
     * list-item boxes. No corpus list MIXES the two kinds, so no ordinal is
     * observably wrong today.
     */
    fun displayTakesMarkerAway(properties: List<Pair<String, JsonElement?>>): Boolean {
        var takenAway = false
        for ((type, data) in properties) {
            if (type != "Display") continue
            val keyword = ValueExtractors.extractKeyword(data) ?: continue
            takenAway = keyword.lowercase().replace('-', '_').replace(' ', '_') !in LIST_ITEM_KEYWORDS
        }
        return takenAway
    }

    /**
     * The marker state a SELF-MARKING list item resolves, i.e. with no
     * list container to supply a UA default.
     *
     * The base is [ListStyleConfig]'s own default — `disc` / `outside`,
     * which are the INITIAL values of `list-style-type` and
     * `-position` (css-lists-3 §3.1). That is the right base here
     * precisely because there is no container: HTML §15.3.7's
     * `ul { list-style-type: disc }` / `ol { … decimal }` are declarations
     * on the CONTAINER element, and a `display: list-item` `<div>` matches
     * neither.
     *
     * @param properties the item's INHERITANCE-MERGED list — all three
     *   `list-style-*` longhands are "Inherited: yes" (css-lists-3 §3.1),
     *   so an ancestor's declaration legitimately reaches this box.
     */
    fun ownMarkerConfig(properties: List<Pair<String, JsonElement?>>): ListStyleConfig =
        ListStyleExtractor.extractListStyleConfig(
            properties.filter { ListStyleExtractor.isListStyleProperty(it.first) }
        )

    /**
     * Must this component paint its OWN leading marker line box?
     *
     * All four gates are load-bearing:
     *
     * - `display: list-item` — the css-lists-3 §3.1 rule itself.
     * - `sourceTag != "li"`. An `<li>` under a list container is ALREADY
     *   served by the parent-loop marker path
     *   (`ComponentRenderer.RenderListItemMarker` on Compose,
     *   `markerPlacement` on iOS), and the live wire puts `display:
     *   list-item` on those too (`change-list-style-type-002`,
     *   `add-inline-child-after-marker-001/002`,
     *   `change-list-style-position-001` all carry it on the `li`), so
     *   without this gate every one of them would paint TWO markers.
     *   KNOWN GAP, unchanged by this lane: an `<li>` whose parent is NOT a
     *   list container still gets no marker on either path — no document
     *   in the corpus has that shape.
     * - `position == INSIDE` only. css-lists-3 §3.5 puts an `outside`
     *   marker in the item's MARGIN area, left of the border box — a
     *   LEADING LINE BOX is the `inside` geometry and would instead push
     *   the item's whole content down by a line the browser does not have.
     *   MEASURED, which is why this is a gate and not a TODO — and stated
     *   here as measured, because an earlier draft of this comment got the
     *   fixture wrong: `change-list-style-position-002` is three NESTED
     *   `display: list-item` boxes of which only the INNERMOST declares
     *   `list-style-position: inside` (per-test IR:
     *   tools/titan/runs/wave29-final/sections/css-lists/per-test-ir/
     *   wpt__css-lists__change-list-style-position-002.json — the outer
     *   two carry no position at all, i.e. the initial `outside`). So the
     *   gate DOES fire on that innermost box; that is the correct §3.2
     *   answer for an `inside` marker and it is measurably small — the
     *   wave-30 skeptic's A/B bounds that single firing at ~0.0002 SSIM
     *   (0.9951 against the pre-gate 0.9953). What the gate protects is
     *   the OUTER two: the reference hangs their markers LEFT of the
     *   border box (ink columns 39/57/… against a content edge at 56), so
     *   emitting a leading line box for them WOULD be a real regression.
     *   The document's live wave29-final scores, for the record, are
     *   0.9998 iOS↔Android / 0.9953 iOS↔web / 0.9953 Android↔web — not
     *   the "1.0000 / 1.0000 / 0.9992" previously claimed here.
     *   The margin-area hang is the still-deferred B-RC3 part 3 geometry
     *   already documented at both renderers' marker branches.
     * - a non-empty marker string — `list-style-type: none` generates NO
     *   marker box at all (css-lists-3 §3.1), so the content must start at
     *   the item's own content edge.
     */
    fun rendersOwnLeadingMarker(
        sourceTag: String?,
        properties: List<Pair<String, JsonElement?>>
    ): Boolean {
        if (!isListItemDisplay(properties)) return false
        if (sourceTag?.lowercase() == "li") return false
        val config = ownMarkerConfig(properties)
        if (config.listStylePosition != ListStylePosition.INSIDE) return false
        return ownMarkerText(properties).isNotEmpty()
    }

    /**
     * The `outside` half of [rendersOwnLeadingMarker], wave 58 (L9 U5): this box
     * is a list item by its own `display` and its marker hangs before its border
     * edge. The conditions that need the whole component (clip, `::marker`
     * content, margins) are OwnOutsideMarker's.
     */
    fun hangsOwnMarker(
        sourceTag: String?,
        properties: List<Pair<String, JsonElement?>>
    ): Boolean {
        if (!isListItemDisplay(properties)) return false
        if (sourceTag?.lowercase() == "li") return false
        if (ownMarkerConfig(properties).listStylePosition != ListStylePosition.OUTSIDE) return false
        return ownMarkerText(properties).isNotEmpty()
    }

    /**
     * The marker string a self-marking list item paints.
     *
     * KNOWN GAP (documented, not a silent fallthrough): the ordinal is
     * always 1. css-lists-3 §4 increments the `list-item` counter once per
     * list item in document order, so a RUN of sibling `display:list-item`
     * boxes should read 1, 2, 3 — reaching that number needs the sibling
     * index at this call site, which the own-marker path (emitted from
     * INSIDE the item's own content, not from its parent's children loop)
     * does not have. Both corpus documents that reach this path
     * (`change-list-style-position-002` / `-003`) nest their list items
     * rather than making them siblings, so every marker there IS the
     * first of its list and the number is correct.
     */
    fun ownMarkerText(properties: List<Pair<String, JsonElement?>>): String =
        ListStyleApplier.getMarker(0, ownMarkerConfig(properties))
}
