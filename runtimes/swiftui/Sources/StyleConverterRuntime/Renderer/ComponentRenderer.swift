//
//  ComponentRenderer.swift
//  StyleConverterTest
//
//  Recursive SwiftUI renderer: IRComponent → View.
//
//  Picks the right layout container based on `Display` / `FlexDirection`, then
//  applies the rest of the style via StyleBuilder + .applyStyle(). Children
//  render recursively; leaves fall back to a placeholder label showing the
//  component's name.
//

import SwiftUI

// public: this is the package's primary product surface — the harness
// (CaptureCanvas, ComponentGallery) and any SDUI consumer instantiate it
// to turn an IRComponent into a SwiftUI view.
public struct ComponentRenderer: View {
    /// The box of the tree, in its base style.
    private let treeBox: IRComponent
    /// The box as its states and media blocks have it now (wave 61, LengthsInForce).
    var component: IRComponent { treeBox.meta?.written?.around == nil ? treeBox : inForce(componentState) }
    @State private var inForceOnce = InForceOnce()
    /// False for a `display: contents` element (see FieldsetBox).
    private let hasOwnBox: Bool

    // Fidelity wave 1 — grid stretch injection. css-align-3 §9: a grid
    // item whose block size is `auto` and whose align-self resolves to
    // stretch fills its row track. The parent grid computes the row
    // height statically (explicit grid-template-rows) and passes it via
    // this environment slot; we fold it into SizeConfig BEFORE the style
    // chain so the child's own background/border paint at the stretched
    // height (an outer .frame can't reach the child's paint chain).
    @Environment(\.gridStretchHeight) private var gridStretchHeight

    /// Wave 60: this box is as high as its row proposes (FillsLine).
    @Environment(\.fillsLine) private var fillsLine
    /// Wave 60: this text is as wide as the widest box beside it (HuggedColumn).
    @Environment(\.fillsColumn) private var fillsColumn

    // Fidelity wave 2 — column-flex analogue of gridStretchHeight:
    // css-flexbox-1 §8.3 stretch on the INLINE axis. A column-flex
    // parent with a definite width publishes its content width here for
    // children whose align resolves to stretch and whose width is auto;
    // folded into SizeConfig below so the child's own paint chain
    // (background/borders) covers the stretched width.
    @Environment(\.flexStretchWidth) private var flexStretchWidth

    // Fidelity wave 3 — containing-block width channel (css-sizing-3
    // §5.1). Parents with a statically-definite width publish their
    // CONTENT-BOX width here; this component resolves its own percent
    // width against it (threaded into SpacingContext below) instead of
    // against the capture canvas. Nil → canvas fallback (root
    // components, children of fit-content parents). See
    // ContainingBlock.swift for the full rationale.
    @Environment(\.containingBlockWidth) var containingBlockWidth
    /// Wave 58 (L3 U1): where an outer multicol's column edges cut this box.
    /// The direction of the box around this one (its own applies inside applyStyle).
    @Environment(\.layoutDirection) private var outerDirection
    @Environment(\.multicolNestedCuts) private var multicolNestedCuts

    // Wave 9 — the HEIGHT twin of the channel above (CSS 2.1 §10.5):
    // parents with a statically-definite height publish a basis here so
    // percent heights (notably `height: 100%` on absolutely-positioned
    // children, css-position-3 §3.1) can resolve. Nil → indefinite →
    // percent heights keep degrading to auto (the ScrollView rationale
    // documented in SizeApplier). See ContainingBlock.swift.
    @Environment(\.containingBlockHeight) var containingBlockHeight
    // Wave 58 (L1): handed through by an inline box (RelativeInsetBasis).
    @Environment(\.relativeInsetBasis) var relativeInsetBasis
    // Wave 57 (L5 U6): where the parent makes a vertical line wrap.
    @Environment(\.verticalWrapLimit) private var verticalWrapLimit
    /// Wave 58 (L5 U1): the nearest scroll container's height (VerticalLineLimit).
    @Environment(\.verticalScrollerLimit) private var verticalScrollerLimit
    // Wave 47 (lane Z2) — true only inside a MODELED vertical flow (the
    // block-flow seam's content / a vertical multicol fragment column);
    // gates the vertical fill folds in the style closure so every frozen
    // horizontal-tb path keeps its pre-Z2 fills (the key's doc in
    // VerticalBlockFlowLayout.swift).
    @Environment(\.verticalFlowScopeZ2) private var verticalFlowScopeZ2
    // Wave 56 (L16 U3) — set to this component's id when its parent placed it
    // at a vertical container's block start (VerticalBlockStartChild).
    @Environment(\.verticalBlockStartOwner) private var verticalBlockStartOwner

    // Lane IOS-COLLAPSE — the CSS 2.1 §8.3.1 margin-collapse channel:
    // a BLOCK parent statically folds its children's vertical margins
    // (sibling max() collapse + first/last hoist-through) and sends each
    // child its USED top/bottom here; the child folds them into its
    // MarginConfig below so its own MarginApplier paints the collapsed
    // values. Nil = no plan (root, non-block parent, ineligible margins)
    // → declared margins apply untouched. See MarginCollapse.swift.
    @Environment(\.marginCollapseOverride) private var marginCollapseOverride
    // Wave 26 (lane RES residual 3a) — the id of the ONE component whose
    // §8.3.1 hoist band the HOST owns (the composed root stack folds it into
    // its gaps instead). nil everywhere else; see HoistBandSuppressedForKey.
    @Environment(\.hoistBandSuppressedFor) private var hoistBandSuppressedFor
    // Wave 42 (lane W5) — the CSS 2.2 §9.5.2 clearance scope plan, set by
    // an ANCESTOR scope-root block container (see ClearanceZeroFlow.swift).
    // Read here for the inherit-or-resolve decision in clearanceScopePlan;
    // consumption is id-keyed so a plan flowing past its scope is inert.
    @Environment(\.floatClearancePlan) private var floatClearancePlan

    // TITAN Round 4 (GAP 1, WIDTH half) — the composed-WPT block-flow
    // fill-width channel (WPTCaptureMode.swift). nil everywhere but the
    // composed canvas, which publishes the 358px content-box width on its
    // stacked ROOTS so an auto-width block box paints full-bleed like the
    // browser-ref (the iOS analogue of web's WPT width:auto carve-out). We
    // fold it into SizeConfig below (same path as flexStretchWidth) and
    // reset it to nil for our children so block-fill stays root-scoped.
    @Environment(\.wptBlockFlowFillWidth) var wptBlockFlowFillWidth

    // Fidelity wave 1 — CSS text inheritance channel. The converter
    // flattens no cascade, so a parent's font-size/family/weight/
    // letter-spacing/text-align never reached child renders on iOS while
    // the web reference inherits them natively (inheritance-typography
    // IT_* trees). Parents publish their inheritable declarations here;
    // we merge them UNDER the component's own (own always wins) before
    // building the style, then re-publish the merged set for
    // grandchildren — reproducing the transitive chain. Mirrors the
    // Android LocalInheritedProperties channel 1:1.
    @Environment(\.inheritedTextProperties) var inheritedTextProperties
    // Wave 57 (lane L3) — the lines the parent handed down.
    @Environment(\.propagatedDecorations) var propagatedDecorations

    // Wave 6 (#32) — custom-property scope channel. Parents publish
    // their MERGED VariableStore (their own `variables` map layered
    // over their inherited chain); this component layers its own map on
    // top before resolving var() references (css-variables-1 §2:
    // custom properties inherit like any other inherited property).
    @Environment(\.cssVariables) private var inheritedVariables

    // Wave 6 (#39) — host-published surface geometry. Replaces the
    // hardcoded 390×844 capture-canvas numbers inside SpacingContext:
    // the harness pins its capture frame, a real app publishes its own
    // window. nil keeps the legacy defaults (see StyleViewport.swift).
    @Environment(\.styleViewport) var styleViewport

    // Wave 7 (#33/#34) — dynamic-styling inputs. The platform dark-mode
    // signal drives BOTH prefers-color-scheme buckets and light-dark()
    // values (spec 06 §4: one surface, one scheme answer)…
    @Environment(\.colorScheme) private var platformColorScheme
    // …the spec 06 §6 forced-state set arrives from the host (the
    // capture harness's -forceState launch argument)…
    @Environment(\.forcedStyleStates) private var forcedStyleStates
    // …and `:disabled` reads SwiftUI's .disabled() propagation channel
    // directly (spec 06 §2: the host supplies the flag).
    @Environment(\.isEnabled) private var isEnabled

    // Wave 7 (#33) — real interaction state, written by the
    // InteractionBridge listeners attached in body (only when this
    // component carries a selector bucket needing them). @State keeps
    // view identity stable across restyles (spec 06 §5).
    @State private var isHovered = false
    @State private var isPressed = false
    // Focus rides SwiftUI's own focus system (spec 06 §2 `focus`).
    @FocusState private var isFocused: Bool

    // WPT reftest capture parity — an ambient host flag (WPTCaptureMode.swift),
    // same shape as styleViewport/styleKeyframes. Default false = product +
    // every committed baseline unchanged; the harness inbox/WPT capture path
    // turns it ON so the SYNTHESIZED component-name placeholder is dropped for
    // nameless-empty leaves (browser-ref parity). Real text still renders.
    // Mirrors the web harness's ?wpt=1 WPT_MODE empty-visible-text path.
    @Environment(\.wptCaptureMode) var wptCaptureMode
    /// Wave 59 (L4): which backdrop pass draws this (BackdropPass.swift).
    @Environment(\.backdropPass) private var backdropPass
    /// Wave 58 (L48) — device pixels per point, for BorderPixelSnap.
    @Environment(\.displayScale) private var displayScale
    /// Wave 60: an app's page has the screen's pixels, a test picture its own.
    @Environment(\.stylePageMetrics) private var stylePageMetrics

    /// Wave 57 (L9 U5): some ancestor is a list (UABlockEdgeContext.insideList).
    @Environment(\.insideList) var insideList
    /// Wave 62: this view only holds the place of a box that is drawn later (PaintedLater).
    @Environment(\.isOnlyMeasured) private var isOnlyMeasured
    /// Wave 63 — what a sticky box needs to know of the page; nil on a page without one.
    @Environment(\.stickyAround) var stickyAround
    @Environment(\.pageReach) var pageReach
    @Environment(\.stickyMarker) private var stickyMarker
    /// Set in a second copy of a block, of which only some boxes are seen.
    @Environment(\.stickyGhost) var stickyGhost
    /// Wave 62: the room of a box at its static place, when that is less than its containing block (StaticPlaceShift).
    @Environment(\.staticRoom) private var staticRoom
    // Wave 60: the floats beside this block (ComponentRendererFloats).
    @Environment(\.floatBand) var floatBand
    @Environment(\.floatReport) var floatReport
    /// The floats of this block as they were solved last (FloatFlowMemo).
    @State var floatMemo = FloatFlowMemo()

    // Wave 38 (lane N1) — "my subtree is packed by the inline atom flow"
    // (InlineAtomBlockLayout.swift). The run packer already gives each atom
    // its §10.8 line box and row-baseline slot, so the UA-widget mount hook
    // must NOT add the block-context lead there; false (the default) means
    // a lone, block-stacked widget that does need it.
    @Environment(\.inlineAtomRunMember) private var inlineAtomRunMember
    /// Wave 56 (R1) — the marker the enclosing list handed to ONE of its items
    /// (ListMarkerLinePlacement); every other box compares ids and ignores it.
    @Environment(\.handedListMarker) private var handedListMarker

    // Wave 34 (lane T) — the enclosing TABLE box's used `border-spacing`
    // (CSS 2.1 §17.6.1). Declared on the table, but SPENT by the row it
    // encloses (between its cells) and by the table itself (its outer
    // band + between its rows), so it travels one level down as ambient
    // state. Nil outside any table. See TableSeparatedLayout.swift.
    @Environment(\.tableBorderSpacing) private var tableBorderSpacing
    // Wave 52 lane L8 (M-E) — css-tables-3 §3.2: the enclosing table's
    // cell id → column width map (TableBoxTree.cellColumnWidths), published
    // by the TABLE below and folded by each cell into an unset min-width.
    @Environment(\.tableCellColumnWidths) private var tableCellColumnWidths
    /// Wave 57 (L6 U4) — the enclosing vertical table's flow, for its rows.
    @Environment(\.verticalTableFlow) private var verticalTableFlow

    // Wave 8 (#35) — motion inputs. The document keyframes map arrives
    // from the host (spec 07 §1.2 — @keyframes are document-scoped)…
    @Environment(\.styleKeyframes) var styleKeyframes
    // …and the spec 07 §5 pinned capture clock: non-nil = evaluate every
    // animation at absolute second t, paused (CAPTURE_ANIMATION_TIME).
    @Environment(\.animationCaptureTime) private var animationCaptureTime

    // Wave 8 — the live animation clock's zero point: this component's
    // mount. CSS starts an animation when it first applies to an element
    // (css-animations-1 §5.1), which for the render tree is view mount.
    @State private var appearDate = Date()
    // Wave 8 — transition flip tracking (spec 07 §4): the pre-flip
    // interaction state (to re-run the pure StateResolver fold for the
    // "old" effective list) and the in-flight snapshot the blend runs
    // against. Both stay nil for the whole static corpus — the motion
    // body branch is gated on hasMotion below.
    @State private var lastInteractionState: ComponentState? = nil
    @State private var transitionSnapshot: TransitionSnapshot? = nil
    /// Wave 60: the last answer of `resolvedProperties` (ResolvedOnce).
    @State private var resolvedOnce = ResolvedOnce()

    /// One in-flight transition: the OLD effective declarations (the
    /// blend's from-side) and the flip instant (elapsed-time zero).
    private struct TransitionSnapshot {
        let base: [IRProperty]
        let startedAt: Date
    }

    /// The spec 06 §4 evaluation environment: render-SURFACE width (the
    /// host-published styleViewport — the capture canvas / app window,
    /// never the device screen; 390 = the legacy canvas default) plus
    /// the platform scheme signal.
    var mediaEnvironment: MediaQueryEvaluator.Environment {
        MediaQueryEvaluator.Environment(
            surfaceWidthPx: styleViewport?.width ?? 390.0,
            prefersDark: platformColorScheme == .dark)
    }

    /// The box of the tree while `state` holds. Most have no block that changes the font and are what they are.
    private func inForce(_ state: ComponentState) -> IRComponent {
        guard let written = treeBox.meta?.written else { return treeBox }
        let surface = mediaEnvironment
        let key = InForceOnce.Key(written: written, children: treeBox.children?.count ?? 0, state: state, surface: surface)
        return inForceOnce.value(for: key) {
            LengthsInForce.of(treeBox) { StateResolver.holding($0, state: state, environment: surface) }
        }
    }

    /// This component's interaction-state snapshot for StateResolver —
    /// real bridge flags plus the host's forced set.
    private var componentState: ComponentState {
        ComponentState(hovered: isHovered, pressed: isPressed,
                       focused: isFocused, disabled: !isEnabled,
                       // No generic checkable analogue on iOS (spec 06
                       // §2 "checked-if-cheap") — forced-only.
                       checked: false,
                       forced: forcedStyleStates)
    }

    /// Wave 7 — the component's OWN declarations after the spec 06 §3
    /// fold (base → active media buckets → active selector buckets,
    /// wire order, last writer wins) and the light-dark() rewrite.
    /// Bucket-free components return `component.properties` untouched.
    private var effectiveProperties: [IRProperty] {
        effective(for: componentState)
    }

    /// Wave 8 — the same §3 fold parameterized by interaction state:
    /// the transition driver re-runs it with the PRE-flip state to get
    /// the blend's from-side (StateResolver is pure, so old and new
    /// effective lists are both exactly reproducible).
    private func effective(for state: ComponentState) -> [IRProperty] {
        let component = inForce(state)
        // §3 layering against the given state + live environment.
        let layered = StateResolver.resolve(base: component.properties,
                                            selectors: component.selectors,
                                            media: component.media,
                                            state: state,
                                            environment: mediaEnvironment,
                                            componentName: component.name)
        // css-color-5 light-dark() arms resolve against the same scheme
        // signal — buckets may introduce light-dark values, so this
        // pass runs on the layered output.
        return LightDarkResolver.resolve(layered,
                                         prefersDark: mediaEnvironment.prefersDark)
    }

    /// Wave 8 — the effective list with any IN-FLIGHT transition blended
    /// in (spec 07 §4): after a state flip, tier properties interpolate
    /// old → new over transition-duration/-delay/-timing. `now == nil`
    /// (no motion clock — the whole static corpus) short-circuits to the
    /// plain effective list, allocation-identical to pre-wave-8.
    private func motionEffectiveProperties(now: Date?) -> [IRProperty] {
        // DECLARED mid-capture flip (spec 07 §4 + §5).
        //
        // A transition's timeline zero is the base→forced flip. On iOS
        // that flip cannot be OBSERVED during a capture: ImageRenderer is
        // one synchronous layout+draw over a freshly built view graph per
        // component (ScreenshotManager.render → ImageRenderer(content:)),
        // so `@State` re-initialises, `transitionSnapshot` is nil, and
        // `.onChange(of: componentState)` can never fire. Rendering base
        // then forced in two passes does not help — pass B is a new tree
        // that mounts already-forced, which is the same bug twice.
        //
        // So the origin is DECLARED rather than observed: with a pinned
        // clock and a forced state, the pre-flip list is exactly
        // `effective(for:)` with the forced set removed. StateResolver is
        // pure (see effective(for:) above), so that list is reproducible
        // without having rendered it.
        //
        // This mirrors the keyframe rule at :413 — a pinned t wins over
        // any wall clock — and reuses the same TransitionResolver.blend
        // the live path calls, so the interpolation maths is shared and
        // already unit-pinned.
        //
        // HONEST LIMIT: the live TRIGGER path (transitionSnapshot +
        // .onChange) stays unexercised by capture. The blend is covered;
        // the flip DETECTION is not. Recorded in docs/DYNAMIC_CAPTURE.md
        // rather than left for a green row to imply otherwise.
        if !forcedStyleStates.isEmpty, let captureT = animationCaptureTime {
            var origin = componentState
            origin.forced = []
            return TransitionResolver.blend(from: effective(for: origin),
                                            to: effectiveProperties,
                                            elapsedSeconds: captureT,
                                            componentName: component.name).properties
        }
        guard let now = now, let snap = transitionSnapshot else {
            return effectiveProperties
        }
        return TransitionResolver.blend(from: snap.base,
                                        to: effectiveProperties,
                                        elapsedSeconds: now.timeIntervalSince(snap.startedAt),
                                        componentName: component.name).properties
    }

    /// The component's declarations with the parent's inheritable text
    /// properties merged underneath (css-cascade-4 inheritance).
    /// Wave 7: `own` is the state/media-RESOLVED list, so an active
    /// bucket's values flow into extraction and into the inheritance
    /// channel republished to children exactly like base declarations.
    private var mergedProperties: [IRProperty] {
        mergedProperties(now: nil)
    }

    /// Wave 8 — clock-parameterized variant: the transition blend runs
    /// UNDER the inheritance merge so blended values extract exactly
    /// like base declarations. nil clock = byte-identical legacy path.
    /// Lane IOS-TEXT (color channel): `color: currentColor` computes to
    /// `inherit` (css-color-4 §7.3), so the own declaration is dropped
    /// BEFORE the merge — the ancestor's Color then flows in and every
    /// merged-list consumer (glyph color, border/outline currentColor)
    /// resolves against it instead of the placeholder contrast pick.
    private func mergedProperties(now: Date?) -> [IRProperty] {
        // Wave 52 (lane L11) — the ORDER-AWARE `all` reset, run FIRST on
        // the OWN list and the inherited channel kept apart (twin of
        // Compose global/AllReset.kt; replaces the wave-18 post-merge
        // drop-everything): css-cascade-4 §6.4 makes declarations AFTER
        // `all` win over it (`all: initial; color: green` computes green —
        // all-prop-initial-color painted black under the old drop), §3.1
        // exempts `direction` / `unicode-bidi`, and §7.3 decides the
        // channel per keyword (`initial` drops it, `inherit` / `unset` /
        // `revert*` keep it) — a decision the old post-merge position
        // could not make. Identity for every All-free list. Note: an
        // unboxed `display:contents` element never reaches here with All
        // (the RC6 strip in init removes non-inherited declarations
        // first), matching Compose's evaluation order.
        //
        // Wave 25 (lane LF follow-up) — the UA `list-style-type` rule runs
        // HERE, the last point that still holds the element's OWN list and
        // the inherited channel separately. On a list container with no
        // own declaration, `ul { list-style-type: disc }` / `ol { … decimal }`
        // (HTML §15.3.7) is a declaration ON the element, so it beats any
        // ancestor value — css-cascade-4 §4.3 consults inheritance only
        // when the cascade produced nothing. Returns its input unchanged
        // for every non-container and every own-declaring container, so no
        // committed capture moves. See ListStyleUaRule for the full
        // argument and the nested-list KNOWN GAP.
        // Hoisted: the UA rule needs the element's OWN list, which the
        // merge below also consumes — evaluating the transition blend
        // twice would be pure waste.
        //
        // Wave 40 (lane T7) — the SECOND tag-keyed UA rule, at the same
        // cascade step and for the same css-cascade-4 §4.3 reason: the UA
        // sheet's `h1…h6 { font-size: <n>em; font-weight: bold }` and
        // `sub, sup { font-size: smaller }` are declarations ON the element,
        // so they beat the inherited body face and lose to the author's own.
        // Web never needed a twin (Chromium applies its own html.css to the
        // real `<h3>` the harness renders), which is exactly why the web
        // column passes cells iOS fails — see UAElementFontRule for the two
        // ref-pixel measurements and the named gaps. Returns its input
        // unchanged for every untagged component and every tag outside the
        // table, so the whole 327-pair baseline is byte-identical.
        let reset = GlobalExtractor.applyingAllReset(own: motionEffectiveProperties(now: now),
                                                     inherited: inheritedTextProperties)
        // The UA tag rules and the merge below all read the POST-reset own
        // list (identical to the old list for every All-free element).
        let ownProperties = reset.own
        // Hoisted (the wave-54 held seam-2's hoist, verbatim): the UA
        // margin step below reads the same PRE-UA merged list the font
        // rule corrects — its em base is the UA-cascade face.
        let mergedPreUA = ListStyleUaRule.apply(
            sourceTag: component.meta?.sourceTag,
            own: ownProperties,
            merged: InheritedText.merge(
                own: InheritedText.resolvingCurrentColorOnColor(ownProperties),
                inherited: reset.inherited))
        let fontProperties = UAElementFontRule.apply(
            sourceTag: component.meta?.sourceTag,
            own: ownProperties,
            merged: mergedPreUA,
            // Wave 55 (lane L4, U2-ios; the wave-54 held seam): the heading
            // half stands down only for a heading whose children would still
            // paint STACKED — a host whose `meta.runs` FOLD into one paragraph
            // (the wave-44/45 inline flow) takes the 2em face like a leaf
            // does. The wave-40 all-children stand-down was measured on the
            // pre-fold stacked render (UAElementFontRule.headingAppliesTo);
            // UAHeadingFoldGate carries the re-measured cells. sup/sub are
            // unaffected.
            hasElementChildren: UAHeadingFoldGate.standsDown(
                component: component,
                inFlowChildren: inFlowChildren,
                mergedPreUA: mergedPreUA) && !(wptCaptureMode && UAElementFontRule.isBold(forTag: component.meta?.sourceTag)))
        // Wave 55 (lane L4, U1-ios) — the THIRD tag-keyed UA step: an
        // OUT-OF-FLOW h1…h6 takes its UA `margin-block` (HTML §15.3, .67em
        // for h1) over its UA-cascade face. MarginCollapsePlanner bails on
        // an out-of-flow child and ComposedRootStack serves roots only, so a
        // NESTED abspos heading had none; CSS 2.1 §10.6.4 puts its static
        // position at the margin edge, so the two longhands it appends paint
        // like any declared margin on the overlay child. Author edges win
        // (css-cascade-4 §6.1); identity outside WPT capture.
        return UAPositionedHeadingMargin.apply(sourceTag: component.meta?.sourceTag,
                                               own: ownProperties,
                                               preUA: mergedPreUA,
                                               merged: fontProperties,
                                               enabled: wptCaptureMode)
    }

    /// Wave 9 (#37) — true when the merged list's `Color` arrived ONLY
    /// through the inheritance channel (no own declaration, buckets
    /// included). Gates the LEAF PlaceholderLabel color back to the
    /// contrast pick for web parity: the reference placeholder span
    /// always pins its own color, so DOM inheritance never reaches leaf
    /// placeholder glyphs on web. Mirrors Android's colorIsInheritedOnly
    /// + LocalColorIsInheritedOnly pair.
    /// Wave 57 (L5 U4): WPT capture DOES paint it — see InheritedInk.
    private var colorIsInheritedOnly: Bool {
        let inheritedOnly = inheritedTextProperties.contains { $0.type == "Color" }
            && !effectiveProperties.contains { $0.type == "Color" }
        return InheritedInk.withheld(inheritedOnly: inheritedOnly, wptCapture: wptCaptureMode,
                                     sourceTag: component.meta?.sourceTag)
    }

    /// Wave-5 gate follow-up — `color: currentColor` declared with NO
    /// ancestor Color to resolve against (see
    /// InheritedText.currentColorBottomsOut). The label then paints the
    /// runtime default text color (web-harness body `#eee`, opaque)
    /// instead of the 70%-alpha contrast pick the device gate measured
    /// diverging (0.856). Reads the same effective/inherited lists as
    /// colorIsInheritedOnly above so the two gates stay in one frame.
    private var currentColorBottomsOut: Bool {
        InheritedText.currentColorBottomsOut(own: effectiveProperties,
                                             inherited: inheritedTextProperties)
    }

    /// Does any selector bucket resolve to `condition` at runtime v1?
    /// Gates the InteractionBridge listeners so ONLY selector-carrying
    /// components pay for input tracking.
    private func wantsCondition(_ condition: String) -> Bool {
        component.selectors?.contains {
            StateResolver.normalize($0.condition) == condition
        } ?? false
    }

    /// This element's full custom-property scope: own definitions
    /// shadowing the slot-parent chain (css-variables-1 §2 nearest-wins).
    var mergedVariables: VariableStore {
        VariableStore.merge(inherited: inheritedVariables,
                            own: component.variables)
    }

    /// Wave 6 — the inheritance-merged declarations with every dynamic
    /// value RESOLVED: var() references substituted from the scope
    /// chain (§2.3, guaranteed-invalid ⇒ dropped = unset) and preserved
    /// calc()/relative expressions evaluated against the wave-3
    /// containing-block channel + the inheritance channel's font size.
    /// Static declarations pass through byte-identical, so variable-free
    /// fixtures render exactly as before.
    var resolvedProperties: [IRProperty] {
        guard wptCaptureMode, transitionSnapshot == nil,
              component.selectors?.isEmpty != false, component.media?.isEmpty != false else { return resolvedProperties(now: nil) }
        let key = ResolvedOnce.Key(id: component.id, properties: component.properties, children: component.children?.count ?? 0,
                                   inherited: inheritedTextProperties, variables: component.variables,
                                   inheritedVariables: inheritedVariables, containingWidth: containingBlockWidth,
                                   containingHeight: containingBlockHeight,
                                   viewport: styleViewport, insideList: insideList,
                                   dark: mediaEnvironment.prefersDark, tag: component.meta?.sourceTag)
        return resolvedOnce.value(for: key) { resolvedProperties(now: nil) }
    }

    /// The PARENT's computed font size, read from the inheritance channel
    /// (the parent publishes resolved pixels); 16 at the root.
    private var inheritedFontSizePx: CGFloat {
        inheritedTextProperties
            .last(where: { $0.type == "FontSize" })
            .flatMap { ValueExtractors.extractPx($0.data) }
            .map { CGFloat($0) } ?? 16
    }

    /// The declaration behind that size (FontSizeOrigin).
    private var inheritedFontSize: IRValue? {
        inheritedTextProperties.last(where: { $0.type == "FontSize" })?.data
    }

    /// Wave 57 (L9 U2) — what the ancestors contribute to this element's own
    /// UA block margins; both collapse-plan calls pass it.
    var blockEdgesAbove: UABlockEdgeContext {
        UABlockEdgeContext(fontSizePx: inheritedFontSizePx, insideList: insideList)
    }

    /// Wave 8 — clock-parameterized variant of the wave-6 resolution
    /// chain (transition blend rides underneath via mergedProperties).
    /// Inheritance PUBLICATION to children intentionally keeps reading
    /// the nil-clock list: animated values do not flow into the
    /// inheritance channel at motion runtime v1 (documented limitation —
    /// the motion fixtures animate leaf boxes only).
    private func resolvedProperties(now: Date?) -> [IRProperty] {
        // em/rem base: the PARENT's computed font size.
        let inheritedFs = Double(inheritedFontSizePx)
        // calc() bases — same geometry the style chain itself uses:
        // host viewport (#39, legacy 390×844 when unpublished) and the
        // wave-3 containing block (root fallback mirrors
        // SpacingContext.containingBlockWidth exactly).
        var ctx = CalcEvaluator.EvalContext()
        ctx.viewportWidth = styleViewport?.width ?? 390.0
        ctx.viewportHeight = styleViewport?.height ?? 844.0
        ctx.percentBasisPx = containingBlockWidth.map(Double.init)
            ?? styleViewport?.rootContainingBlock
            ?? (ctx.viewportWidth - 32)
        let resolved = DynamicValueResolver.resolve(properties: mergedProperties(now: now),
                                                    variables: mergedVariables,
                                                    calc: ctx,
                                                    inheritedFontSizePx: inheritedFs,
                                                    inheritedFontSize: inheritedFontSize,
                                                    heightBasisPx: containingBlockHeight.map(Double.init),
                                                    isPage: wptCaptureMode)
        // Wave 58 (L6) — flow-relative borders on the sides of the writing mode.
        // Wave 59 (L5 U1): `line-height: normal` of `system-ui` is the system font's.
        return wptCaptureMode ? FlowBorderSides.physical(SystemUiLine.apply(resolved, enabled: true)) : resolved
    }

    /// Wave 8 — THE style-chain input at motion runtime v1: the resolved
    /// chain with the keyframe-animation overlay applied at clock time t
    /// (spec 07 §2/§3). Precedence mirrors the CSS cascade origins:
    /// transitions blend inside the chain (mergedProperties), keyframe
    /// animations overlay LAST (the animation origin sits above author
    /// styles, css-cascade-5 §6.2). Keyframe-free documents and nil-clock
    /// renders return the resolved list untouched.
    private func displayProperties(now: Date?) -> [IRProperty] {
        let resolved = resolvedProperties(now: now)
        guard let kf = styleKeyframes, !kf.isEmpty else { return resolved }
        // Clock selection (spec 07 §5): the pinned capture time WINS over
        // everything (including play-state paused — the resolver handles
        // that composition); a live clock counts from view mount; no
        // clock at all (hasMotion false but keyframes present — e.g. a
        // dangling name) evaluates the initial frame at t = 0.
        let t: Double
        let pinned: Bool
        if let cap = animationCaptureTime {
            t = cap; pinned = true
        } else if let now = now {
            t = max(0, now.timeIntervalSince(appearDate)); pinned = false
        } else {
            t = 0; pinned = false
        }
        return AnimationResolver.resolve(properties: resolved, keyframes: kf,
                                         atSeconds: t, pinnedClock: pinned,
                                         componentName: component.name)
    }

    // MARK: - Motion gate (wave 8)

    /// Does this component need the motion body branch at all? True only
    /// when (a) the document defines keyframes AND the component (base or
    /// any bucket) references animation-name, or (b) the component
    /// declares transitions AND carries interactive buckets to flip.
    /// CONSTANT for a given component + document, so the body's branch
    /// identity never switches mid-life (state stays stable) — and false
    /// for the entire pre-wave-8 corpus, which keeps every committed
    /// baseline on the exact legacy view tree.
    private var hasMotion: Bool {
        if styleKeyframes?.isEmpty == false, containsPropertyType("AnimationName") {
            return true
        }
        if component.selectors?.isEmpty == false, containsPropertyType("TransitionDuration") {
            return true
        }
        return false
    }

    /// Scan base + selector + media declarations for a property type
    /// (buckets can introduce animation/transition longhands too).
    private func containsPropertyType(_ type: String) -> Bool {
        if component.properties.contains(where: { $0.type == type }) { return true }
        if component.selectors?.contains(where: { $0.properties.contains { $0.type == type } }) == true { return true }
        if component.media?.contains(where: { $0.properties.contains { $0.type == type } }) == true { return true }
        return false
    }

    /// Wave 8 — flip handler (spec 07 §4): snapshot the pre-flip
    /// effective list as the blend's from-side and (re)start the clock.
    /// A flip DURING an in-flight transition starts the new leg from the
    /// CURRENT blended value (css-transitions-1 §3 reversing behavior,
    /// v1 approximation: no shortened reverse duration).
    private func beginTransition(to newState: ComponentState) {
        let oldState = lastInteractionState
            ?? ComponentState(forced: forcedStyleStates) // pre-onAppear fallback: base flags
        lastInteractionState = newState
        let oldEffective = effective(for: oldState)
        // Post-flip list governs whether anything animates at all
        // (css-transitions-1 §3: after-change style's transition-*).
        guard TransitionResolver.hasTransitions(effective(for: newState)) else {
            transitionSnapshot = nil
            return
        }
        // From-side: mid-flight flips depart from the blended value.
        let from: [IRProperty]
        if let snap = transitionSnapshot {
            from = TransitionResolver.blend(from: snap.base, to: oldEffective,
                                            elapsedSeconds: Date().timeIntervalSince(snap.startedAt),
                                            componentName: component.name).properties
        } else {
            from = oldEffective
        }
        transitionSnapshot = TransitionSnapshot(base: from, startedAt: Date())
    }

    // MARK: - WPT placeholder suppression

    /// WPT capture mode (mirror of the web harness's `?wpt=1` path):
    /// should this component's SYNTHESIZED component-name placeholder be
    /// suppressed for browser-ref parity? Pure + static so the XCTest
    /// pins the classification without a render surface, exactly like
    /// `isOutOfFlow` below.
    ///
    /// The rule, matching web's PlaceholderContent visible-text priority
    /// (apps/web-harness/src/sdui/ComponentRenderer.tsx):
    ///   • flag OFF → NEVER suppress. This is the product path and the
    ///     whole committed baseline corpus, so those renders are byte-
    ///     identical to before.
    ///   • a component WITH children renders no synthesized name at all
    ///     (children — or leading real text — are the content) → nothing
    ///     to suppress.
    ///   • a leaf WITH real element text (`text`, the IR `_text`/rawText
    ///     channel) → that text is actual content and always renders; web
    ///     gives it precedence over the WPT empty-string suppression.
    ///   • a leaf WITHOUT real text in WPT mode → the placeholder would
    ///     paint only the debug NAME the browser-ref never shows → suppress.
    static func suppressesNamePlaceholder(_ component: IRComponent,
                                          wptCaptureMode: Bool) -> Bool {
        // Product / baseline path: the flag is off → keep the placeholder.
        guard wptCaptureMode else { return false }
        // With children there is no synthesized name placeholder to drop.
        guard component.children?.isEmpty ?? true else { return false }
        // Leaf: suppress ONLY when there is no real element text. `text`
        // nil/empty ⇒ the leaf branch would fall back to component.name.
        return component.text?.isEmpty ?? true
    }

    // MARK: - WPT composed line-box calibration (TITAN Round 4 GAP 1, height half)

    /// The Chromium browser-ref's `<p>` line box at a 16px root — 20px,
    /// recalibrated at the corpus-v4.1 LINE-HEIGHT sub-boundary. The
    /// Round-4 value was 18: back then capture-browser-ref.mjs forced NO
    /// font and Chromium's default-SERIF `line-height: normal` box was
    /// ~18px @16px, ~2px SHORTER than the harness Inter box — pinning 18
    /// removed the per-bar compounding drift down stacked tests. From
    /// corpus-v4.1 the ref pins the harness Inter face AND an explicit
    /// deterministic `line-height: 1.25` (capture-browser-ref.mjs
    /// REF_LINE_HEIGHT — 20px @16px, Chromium's measured natural Inter
    /// rhythm: default ref paragraphs advance 36px top-to-top), so the OLD
    /// 18px calibration became the drift (captures advanced 34px — 2px
    /// re-accumulating per paragraph, the css-color/css-break/css-flexbox
    /// collapse of the first v4.1 run). 20 mirrors the ref pin at the
    /// 16px default root; web pins the same unitless 1.25
    /// (index.html wpt rules + ComponentRenderer.tsx), Compose the same
    /// ratio (REF_DEFAULT_FONT_LINE_HEIGHT_RATIO 1.25).
    ///
    /// Wave 23 — this constant is now the SIXTEEN-PIXEL SPECIALIZATION of
    /// [wptRefLineHeightRatio] (20 = 16 × 1.25), kept because every other
    /// consumer of it (FloatRowPacking's `<br clear>` strip,
    /// UAWidgetIntrinsics' control metrics) is anchored at the ref root font.
    /// Text runs read the ratio instead — see `effectiveLineHeight`.
    public static let wptRefLineBoxPx: CGFloat = 20

    /// The ref injection's UNITLESS `line-height` (capture-browser-ref.mjs
    /// REF_LINE_HEIGHT / apps/web-harness/index.html `:where(body)`), i.e. the
    /// ratio [wptRefLineBoxPx] was derived from: 20 = 16 × 1.25.
    ///
    /// Wave 23 (lane DECOR-INSET) — why the RATIO, not the px, is the pin.
    /// A unitless `line-height` recomputes against EACH element's own
    /// font-size (css-inline-3 §2.2 / CSS 2.1 §10.8), so the ref's `<h1>` at
    /// `font-size: 32px` lays out on a 40px line box, not a 20px one. Both
    /// byte-parallel twins already scale:
    ///   • web    — `lineHeight: irLineHeight ?? '1.25'` on the placeholder
    ///     span (apps/web-harness/src/sdui/ComponentRenderer.tsx), a unitless
    ///     number the browser resolves per element;
    ///   • Compose — `composedDefaultLineHeightPx(composedWpt, fontSizePx) =
    ///     fontSizePx * REF_DEFAULT_FONT_LINE_HEIGHT_RATIO` (core/renderer/
    ///     WptCaptureMode.kt).
    /// iOS alone pinned the ABSOLUTE 20px, which is only correct at the 16px
    /// root it was calibrated at. Every non-16px run therefore got a line box
    /// that was too SHORT, and the sub-natural placement model
    /// (LineBoxMetrics.subNaturalOffset) translated its glyph run — plus the
    /// decoration overlay riding along on the same `.offset` — UP by the
    /// signed half-leading `(L − contentHeight)/2`. Measured on the
    /// wave22-final css-text-decor captures (390×600, per-test-ir font sizes):
    ///   • text-decoration-inset-001/002 (`<h1>` @32px): iOS ink+underline band
    ///     sat 7px above web/Android (iOS underline rows 135-137 vs web 142-144,
    ///     Android 142-143) → iOS-web 0.94 while Android-web scored 0.98;
    ///   • text-decoration-color-recalc (@50px): iOS band 99-136 vs web 119-156
    ///     — 20px higher, the same defect scaled by the same rule.
    /// A corpus sweep of all 180 wave22-final per-test-ir documents finds
    /// exactly 4 tests carrying text with a declared font-size ≠ 16 and no
    /// line-height — the two inset tests, color-recalc, and
    /// line-through-vertical — i.e. precisely the four css-text-decor rows
    /// where iOS trails a passing Android-web pair. Nothing else in the corpus
    /// can move: at 16px this ratio reproduces [wptRefLineBoxPx] exactly.
    public static let wptRefLineHeightRatio: CGFloat = wptRefLineBoxPx / 16
    // (= 1.25 exactly — derived from the pinned 20pt box at the 16px root so
    // the two constants can never drift apart silently; wave-23 drift pin in
    // tools/titan/wpt-white-canvas.test.mjs asserts this derivation.)

    /// The line-height a placeholder text run should lay out with. Outside
    /// WPT capture (the product path + the whole committed baseline corpus)
    /// this is IDENTITY — the IR's declared line-height, or nil for
    /// SwiftUI's natural `line-height: normal` metrics — so every existing
    /// render is byte-unchanged. In WPT capture it DEFERS to any
    /// IR-declared line-height (a test that sets its own keeps it) and
    /// otherwise pins the ref line box (20px @16px since the corpus-v4.1
    /// REF_LINE_HEIGHT pin) so a forced-Inter bar matches the browser-ref's
    /// pinned `<p>` height, removing the compounding drift. Pure + static
    /// so WPTCaptureModeTests pins it without a render surface (same
    /// pattern as suppressesNamePlaceholder).
    ///
    /// Wave 22 (lane FONT) adds the `declaredNormal` third state, WPT-GATED: an
    /// IR that explicitly declares `line-height: normal` — which css-fonts-4
    /// §4.3 makes `font: 92px Arial` reset to, now emitted by the converter's
    /// FontExpander.kt — resolves to the FACE's own metrics under WPT capture.
    /// Chromium renders that div at Arial's natural 1.1499em box (≈105.8px at
    /// 92px, hhea asc 1854 + desc 434 + gap 67 over a 2048 upem) because a
    /// directly-matching declaration beats the ref injection's inherited
    /// `:where(body){line-height:1.25}`; pinning `wptRefLineBoxPx` there also
    /// CLAMPED the single-line box (the maxHeight cap in PlaceholderLabel) to
    /// 20pt for a 92pt run. Outside WPT capture the keyword keeps the
    /// extractor's historical 1.2× number so the committed baselines never move
    /// — see LineHeightNormal.lineBoxSource for the table and the stated risk.
    /// ABSENT line-height is untouched in BOTH modes.
    ///
    /// Wave 23 (lane DECOR-INSET) — `fontSizePx` is what the CALIBRATED row
    /// multiplies by [wptRefLineHeightRatio]; it defaults to 16 so every
    /// legacy call site (and the WPTCaptureModeTests pin that reads
    /// `wptRefLineBoxPx` back out of it) keeps the exact 20pt it always
    /// returned. See [wptRefLineHeightRatio] for why a unitless ratio, not an
    /// absolute px, is the twin-parity pin.
    public static func effectiveLineHeight(declared: CGFloat?,
                                           declaredNormal: Bool = false,
                                           fontSizePx: CGFloat = 16,
                                           wptCaptureMode: Bool) -> CGFloat? {
        // The three-state pick is delegated to the shared native decision so
        // Compose's placeholder `when` and this function can never diverge.
        switch LineHeightNormal.lineBoxSource(hasDeclaredValue: declared != nil,
                                              declaredNormal: declaredNormal,
                                              wptCapture: wptCaptureMode) {
        // IR-declared line-height always wins (author > our calibration).
        // Force-unwrap is safe by construction: `.declared` is returned only
        // when `declared != nil` was passed as the predicate above.
        case .declared:
            return declared!
        // Declared `normal` under WPT capture: nil = SwiftUI's natural metrics,
        // i.e. the same font-metric lookup the browser reference performs.
        case .natural:
            return nil
        // Bare text: pin the ref line box only under WPT capture; otherwise
        // nil = SwiftUI's natural metrics (unchanged product behaviour).
        // The ref line box is the ratio × THIS run's font-size — the ref's
        // unitless 1.25 recomputes per element, exactly as web's inline
        // `lineHeight: '1.25'` and Compose's composedDefaultLineHeightPx do
        // (wave 23; identical to the old constant at the 16px default).
        case .calibrated:
            return wptCaptureMode ? fontSizePx * wptRefLineHeightRatio : nil
        }
    }

    // MARK: - WPT block-child auto-width fill (wave 9)

    /// The `wptBlockFlowFillWidth` value a parent publishes for its
    /// IN-FLOW children — the wave-9 extension of the Round-4 root-only
    /// fill. CSS 2.1 §10.3.3: a block-level box with `width: auto` fills
    /// its containing block; the composed-WPT roots already do (the
    /// canvas publishes the channel), but every CHILD block got zero /
    /// intrinsic width because the channel was hard-reset to nil at each
    /// level — so a complete url-background pipeline painted nothing on
    /// the css-break tests (the box it painted had no width). Pure +
    /// static so the XCTest pins the scoping without a render surface.
    ///
    /// Scope guards, in order:
    ///   • wptCaptureMode only — the property-fixture path has its own
    ///     width conventions (fit-content hug), so the 327 committed
    ///     baselines (flag OFF) are untouched.
    ///   • BLOCK containers only — flex/grid parents size their items
    ///     via the flex/grid algorithms (css-flexbox-1 §9 / css-grid-1
    ///     §11), and inline parents establish no block context; they
    ///     all keep publishing nil (the pre-wave-9 reset).
    ///   • never for ol/ul marker rows — the synthesized marker HStack
    ///     already holds the row; a full-width li would overflow it by
    ///     the marker's advance.
    ///   • the value is the parent's CONTENT-box width (the containing
    ///     block, same childCB the width channel publishes) — nil when
    ///     the parent's own width is not statically definite.
    ///   • MULTICOL parents (wave-9 regression fix): css-multicol-1 §2 —
    ///     the containing block of a multicol element's children is the
    ///     COLUMN box, not the container. Publishing the full container
    ///     width stretched a block child across all columns (css-break
    ///     background-image-001: iOS SSIM 0.140 → 0.040), so when the
    ///     parent's computed column-count/column-width establishes a
    ///     multicol context, the basis is the §3 USED column width
    ///     (MulticolMath — the same used-value math the Android multicol
    ///     wedge fix pinned), computed from the identical content-box
    ///     width plus the used column-gap the caller resolves.
    /// The receiving fold in styledContent re-checks wptCaptureMode +
    /// width:auto + in-flow + non-inline before consuming the value.
    static func wptChildFillWidth(parentDisplay: LayoutConfig.DisplayType,
                                  wptCaptureMode: Bool,
                                  isMarkerRow: Bool,
                                  parentContentWidth: CGFloat?,
                                  parentColumns: ColumnsConfig?,
                                  columnGapPx: CGFloat) -> CGFloat? {
        // Never outside WPT capture: baselines + product stay byte-stable.
        guard wptCaptureMode else { return nil }
        // Only block containers establish the §10.3.3 fill context (a
        // multicol container IS a block container — css-multicol-1 §1).
        guard parentDisplay == .block else { return nil }
        // A marker beside the li in an HStack leaves it no known width — no fill.
        guard !isMarkerRow else { return nil }
        // The containing block itself (nil = indefinite parent → no fill).
        guard let contentWidth = parentContentWidth else { return nil }
        // Multicol parent → the child's containing block is the COLUMN
        // box (§2): fill basis = the §3 used per-column width. usedColumns
        // returns nil when neither count nor width is non-auto (not a
        // multicol container — e.g. column-rule alone), falling through
        // to the plain block basis below.
        if let used = MulticolMath.usedColumns(
                availableWidthPx: Double(contentWidth),
                requestedCount: parentColumns?.count,
                requestedWidthPx: parentColumns?.widthPx,
                gapPx: Double(columnGapPx)) {
            return CGFloat(used.widthPx)
        }
        // Plain block container: the content-box width IS the basis.
        return contentWidth
    }

    /// Resolve the background color a property list paints, via the SAME
    /// engine the renderer uses (StyleBuilder), returning nil when none is
    /// declared. Public so the harness's ComposedCaptureCanvas can read a
    /// document body-root's background to paint the composed canvas (TITAN
    /// Round 4 GAP 2) byte-identically to how the runtime would render it —
    /// never a re-implemented color parser. Mirrors web's
    /// `buildStyles(bodyRoot.properties).backgroundColor`.
    public static func resolvedBackgroundColor(from properties: [IRProperty]) -> Color? {
        StyleBuilder.build(from: properties).backgroundColor
    }

    // MARK: - Flow membership (fidelity wave 3)

    /// True when a child is removed from normal flow — css-position-3
    /// §2.1: `position: absolute | fixed` boxes are absolutely
    /// positioned, do not participate in block flow, and are not
    /// flex/grid items (css-flexbox-1 §4 / css-grid-1 §6). Pure so the
    /// wave-3 XCTest pins the classification.
    ///
    /// public: the iOS harness's CaptureCanvas reuses this to give a
    /// ROOT-level absolute component the same card treatment the web
    /// canvas produces (collapsed flow height + overflow clip) — one
    /// classification, two consumers.
    public static func isOutOfFlow(_ child: IRComponent) -> Bool {
        let p = LayoutExtractor.extract(from: child.properties)?.position
        return p == .absolute || p == .fixed
    }

    /// Children that participate in the parent's normal flow (block /
    /// flex / grid layout). Everything the flow container renders.
    var inFlowChildren: [IRComponent] {
        // Wave 57 (L7 U2): a column strip composes children with their used heights.
        if let strip = multicolRunStrip { return strip.children }
        if let rows = multicolGridRows { return rows }
        let laidOut = (component.children ?? []).filter { !Self.isOutOfFlow($0) }
        // Wave 57 (L7 U3): absolute boxes of a column at their static place.
        let flow = wptCaptureMode ? MulticolPositioned.childBoxes(of: component, laidOut) : laidOut
        // Wave 56 (L14) — the table rules every consumer of this list must see
        // the same way; capture-gated like every table rule in this file.
        guard wptCaptureMode else { return flow }
        let boxes = CollapsedTableGeometry.childBoxes(
            of: component, AnonymousTableFixup.childBoxes(of: component, flow))   // §17.2.1: parts without a table
        // Wave 57 (L10 U1): a fixed table hands its definite box out to its cells.
        // (L10 U5): a scroller in an auto-height cell is as high as its min-height.
        let sized = CellScrollerHeight.childBoxes(
            of: component, FixedTableTracks.childBoxes(of: component, boxes))
        // (L10 U6): cells of one line under a calc() height.
        return CalcHeightCells.childBoxes(of: component, sized)
    }

    /// Absolutely-positioned children. Rendered as a ZStack overlay on
    /// TOP of the in-flow content — CSS 2.1 Appendix E paint order:
    /// positioned descendants (step 8) paint after in-flow blocks and
    /// inlines (steps 4–7). The previous renderer put ALL children in
    /// one ZStack, so (a) in-flow siblings lost their block stacking
    /// and (b) a later in-flow sibling painted OVER the absolute box
    /// (trees/block-flow B_RelativeAnchor: the red top:10/left:20 box
    /// showed only a sliver below the orange in-flow sibling).
    private var outOfFlowChildren: [IRComponent] {
        let absolute = (component.children ?? []).filter { Self.isOutOfFlow($0) }
        // Wave 58 (L4): one at its static place between column breaks is a piece of the plan.
        guard !absolute.isEmpty, let pieces = multicolBoxTree?.absolute, !pieces.isEmpty else { return absolute }
        return absolute.filter { !pieces.contains($0.id) }
    }

    /// Wave 5 — NEGATIVE z-index positioned children (CSS 2.1 Appendix E
    /// step 3: they paint BEFORE the in-flow content of their stacking
    /// context, i.e. visually BEHIND this element's own background). The
    /// overlay ZStack put them on top, so `z-index: -1` boxes showed
    /// through the parent's opaque background where web hides them
    /// (PL_ZNegative). They render via `.background` OUTSIDE the paint
    /// chain instead — behind everything this element paints.
    private var negativeZChildren: [IRComponent] {
        holdsNegativeZ ? [] : belowZero
    }

    private var belowZero: [IRComponent] {
        outOfFlowChildren.filter {
            (ItemPlacementExtractor.extract(from: $0.properties).paint.zIndex ?? 0) < 0
        }
    }

    /// Wave 60: a stacking context paints them above its own ground (StackingContext); `underLayer` has them then.
    private var holdsNegativeZ: Bool {
        wptCaptureMode && !belowZero.isEmpty && StackingContext.establishes(component.properties)
    }

    /// The overlay half of the split: positioned children with
    /// non-negative z-index — Appendix E step 8, above in-flow content.
    private var overlayChildren: [IRComponent] {
        let under = paintedUnder
        return outOfFlowChildren.filter {
            (ItemPlacementExtractor.extract(from: $0.properties).paint.zIndex ?? 0) >= 0 && !under.contains($0.id)
        }
    }

    /// Wave 60: the ones the whole flow is painted above (PaintedUnder).
    private var paintedUnder: Set<String> { wptCaptureMode ? PaintedUnder.ids(of: component, properties: component.properties) : [] }

    /// Wave 60: those, for the place between the ground of the box and its flow.
    private func underLayer(style: ComponentStyle) -> UnderLayer.Under? {
        let ids = paintedUnder
        let first = holdsNegativeZ ? belowZero : []
        guard !ids.isEmpty || !first.isEmpty else { return nil }
        let children = first + outOfFlowChildren.filter { ids.contains($0.id) }
        return UnderLayer.Under(content: StaticPlaceLayer(band: AllBordersConfig.bandInsets(style.borderSides),
                                                          content: positionedLayer(children, style: style)), reads: readPlaces(children))
    }

    /// The children painted behind everything of the element, from its padding edge like the overlay (css-position-3 §3.1).
    private func negativeLayer(style: ComponentStyle) -> some View {
        // Opposite sides count from the box as it was laid out (AbsposUsedBox).
        ZStack(alignment: .topLeading) { absoluteOverlay(negativeZChildren, style: style) }
            .physicalPadding(AllBordersConfig.bandInsets(style.borderSides))
    }

    /// Wave 62: `children` over the box, or behind it; one that left its wrapper reads its corner from the box (AncestorLift).
    private func layered(_ children: [IRComponent], _ content: AnyView, on box: AnyView, behind: Bool, style: ComponentStyle) -> AnyView {
        let layer = StaticPlaceLayer(band: AllBordersConfig.bandInsets(style.borderSides), content: content)
        let under = standingUnder(children, style: style)
        let box = under.isEmpty ? box : AnyView(box.transformEnvironment(\.staticBelow) { below in
            for (child, above) in under where below[above]?.contains(child) != true { below[above, default: []].append(child) }
        })
        switch (readPlaces(children) || !under.isEmpty, behind) {
        case (false, false): return AnyView(box.overlay(alignment: .topLeading) { content })
        case (false, true): return AnyView(box.background(alignment: .topLeading) { content })
        case (true, false): return AnyView(box.overlayPreferenceValue(StaticPlaceKey.self, alignment: .topLeading) { layer.view($0) })
        case (true, true): return AnyView(box.backgroundPreferenceValue(StaticPlaceKey.self, alignment: .topLeading) { layer.view($0) })
        }
    }

    /// The absolute `children` over the box, with the boxes of the flow that are painted after one of them between and above.
    private func overlaid(_ children: [IRComponent], on box: AnyView, style: ComponentStyle) -> AnyView {
        guard !children.isEmpty else { return box }
        guard let sequence = paintSequence(children) else {
            return layered(children, positionedLayer(children, style: style), on: box, behind: false, style: style)
        }
        // One that the sequence does not name keeps its place under the rest.
        let others = children.filter { child in !sequence.contains { $0.id == child.id } }
        let ground = others.isEmpty ? box : layered(others, positionedLayer(others, style: style), on: box, behind: false, style: style)
        // Unseen twice over is unseen: below a box that is only measured nothing is drawn later.
        guard !isOnlyMeasured else { return layered(children, positionedLayer(children, style: style), on: box, behind: false, style: style) }
        let start = AnyView(ground.transformEnvironment(\.paintedLater) { $0.formUnion(sequence.filter(\.flow).map(\.id)) })
        return sequence.reduce(start) { below, item in
            if item.flow { return AnyView(below.paintingLater(item.id) {
                // Cut where the box cuts its other positioned boxes.
                $0.modifier(PositionedOverlayClip(style: style)).paintContainedOverlay(PaintContainmentClip.shape(style))
            }) }
            let one = children.filter { $0.id == item.id }
            return layered(one, positionedLayer(one, style: style), on: below, behind: false, style: style)
        }
    }

    /// Wave 62: the absolute children that stand under a block of the flow, and that block.
    private func standingUnder(_ children: [IRComponent], style: ComponentStyle) -> [String: String] {
        guard wptCaptureMode else { return [:] }
        return Dictionary(children.compactMap { child in
            // A lifted child stands at its marker, and a vertical flow has a rule of its own.
            child.meta?.staticAxes != nil || verticalStaticOrigin(child) != nil ? nil :
            AbsposBlockStaticPosition.blockAbove(child, parent: component, style: style, properties: resolvedProperties).map { (child.id, $0) }
        }, uniquingKeysWith: { first, _ in first })
    }

    /// The part of the margin under the block `id` that its own view does not hold: it left through the edge of this box,
    /// or the next block draws it (CSS 2.1 §8.3.1). An absolute box after the block stands below it (§10.6.4).
    private func marginUnder(_ id: String, style: ComponentStyle) -> CGFloat {
        let flow = FlexboxApplier.sorted(inFlowChildren)
        guard let at = flow.firstIndex(where: { $0.id == id }),
              // The two margins of an empty box are one, and above it.
              flow[at].children?.isEmpty == false || flow[at].text?.isEmpty == false
                || flow[at].properties.contains(where: { ["Height", "BlockSize", "MinHeight", "MinBlockSize"].contains($0.type) }),
              let used = MarginCollapse.containerPlan(component: component, style: style, uaBlockMargins: wptCaptureMode,
                                                      verticalFlow: verticalBlockFlowZ2() != nil, above: blockEdgesAbove)?.override(at: at),
              let whole = BlockMarginRun.sides(flow[at], of: component, within: blockEdgesAbove.inside(component)) else { return 0 }
        return whole.bottom - used.bottom
    }

    /// The boxes in this one that a box further out draws itself.
    @Environment(\.paintedLater) private var paintedLater

    /// Nil on almost every host: nothing of the flow is painted after an absolute child.
    private func paintSequence(_ children: [IRComponent]) -> [PaintedItem]? {
        guard wptCaptureMode else { return nil }
        // A box further out draws some of them already, and later than this one would.
        let items = (component.meta?.paintOrder ?? PaintedItem.inOrder(component)).filter { !$0.flow || !paintedLater.contains($0.id) }
        return PaintedItem.above(items, boxes: Set(children.map(\.id)))
    }

    private func readPlaces(_ children: [IRComponent]) -> Bool { children.contains { $0.meta?.staticAxes != nil } }

    /// Positioned `children` over the padding box, cut where the box cuts them.
    private func positionedLayer(_ children: [IRComponent], style: ComponentStyle) -> AnyView {
        AnyView(ZStack(alignment: .topLeading) { absoluteOverlay(children, style: style) }
            // Border-band inset → padding-box anchoring. Shares
            // the exact band computation the content inset uses
            // (AllBordersConfig.bandInsets), so children and
            // borders can never disagree about the band.
            .physicalPadding(AllBordersConfig.bandInsets(style.borderSides))
            // Wave 58: a rounded box clips these children at its curve.
            .modifier(PositionedOverlayClip(style: style))
            .paintContainedOverlay(PaintContainmentClip.shape(style)))
    }

    // public: explicit memberwise init — the synthesized one is internal,
    // so cross-module callers need this spelled out.
    // Wave 18 (RC6) — `display: contents` unboxing happens HERE, at the
    // single entry every render path shares: an unboxable `contents`
    // component strips to an undecorated pass-through (no box to paint,
    // css-display-3 §2.5) and every unboxable `contents` CHILD is spliced
    // out of the children list, so all downstream collection paths
    // (block flow ForEach, positioned overlay, flex, grid item building)
    // see the grandchildren as direct children — the
    // display-contents-alignment-002 grid-item fix. Identity for the
    // whole contents-free corpus (ContentsUnboxing.resolve returns the
    // input untouched), keeping every committed baseline byte-stable.
    // Wave 42 (lane W2) — the pseudos text seam sits in the SAME single
    // entry, after unboxing: PseudoTextFold folds the baked ::before /
    // ::after `_text` (schema/spec/01 `pseudos`, previously decoded and
    // dropped on this platform) into `component.text`, so every existing
    // text consumer — the leaf PlaceholderLabel, the mixed-content leading
    // label, wrap-width measurement — paints and measures the generated
    // content with zero further plumbing (web parity: NodeRenderer's
    // before/text/after positional order). Identity for every component
    // without a foldable bucket, i.e. the whole committed baseline corpus.
    // Order matters only trivially: ContentsUnboxing refuses any
    // pseudos-carrying component anyway (its line-68 gate), so unboxing
    // first just lets the fold see the final composed shape.
    public init(component: IRComponent) {
        // Wave 58 (L14 U6) — `overflow: auto` does not apply to a table.
        // (L15 U7) — a painted link around a painted span is one line of text.
        // Before the fold, like Compose: an element with generated content keeps its box.
        self.treeBox = PseudoTextFold.resolve(
            TableOverflow.resolve(PaintedInlineHost.asMember(ContentsUnboxing.resolve(component))))
        // Wave 57 (L12 U2) — read before unboxing strips the declaration.
        self.hasOwnBox = !ContentsUnboxing.isDisplayContents(component.properties)
    }

    // public: View protocol witness on a public type must be public.
    public var body: some View {
        // Wave 58 (L48) — borders snap to this screen's pixels; before anything reads a border width.
        let _ = BorderPixelSnap.bind(displayScale: displayScale, wptCaptureMode: wptCaptureMode, metrics: stylePageMetrics)
        // Wave 57 (L12 U2) — HTML §15.3.13: a fieldset is a frame with its
        // legend cut into the top border. FieldsetBox rewrites the element,
        // FieldsetFrame draws the part it generates; all others pass through.
        if component.id.hasSuffix(AncestorLift.place) {
            StaticPlaceMarker(component: component)
        } else if let handed = component.meta?.handedDown {
            // Its old wrappers first: they still say what it inherits.
            ComponentRenderer(component: handed.around(component))
        } else if HandedDown.isShell(component) {
            shellBody
        } else if wptCaptureMode, let kept = component.meta?.hungFloats, kept.room {
            // Wave 64: the floats that hang out of it have their room below it, outside of its margins.
            FloatsRoom { ComponentRenderer(component: component.withMeta { $0.hungFloats = .init(hangs: kept.hangs, room: false) }) }
                // Its level counts among its neighbours, and a layout keeps it to itself. Without one its parent's order holds.
                .ownLevel(ItemPlacementExtractor.extract(from: component.properties).paint.zIndex.map {
                    stickyAround?.level?.id == component.id ? stickyAround?.level?.value ?? $0 : $0 })
        } else if let whole = AncestorLift.resolve(component, PlacedInForce(
            keyframes: styleKeyframes ?? [:], around: inheritedTextProperties, surface: mediaEnvironment)) {
            // Wave 62 — an absolute box below a plain wrapper belongs to this box
            // (CSS 2.1 §10.1). Before everything that reads the children.
            ComponentRenderer(component: whole)
        } else if wptCaptureMode, let unbroken = UnbrokenMembers.resolve(component) {
            // Wave 58 (L31) — a `nowrap` / `pre` piece of a line is unbreakable text.
            ComponentRenderer(component: unbroken)
        } else if wptCaptureMode, let whole = MulticolOverlayLift.resolve(component) {
            // Wave 59 (L1) — an absolute child of a multicol child belongs to this box.
            ComponentRenderer(component: whole)
        } else if wptCaptureMode, let handed = ClampHandoff.resolve(component) {
            // (L31) — the block that holds a clamp's first lines draws its marker.
            ComponentRenderer(component: handed)
        } else if wptCaptureMode, FieldsetBox.isFrame(component) {
            FieldsetFrame(component: component)
        } else if wptCaptureMode, let boxed = FieldsetBox.resolve(component, hasBox: hasOwnBox, inherited: inheritedTextProperties) {
            ComponentRenderer(component: boxed)
        } else if wptCaptureMode, let cut = ClampCut.resolve(component, inherited: inheritedTextProperties,
                                                             containingWidth: lineRoom) {
            // Wave 58 (L11 U4) — css-overflow-4 §5: "…" behind line N of a clamped
            // element and nothing after it, where the document proves the lines.
            ComponentRenderer(component: cut)
        } else if wptCaptureMode, let lone = LoneInlineBox.resolve(component, inherited: inheritedTextProperties,
                                                                   containingWidth: lineRoom) {
            // Wave 58 (L11 U5) — CSS 2.1 §10.8.1: a lone inline element is painted
            // around its font, not its line.
            ComponentRenderer(component: lone)
        } else if wptCaptureMode, let empty = EmptyInlineBox.resolve(component, inherited: inheritedTextProperties) {
            // Wave 59 (L4) — §9.4.2: an inline box of edges only is one line high.
            ComponentRenderer(component: empty)
        } else if wptCaptureMode, let line = TextControlLine.resolve(component) {
            // Wave 58 (L29 U3) — a text run and the checkbox after it.
            ComponentRenderer(component: line)
        } else if wptCaptureMode, let button = UAButtonBox.resolve(component) {
            // Wave 58 (L29 U5) — the native look, or the box the author styled.
            ComponentRenderer(component: button)
        } else if wptCaptureMode, !inlineAtomRunMember, let lead = UADeclaredControlLead.of(component) {
            // Wave 58 (L29 U2) — the line space around a control with a baked size.
            ComponentRenderer(component: component)
                .environment(\.inlineAtomRunMember, true)
                .padding(.top, CGFloat(lead.topPx))
                .padding(.bottom, CGFloat(lead.bottomPx))
                .padding(.leading, CGFloat(lead.startPx))
        } else {
            motionBody
        }
    }

    /// Wave 58 (L11 U4) — the width an auto-width element of this component's place fills: nobody publishes it to a root,
    /// which stands in the host's containing block (the fallback of `resolvedProperties(now:)`). Unknown elsewhere.
    private var lineRoom: CGFloat? {
        if let containingBlockWidth { return min(containingBlockWidth, staticRoom ?? containingBlockWidth) }
        guard component.slot?.parent == nil else { return nil }
        let viewport = styleViewport?.width ?? 390
        return CGFloat(styleViewport?.rootContainingBlock ?? (viewport - 32))
    }

    /// Wave 62 — a wrapper that a lifted box left: only what it hands down counts (HandedDown).
    @ViewBuilder
    private var shellBody: some View {
        let resolved = resolvedProperties
        if !HandedDown.isGone(resolved), let box = component.children?.first {
            ComponentRenderer(component: box)
                .environment(\.inheritedTextProperties, InheritedText.inheritable(from: resolved))
                // A list below a list has no margins of the user agent (HTML §15.3.7).
                .environment(\.insideList, insideList || UABlockEdgeContext.isList(component))
                .environment(\.cssVariables, mergedVariables)
        }
    }

    /// The renderer proper (the whole body before wave 57).
    @ViewBuilder
    private var motionBody: some View {
        // Wave 8 — the motion branch is gated on hasMotion, which is
        // CONSTANT per component + document: the static corpus renders
        // through the identical pre-wave-8 tree (right branch), while
        // animated/transitioning components get a TimelineView frame
        // clock. The pinned capture clock (spec 07 §5) pauses the
        // schedule outright — one deterministic frame at t, byte-stable
        // under ImageRenderer.
        // Wave 57 (L11 U3) — a table with a caption is a wrapper block around
        // the caption and the grid (CSS 2.1 §17.4); the inner grid has no
        // caption, so this does not recurse twice.
        // (L11 U6) — a collapsing table with spans gets its winning borders
        // (§17.6.2.1); the result is a separated table, so this stops there too.
        // Wave 58 (L5 U1) — words and inline blocks of a vertical paragraph
        // become its children, for VerticalBoxLineLayout below.
        // Wave 58 (L6) — the same for a drop-down and a text field without
        // their native look.
        // Wave 58 (L7 U6): first of all, a table gets the rows and cells it lacks.
        // Wave 59 (L5 U1): the content of a vertical box, before its children are made.
        // (U2) `text-orientation: upright` spans are part of their line.
        if wptCaptureMode, let table = VerticalFlowContent.resolve(component, inherited: inheritedTextProperties)
            ?? UprightSpans.resolve(component, inherited: inheritedTextProperties)
            ?? TableContentsFixup.resolve(component)
            ?? TableCaptionWrapper.wrap(component)
            ?? CollapsedBorderConflict.resolve(component)
            // Wave 58 (L7 U4): an absolute table is no wider than its containing block.
            ?? AbsposTableLimit.resolve(component, em: Double(inheritedFontSizePx))
            ?? DevolvedSelect.resolve(component)
            ?? DevolvedTextField.resolve(component)
            ?? VerticalBoxLine.rewrite(component, effective: resolvedProperties) {
            ComponentRenderer(component: table)
        } else if wptCaptureMode,
                  let flow = VerticalTextAmongBlocks.rewrite(component, effective: resolvedProperties) {
            // Wave 58 (L5 U7) — text beside block children of a vertical box.
            ComponentRenderer(component: flow)
        } else if wptCaptureMode, let floats = FloatLooseText.rewrite(component, effective: resolvedProperties) {
            // Wave 59 (L9) — the box's own text behind its floats stands in blocks of its own.
            ComponentRenderer(component: floats)
        } else if hasMotion {
            TimelineView(.animation(minimumInterval: nil,
                                    paused: animationCaptureTime != nil)) { timeline in
                styledContent(now: timeline.date)
                    // Wave 58 (L32 U2): the parent's perspective, and this element's for its children.
                    .modifier(ParentPerspectiveScope(properties: displayProperties(now: timeline.date), id: component.id))
            }
            // Transition flip tracking (spec 07 §4): seed the pre-flip
            // state at mount, snapshot the old effective list per flip.
            // v1 note: the live schedule keeps ticking after finite
            // animations settle (the schedule's `paused` is evaluated at
            // body time, not per frame) — fill-mode frames re-render
            // identically, so this costs battery in the live gallery,
            // never correctness. The capture path is always paused.
            .onAppear { if lastInteractionState == nil { lastInteractionState = componentState } }
            .onChange(of: componentState) { beginTransition(to: $0) }
        } else {
            styledContent(now: nil)
                // Wave 58 (L32 U2): the parent's perspective, and this element's for its children.
                .modifier(ParentPerspectiveScope(properties: displayProperties(now: nil), id: component.id))
        }
    }

    /// The full pre-wave-8 body, parameterized by the motion clock.
    /// `now == nil` (static corpus) renders byte-identically to the
    /// legacy path — displayProperties collapses to resolvedProperties.
    @ViewBuilder
    private func styledContent(now: Date?) -> some View {
        // Build the style from the inheritance-merged, variable-RESOLVED
        // declarations (wave 6 — extraction sees concrete values), then
        // fold in the grid-stretch height (if the parent injected one and
        // the IR declared no explicit height — an explicit height always
        // wins per css-align-3 §9's "auto block size" precondition).
        let style: ComponentStyle = {
            // Wave 58 (L32 U1): an inline box is not transformable (css-transforms-1 §2).
            let styled = InlineNotTransformable.strip(component, flowProperties(displayProperties(now: now)))
            // Wave 58 (L11) — `currentcolor` in shadows, drop-shadow(), gradients.
            var s = StyleBuilder.build(from: CurrentColorLayers.resolved(stickyGhost?.isCopy != true ? styled : StickyGhost.unpainted(styled)))
            // Wave 56 (lane L18) — a named installed family (Arial, Times New
            // Roman) beats the generic behind it (css-fonts-4 §5.2).
            InstalledNamedFonts.apply(to: &s, properties: displayProperties(now: now),
                                      enabled: wptCaptureMode)
            // Wave 58 — collapsed table borders are painted after the cell's blocks.
            s.borderStaysOnTop = s.borderSides != nil
                && CollapsedBorderPaint.staysOnTop(component, effective: resolvedProperties)
            // Wave 46 (lane Y1) — a MARKER-LESS clamp (`line-clamp: 4
            // no-ellipsis` / `4 ""`, css-overflow-4 §5.1) cannot ride the
            // leaf's inner `.lineLimit`: SwiftUI tail truncation always
            // paints "…" (block-ellipsis-023's iOS capture shows the
            // forbidden marker). Leave the leaf unlimited so it lays out
            // every line, and let the block-level cap below discard the
            // tail without a glyph. Identity (the count as today) for
            // every clamp that draws a marker — LineClampCap.leafLineLimit.
            s.text.lineClampLimit = LineClampCap.leafLineLimit(
                s.text.lineClampLimit, properties: displayProperties(now: now))
            // Wave 6 (#39) — adopt the host-published surface geometry
            // FIRST so every resolver lane below (vw/vh, percent bases,
            // GeometryReader fallbacks) uses the capture canvas / app
            // window instead of the old hardcoded 390×844 literals.
            if let vp = styleViewport {
                s.spacing.context.viewportWidth = vp.width
                s.spacing.context.viewportHeight = vp.height
                s.spacing.context.rootContainingBlockPx = vp.rootContainingBlock
            }
            // Fidelity wave 3 — thread the parent-published containing
            // block into the resolver context FIRST so every percent
            // width below (own width, flex plans, child publication)
            // resolves against the parent's content box (css-sizing-3
            // §5.1) instead of the canvas.
            // Wave 63: a top-level box has no parent that says it, and `padding: 0 5%` was 0 there. What it fills is that
            // width (CSS 2.1 §8.4, §10.3.3).
            s.spacing.context.containingBlockWidthPx = (containingBlockWidth ?? (wptCaptureMode ? wptBlockFlowFillWidth : nil)).map(Double.init)
            // Wave 9 — thread the parent-published containing-block
            // HEIGHT the same way, so this box's own percent height
            // (and its children's bases, via ContainingBlockBasis)
            // resolve against a definite ancestor basis (CSS 2.1
            // §10.5); nil keeps the percent-height skip.
            s.spacing.context.containingBlockHeightPx = containingBlockHeight.map(Double.init)
            // Wave 43 (lane V3) — the `lh` unit's line-height source
            // (css-values-4 §6.1.1: lh = the element's USED line-height).
            // Folded HERE because only the renderer holds the
            // wptCaptureMode environment flag the calibrated rows key on;
            // the pick itself is the pure LhUnitLineHeight three-state
            // (declared wins / `normal`-or-absent under capture takes the
            // ref's 1.25 grid / nil elsewhere keeps the resolver's
            // historical 1.2em fallback, byte-identical dark stage).
            // fontSizePx is already final at this point (StyleBuilder set
            // the declared size or the monospace-UA 13px quirk), so lh
            // and em resolve against the same font by construction.
            s.spacing.context.lineHeightPx = LhUnitLineHeight.usedLineHeightPx(
                declaredPx: (s.typography?.lineHeightPx).map(Double.init),
                declaredNormal: s.typography?.lineHeightIsNormal ?? false,
                fontSizePx: s.spacing.context.fontSizePx,
                wptCapture: wptCaptureMode)
            // TITAN WPT lane (wave 11) — the box-sizing UA default.
            // css-sizing-3 §3: the INITIAL value of box-sizing is
            // content-box, and WPT refs are authored against that UA
            // default, while SizeConfig.boxSizing nil deliberately means
            // "the border-box status quo" (the whole dark-stage corpus is
            // captured against the web harness's `* { box-sizing:
            // border-box }` reset). In WPT capture mode ONLY, an
            // UNDECLARED box-sizing therefore defaults to contentBox —
            // the iOS twin of the web harness's `body.wpt-mode
            // [data-component-id] { box-sizing: content-box }` override
            // and Compose's SizingApplier.effectiveBoxSizing. A DECLARED
            // keyword always wins verbatim; the pure decision is pinned
            // in WPTCaptureModeTests (wptCaptureMode false → nil stays
            // nil, so the dark-stage path is byte-identical). Folded
            // BEFORE the size-injection folds below so each can convert
            // its border-box FRAME extent to the declared-content slot.
            // Wave 12 closed the former scoped limitation here: the
            // percent-basis lanes (flexContentSize / ContainingBlockBasis
            // contentBox+paddingBox) now honour the effective keyword —
            // under content-box the declared size passes through as the
            // content box instead of losing the bands twice.
            s.size.boxSizing = SizeApplierMath.effectiveBoxSizing(
                declared: s.size.boxSizing, wptCaptureMode: wptCaptureMode)
            if wptCaptureMode { s.size.dropAuto() }
            // Wave 56 (U1) — an out-of-flow box with an aspect-ratio: resolve
            // its percentage height, or give it its shrink-to-fit size when
            // both axes are auto, before the stretch below is considered.
            if wptCaptureMode, Self.isOutOfFlow(component) {
                let cbW = containingBlockWidth.map(Double.init)
                let cbH = containingBlockHeight.map(Double.init)
                s.size = AbsposRatioShrinkToFit.filling(
                    AbsposRatioShrinkToFit.resolvingPercentHeight(s.size, cbH: cbH),
                    component: component, cbW: cbW, cbH: cbH)
            }
            // Wave 18 (RC2) — abspos INSET-STRETCH sizing (css-position-3
            // §3.5): an out-of-flow axis with both opposing insets and no
            // author size sizes to cb − insets, then aspect-ratio resolves
            // inline-first (the css-sizing abspos-003/004 fix — the ideal-
            // size measure otherwise collapses an empty stretched box to
            // 0×0 and the green square never paints). The containing block
            // arrives on the SAME channels the wave-9 percent lanes use:
            // the positioned-children loop publishes the ancestor's §3.1
            // padding box, the hoist overlay the canvas. WPT-capture gated
            // (mirror of the Compose call site): the whole dark-stage /
            // 327-pair baseline path keeps today's chain byte-identical,
            // and resolveFor is additionally the identity whenever nothing
            // stretches (the S4 guard) — explicit-size boxes never move.
            if wptCaptureMode, Self.isOutOfFlow(component) {
                // Wave 56 (U3): a table with auto margins gets its content
                // size written first, so it is centred, not stretched.
                s.size = AbsposTableFitContent.filling(s.size, component: component)
                // Wave 62: two insets stretch a box without a size, and its auto margins are 0 (CSS 2.1 §10.3.7).
                // Asked before the stretch: after it the size no longer says `auto`, and the box moved by half of what was left.
                if s.size.aspectRatio == nil {
                    s.spacing.margin = AbsposDeadAutoMargin.zeroed(s.spacing.margin, size: s.size, properties: component.properties, beforeStretch: true)
                }
                // Insets via the strict reader: the converter emits percent
                // insets as BARE numbers, which the permissive layout7 lane
                // reads as px. Here they are shares of the containing block.
                let insets = AbsposInsetStretch.strictInsets(
                    from: resolvedProperties, cbW: containingBlockWidth.map(Double.init), cbH: containingBlockHeight.map(Double.init))
                let stretch = AbsposInsetStretch.resolveFor(
                    size: s.size,
                    inset: AbsposInsetStretch.withMargins(insets, s.spacing.margin, cbW: containingBlockWidth.map(Double.init)),
                    cbW: containingBlockWidth.map(Double.init),
                    cbH: containingBlockHeight.map(Double.init),
                    // Wave 31 (lane T) — S5's css-tables-3 available-space
                    // ceiling. Table-only, so every non-table abspos
                    // stretch keeps the wave-18 result byte-identically.
                    // `meta.sourceTag` supplies the UA display: the live
                    // absolute-tables-008…011 IRs carry `<table>` with NO
                    // Display property, so the declared-keyword channel
                    // alone never sees them.
                    isTable: AbsposInsetStretch.isTableBox(
                        from: component.properties,
                        tag: component.meta?.sourceTag))
                // Fill ONLY the still-auto axes — resolve() never returns
                // a value for an author-sized axis, but the nil-guard here
                // keeps the invariant local and obvious.
                // Wave 56 (U4): auto means absent OR the declared keyword —
                // the wire says `Width: "auto"` for `width: auto`, and the
                // nil test alone dropped the stretch of those boxes.
                // Wave 60: the room between the sides holds the borders and the padding too (css-position-3 §3.5), and with
                // `box-sizing: content-box` they come on top of a width. A ratio counts from its own box and stays.
                let around: (h: CGFloat, v: CGFloat) = s.size.aspectRatio == nil ? StyleBuilder.contentBoxInflation(s) : (0, 0)
                if let w = stretch.widthPx, s.size.width == nil || s.size.width == .auto {
                    s.size.width = .exact(px: Double(SizeApplierMath.declaredFromFrame(CGFloat(w), inflate: around.h)))
                }
                if let h = stretch.heightPx, s.size.height == nil || s.size.height == .auto {
                    s.size.height = .exact(px: Double(SizeApplierMath.declaredFromFrame(CGFloat(h), inflate: around.v)))
                }
                // Wave 31 (lane T) — CSS 2.1 §10.3.7 / §10.6.4 AUTO-MARGIN
                // resolution, one step after the stretch so the used size
                // it reads is final (the spec order too). Solves the auto
                // margins arithmetically and folds the START margin into
                // the start inset, so anchoredInsetOffset paints the used
                // position; the auto margins are then zeroed so
                // MarginApplier's frame-expanding H/VAutoFrameModifier —
                // which can only ever produce the symmetric,
                // inset-ignoring answer — cannot re-apply the same rule.
                // Identity (Fold.none) for a box without auto margins or
                // whose axes have an auto inset/size. The used size keeps to
                // its limits, which count from the containing block.
                let limit = { (v: LengthValue?, base: CGFloat?) in base.flatMap { SizeApplierResolve.constraint(v, ctx: s.spacing.context, parent: $0) } }
                let autoMargin = AbsposAutoMargin.resolveFor(
                    margin: s.spacing.margin,
                    size: s.size,
                    inset: insets,
                    cbW: containingBlockWidth.map(Double.init),
                    cbH: containingBlockHeight.map(Double.init),
                    // The box as it is painted: a ratio box has its bands outside its size as well.
                    band: StyleBuilder.contentBoxInflation(s),
                    least: (limit(s.size.minWidth, containingBlockWidth), limit(s.size.minHeight, containingBlockHeight)),
                    most: (limit(s.size.maxWidth, containingBlockWidth), limit(s.size.maxHeight, containingBlockHeight)))
                // The `s.layout7 != nil` guard is not defensive noise: the
                // aggregate is where `position: absolute` itself lives, so
                // a nil one on a box the isOutOfFlow gate accepted would
                // mean the two readers disagree — synthesising an empty
                // aggregate here would silently DEMOTE the box to static.
                // Nil therefore degrades to the pre-wave-31 render, which
                // is the honest answer (and unreachable in the corpus).
                if !autoMargin.isNone, s.layout7 != nil {
                    // The inset write-back rides layout7 — the same
                    // InsetRect PositionApplier reads for the anchored
                    // offset. A nil axis is left exactly as extracted.
                    var rect = s.layout7?.inset ?? InsetRect()
                    if let l = autoMargin.leftPx {
                        rect.left = l
                        // The margin is in it: the percentage must not be read again.
                        s.layout7?.percentInsets?.left = nil
                        s.layout7?.percentInsets?.inlineStart = nil
                    }
                    if let t = autoMargin.topPx {
                        rect.top = t
                        s.layout7?.percentInsets?.top = nil
                        s.layout7?.percentInsets?.blockStart = nil
                    }
                    s.layout7?.inset = rect
                    // Zero the solved margins, PER SIDE. Deliberately ZERO
                    // rather than the solved values: a margin renders as a
                    // real outer `.padding` band here, so writing the
                    // solved 30px would grow the footprint on top of the
                    // inset fold that already carries the whole
                    // displacement — an out-of-flow box's used position
                    // depends only on the START margin, now inside `rect`.
                    //
                    // Only sides that were genuinely `auto` are cleared: a
                    // DECLARED margin keeps its value so it still paints
                    // its own band (skeptic bug 2 — clearing it moved
                    // `margin-left:10%; margin-right:auto` to x=0 where
                    // Chromium paints x=16 with margins `16px 44px`).
                    if autoMargin.clearsLeftMargin { s.spacing.margin?.left = .exact(px: 0) }
                    if autoMargin.clearsRightMargin { s.spacing.margin?.right = .exact(px: 0) }
                    if autoMargin.clearsTopMargin { s.spacing.margin?.top = .exact(px: 0) }
                    if autoMargin.clearsBottomMargin { s.spacing.margin?.bottom = .exact(px: 0) }
                }
                // Wave 58: an axis with an auto inset or size has no space for
                // its auto margins to share, so they are 0 and must not push.
                s.spacing.margin = AbsposDeadAutoMargin.zeroed(
                    s.spacing.margin, size: s.size, properties: component.properties)
            }
            // Wave 62: a box as wide as its text, but no wider than `max-width`, before its lines are broken.
            if wptCaptureMode, Self.isOutOfFlow(component), !ReplacedImageContent.isCandidate(component), let cb = containingBlockWidth,
               WritingModeExtractor.extract(from: resolvedProperties)?.isVertical != true {
                let insets = AbsposInsetStretch.strictInsets(from: resolvedProperties, cbW: Double(cb))
                s.size = AbsposMaxWidth.filling(s, component, containing: cb, insets: insets, staticRoom: staticRoom) {
                    FlexItemExtent(cells: TableCellExtents(text: cellTextExtents)).of($0, inherited: inheritedTextProperties)
                }
            }
            // Wave 58 (L27): see SizeConfig.clampsFitContentWidth.
            s.size.clampsFitContentWidth = (component.children ?? []).contains { child in
                child.properties.contains { $0.type == "Width" && CalcSizeValue.decode($0.data) != nil }
            }
            // Wave 58 (L30 U1) — a ratio box with padding, or with content larger
            // than its ratio size (css-sizing-4 §4), before any stretch below.
            s.size = RatioUsedSize.filling(s, component: component)
            if let h = gridStretchHeight, s.size.height == nil {
                // The injected row height is a border-box FRAME extent
                // from the parent's stretch plan (css-align-3 §9 sizes
                // the item's margin/border box into the track). Under
                // the WPT content-box default above the declared slot
                // means CONTENT, so subtract this box's own bands
                // (contentBoxInflation — 0 unless effective contentBox,
                // keeping every non-WPT render byte-identical) so the
                // painted frame still equals the injected track height.
                s.size.height = .exact(px: SizeApplierMath.declaredFromFrame(
                    h, inflate: StyleBuilder.contentBoxInflation(s).v))
            }
            // Wave 60: a picture with a bound or a ratio has its used size worked out (ReplacedUsedSize).
            // The width a flex row gave it comes first: its height follows, or is its own (css-flexbox-1 §9.7).
            if wptCaptureMode, ReplacedImageContent.isCandidate(component), let w = flexStretchWidth, s.size.width == nil {
                s.size.width = .exact(px: SizeApplierMath.declaredFromFrame(w, inflate: StyleBuilder.contentBoxInflation(s).h))
            }
            // An absolute one only for its `max-width`: its height follows from the width that is left.
            let isBounded = s.size.width != nil && s.size.maxWidth != nil && [nil, .auto].contains(s.size.height)
            if wptCaptureMode, ReplacedImageContent.isCandidate(component), !Self.isOutOfFlow(component) || isBounded,
               let image = DocumentImageRegistry.shared.picture(of: component, resolvedProperties) {
                s.size = ReplacedUsedSize.resolved(s.size, width: image.intrinsicWidthPx, height: image.intrinsicHeightPx,
                                                   ratio: image.aspectRatio, containing: containingBlockWidth, band: StyleBuilder.paddingAndBorderBands(s))
            }
            s.size.fillsLine = fillsLine && wptCaptureMode && s.size.height == nil && s.size.aspectRatio == nil
            // Column-flex stretch (fidelity wave 2): same fold as the
            // grid/row channel but on the inline axis. An explicit CSS
            // width always wins (css-align-3 §9 auto-size precondition).
            if let w = flexStretchWidth, s.size.width == nil {
                // Same frame→declared conversion as the grid fold above
                // (identity whenever the effective box-sizing is not
                // contentBox — i.e. everywhere outside WPT capture).
                s.size.width = .exact(px: SizeApplierMath.declaredFromFrame(
                    w, inflate: StyleBuilder.contentBoxInflation(s).h))
            }
            // Wave 52 lane L8 (M-E) — css-tables-3 §3.2: a cell's column
            // width is its floor. Folded into an UNSET min-width (an author
            // min-width wins), same frame→declared conversion as above.
            // Empty map (no table above, or no harvested column) → no-op.
            if let w = tableCellColumnWidths[component.id], s.size.minWidth == nil {
                s.size.minWidth = .exact(px: SizeApplierMath.declaredFromFrame(
                    w, inflate: StyleBuilder.contentBoxInflation(s).h))
            }
            // TITAN Round 4 (GAP 1, WIDTH half) — composed-WPT block-flow
            // fill. A block box with width:auto fills its containing block
            // (CSS 2.1 §10.3.3); iOS hugs by default, so in composed WPT
            // capture we fold the canvas-published content-box width into an
            // auto-width, IN-FLOW box so its background paints full-bleed
            // like the browser-ref (mirror of web's WPT width:auto carve-out).
            // Gated four ways so nothing else moves: wptCaptureMode (never
            // the product/baseline), a non-nil channel (the composed canvas
            // sets it on ROOTS, and — wave 9 — a BLOCK container re-publishes
            // its content-box width for its in-flow children, see the flow
            // ForEach's wptChildFillWidth publication), an auto width (an IR
            // width always wins), and in-flow only (absolute/fixed boxes
            // size to their offsets). Wave 9 adds the inline guard: CSS 2.1
            // §10.3.3 fills BLOCK-LEVEL boxes only — a `display: inline`
            // box sizes to its content (§10.3.1) and must never fill.
            // Wave-20 fix 3 — inline-ATOM guard: UA form controls carry
            // no Display property on the wire (their inline-block UA
            // default is unmodeled), so the `.inline` guard below never
            // fired for them and every width-auto widget child was
            // stretched to the containing block (appearance-auto-001:
            // sixteen 500px atoms → InlineAtomBlockLayout wrapped EVERY
            // measured-width atom onto its own row — the 0.818→0.729
            // css-ui regression). CSS 2.1 §10.3.9: an inline-block with
            // width:auto SHRINKS TO FIT, it never fills — so any child
            // InlineAtomFlow.isAtom recognizes (the same predicate that
            // routes it into the atom rows) skips the fold and keeps its
            // UAWidgetIntrinsics/measured size. Non-widget children and
            // the whole non-WPT flow are untouched.
            // Wave-38 lane N7 — RATIO guard (css-sizing-4 §4.1): a block
            // box with a preferred aspect ratio and a DEFINITE block size
            // does not take the §10.3.3 stretch-fit inline size; its
            // automatic width IS blockSize × ratio, which SizeApplierMath
            // already synthesises for the still-missing axis. Filling the
            // width here pre-empted that fill, so nine frozen wave37-final
            // cells (css-sizing block-aspect-ratio-002/006/007/014/015/
            // 016/018, css-values calc-size-aspect-ratio-001/004) painted
            // a full-canvas green bar where web, Android and the Chromium
            // ref all paint the ratio-derived square. The predicate is
            // deliberately narrow (usable ratio + auto width + `.exact`
            // height) so every other block box keeps the fill verbatim —
            // see RatioInlineSize.determinesInlineSize.
            // Wave-38 lane N2 — TABLE guard (CSS 2.1 §17.5.2): a table box
            // with `width: auto` is SHRINK-TO-FIT (the table layout
            // algorithm's max(min-content, min(max-content, available))),
            // not a §10.3.3 block-level fill. css-tables/background-clip-001
            // is one `<td>` with a 40×40 inline-block inside 30px collapsed
            // borders — a 100×100 table, 10 000 green ref pixels — and the
            // fill made iOS paint 35 800 (a 358×100 bar). box-shadow-001 and
            // extra-height-given-to-all-row-groups-00{1,2,5} are the same
            // three ink counts. See TableBoxTree.shrinkToFitBox.
            // Wave 47 (lane Z2) — the component's used writing mode, read
            // through the shared decoder on the SAME merged list every
            // fold here consumes. Under a VERTICAL mode (css-writing-modes-4
            // §7.3) the §10.3.3 stretch fit applies to the INLINE axis —
            // the HEIGHT — and the block axis (width) NEVER stretches (an
            // orthogonal box's auto block size hugs its content), so the
            // width fill below is suppressed and a height fill added.
            let verticalWmZ2 = WritingModeExtractor.extract(
                from: displayProperties(now: now))?.isVertical == true
            // The two vertical-fill inputs (Compose twin: ownDeclaresWm /
            // LocalVerticalFlowScope): an OWN writing-mode declaration is
            // an orthogonal boundary (§7.3.2 fit-content sizing), and the
            // scope flag marks a flow this lane actually models — outside
            // both, a vertical box keeps the FROZEN horizontal-tb fills
            // (the available-size family passes on them today).
            s.isReplaced = ReplacedImageContent.isCandidate(component)
            s.cornersAreCovered = wptCaptureMode && BoxShadowConfig.coversCorners(component, s)
            let ownDeclaresWmZ2 = component.properties.contains { $0.type == "WritingMode" }
            if wptCaptureMode, let w = wptBlockFlowFillWidth,
               s.size.width == nil, !Self.isOutOfFlow(component),
               s.layout.display != .inline,
               !Self.isInlineAtom(component),
               // Wave 60: neither does an image or a box laid out as an atom.
               !FillsItsLine.refused(component),
               // Wave 47 (lane Z2): a vertical box in a MODELED vertical
               // flow — or an orthogonal vertical root — never takes the
               // WIDTH fill: its width is the BLOCK size
               // (content-hugging); filling it made the css-break .mc
               // boxes canvas-wide. Un-modeled vertical boxes keep the
               // frozen fill (see ownDeclaresWmZ2's doc).
               !(verticalWmZ2 && (ownDeclaresWmZ2 || verticalFlowScopeZ2)),
               !RatioInlineSize.determinesInlineSize(s.size),
               // Wave 56 (L15 U1): a painted inline text leaf hugs its glyphs.
               !InlineTagShrinkToFit.hugs(component, effective: displayProperties(now: now),
                                          verticalWritingMode: verticalWmZ2),
               !TableBoxTree.shrinkToFitBox(
                    TableBoxTree.roleOf(displayProperties(now: now),
                                        sourceTag: component.meta?.sourceTag)) {
                // Wave 11: the published fill width is the containing
                // block's content width — the box's target FRAME extent
                // (CSS 2.1 §10.3.3: margin+border+padding+content fill
                // the containing block, so content = CB − bands). Under
                // the WPT content-box default the declared slot means
                // CONTENT, so the frame→declared conversion IS exactly
                // that §10.3.3 subtraction; without it a padded/bordered
                // block filled CB + bands and overflowed the browser-ref.
                // Wave 57 (L11 U4): the margins come off too, in the same sum.
                let frame = BlockFillMargins.borderBoxWidth(
                    containingWidth: w, margin: s.spacing.margin, context: s.spacing.context)
                s.size.width = .exact(px: SizeApplierMath.declaredFromFrame(
                    frame, inflate: StyleBuilder.contentBoxInflation(s).h))
            }
            // Wave 61: and so does a gap with a percentage.
            if wptCaptureMode {
                s.spacing.gap = GapShares.settled(s.spacing.gap, width: s.size.width == nil ? nil : flexContentSize(style: s, vertical: false),
                                                  height: flexContentSize(style: s, vertical: true))
                if let share = s.text.textIndentText {
                    let own = s.size.width == nil ? nil : flexContentSize(style: s, vertical: false)
                    s.text.textIndentPx = GapShares.indent(share, of: own ?? s.spacing.context.containingBlockWidth)
                }
            }
            // Wave 60: `repeat(auto-fill | auto-fit, …)` counts its columns from this width.
            if wptCaptureMode, s.layout7?.display == .grid, s.size.width != nil {
                GridImplicitColumns.writeOut(&s.layout7, items: inFlowChildren)
                GridRepeatCount.writeOut(&s.layout7, contentWidth: flexContentSize(style: s, vertical: false),
                                         gap: GapApplier.resolve(s.spacing.gap, context: s.spacing.context).column,
                                         items: inFlowChildren.count)
                // Wave 61: and a flexible column with its content as the least size gets that size.
                if s.layout7?.gridTemplateColumns?.tracks.contains(where: { $0.floor != nil }) == true, component.text?.isEmpty != false {
                    let extents = FlexItemExtent(cells: TableCellExtents(text: cellTextExtents)), handed = InheritedText.inheritable(from: resolvedProperties)
                    GridContentFloors.writeOut(&s.layout7, items: FlexboxApplier.sorted(inFlowChildren)) { extents.of($0, inherited: handed) }
                }
            }
            // Wave 47 (lane Z2) — the INLINE-axis (height) stretch fit for
            // vertical boxes: css-writing-modes-4 §7.3 stretches an
            // auto-inline-size box to its containing block's inline extent,
            // which the parent publishes as containingBlockHeight (always
            // re-written per level — the wave-9 reset discipline). Gated
            // exactly like the width fill (capture, in-flow, block-level,
            // no atom) so nothing outside vertical composed capture moves;
            // the frame→declared conversion mirrors the width fold with
            // the VERTICAL inflate band.
            // ORTHOGONAL guard: the inline stretch belongs to a box whose
            // parent flows the SAME vertical way — a box that DECLARES
            // writing-mode on its own wire sits at an orthogonal boundary
            // (horizontal parent), where §7.3.2 sizes an auto inline size
            // to fit-content, never stretch (InheritedText merges the own
            // declaration over the inherited one, so the RAW own list is
            // the boundary signal; a same-value re-declaration
            // conservatively hugs). Compose twin: the ownDeclaresWm guard
            // on the fillMaxHeight fold.
            if wptCaptureMode, verticalWmZ2, verticalFlowScopeZ2,
               s.size.height == nil, !Self.isOutOfFlow(component),
               s.layout.display != .inline,
               !Self.isInlineAtom(component),
               // Wave 56 (L16 U3): the one orthogonal child whose container
               // this runtime does model fills it like any other.
               !ownDeclaresWmZ2 || verticalBlockStartOwner == component.id,
               let cbh = containingBlockHeight {
                s.size.height = .exact(px: SizeApplierMath.declaredFromFrame(
                    cbh, inflate: StyleBuilder.contentBoxInflation(s).v))
            }
            // Fidelity wave 3 — multicol full-width default
            // (Columns_Decorated, 0.556 → worst wave-3 row). A multicol
            // container is a BLOCK container (css-multicol-1 §1) whose
            // max-content inline size is N × content-max-content +
            // (N−1) × gap — for any real content with N ≥ 2 that
            // overflows the canvas, so the web reference (fit-content
            // capped by `max-width: 100%`, ComponentRenderer.tsx) lays
            // it out exactly containing-block wide while iOS hugged the
            // placeholder into a ~210px pill. Fold the containing-block
            // width in as the used width; an explicit CSS width always
            // wins. TODO: small-content multicol boxes (N × max-content
            // < canvas) would need static text measurement to hug.
            // Wave 47 (lane Z2): a VERTICAL multicol container's width is
            // its BLOCK size (content-hugging §7.3) — the full-width
            // default below is a horizontal-inline-axis rule only.
            // Wave 60: a block with `column-width` alone has as many columns as fit its line (css-multicol-1 §3.4).
            let hasColumns = (s.columns?.count ?? 0) >= 2 || s.columns?.widthPx != nil && s.columns?.count == nil && wptBlockFlowFillWidth != nil
            if !verticalWmZ2, s.size.width == nil, hasColumns {
                // Wave 11: same frame→declared conversion as the folds
                // above — the containing-block width is the multicol
                // box's target FRAME extent (identity outside WPT mode).
                s.size.width = .exact(px: Double(SizeApplierMath.declaredFromFrame(
                    s.spacing.context.containingBlockWidth,
                    inflate: StyleBuilder.contentBoxInflation(s).h)))
            }
            if wptCaptureMode { s.size.lineAlign = LineInMinWidth.alignment(component, size: s.size, properties: resolvedProperties) }
            // Lane IOS-COLLAPSE (CSS 2.1 §8.3.1) — fold the parent's
            // collapse override into this box's margin BEFORE the style
            // chain: the used top/bottom (sibling max() collapse, 0 for
            // hoisted edges) replace the declared ones so MarginApplier
            // paints the collapsed geometry. Identity when nil (no plan)
            // — every override-free render is byte-unchanged.
            // Wave 63: before that, for a sticky box is held by its own margins (css-position-3 §3.4).
            if let marker = stickyMarker, marker.itemId == component.id { s.stickyMarker = marker }
            s.sticky = StickyStyle.of(component, s, properties: resolvedProperties, around: stickyAround, insideList: insideList)
            if stickyAround != nil, StickyLimit.mayTurn(component) { s.stickyTurn = component.id }
            if let given = stickyAround?.level, given.id == component.id { s.paint(at: given.value) }
            if let whole = stickyAround?.whole, whole.id == component.id { s.cellShare = whole.share }
            s.saysItsEnd = pageReach.contains(component.id)
            s.spacing.margin = MarginCollapse.applying(marginCollapseOverride,
                                                       to: s.spacing.margin)
            // Wave 56 (lane L12, U4) — CSS 2.1 §10.6.3: in block flow an
            // `auto` top or bottom margin is 0. MarginApplier draws it as
            // vertical centring, which is flex / grid behaviour
            // (css-flexbox-1 §8.1). The fill channel is non-nil exactly for
            // the children of a block container in WPT capture; under a
            // vertical writing mode top/bottom are inline-axis margins, where
            // `auto` does centre, so those keep the old path.
            if wptBlockFlowFillWidth != nil, !verticalWmZ2, !Self.isOutOfFlow(component) {
                s.spacing.margin = s.spacing.margin?.zeroingAutoTopAndBottom()
            }
            // Wave 58 (L14 U5) — the label paints an inline box's background.
            let fragments = InlineBoxFragments.take(
                from: &s, component: component, properties: displayProperties(now: now),
                enabled: wptCaptureMode)
            s.inlineFragments = fragments
            return s
        }()

        if style.layout.display == .none {
            EmptyView()
        } else {
            // Wave 8 (lane IOS paint-order) — the styled box builds in
            // THREE stages so positioned descendants slot in at the CSS
            // 2.1 Appendix E boundary. Stage 1: the flow container plus
            // applyBoxDecoration — the element's own background/border
            // paint (Appendix E steps 2–4), the LOWEST layers of this
            // element. Previously the absolute-child ZStack sat INSIDE
            // the whole applyStyle chain, so the container's border
            // stroke (an `.overlay` in BorderSideApplier) painted ABOVE
            // its absolutely-positioned children — inverting Appendix E
            // (positioned descendants are step 8, after the ancestor's
            // border) and stroking e.g. a 3px black border across an
            // overlapping abspos child.
            let decoratedBox = AnyView(
                floatsLeaving(flowContainer(style: style), style: style)
                    // Wave 56 (L17): column rules, behind the content.
                    .modifier(MulticolRuleLayer(rules: multicolBoxTree != nil ? nil   // The plan draws its own.
                                                    : multicolBox(style: style)?.rules(gapDecorationsConfig?.column),
                                                inheritedColor: style.text.color ?? .primary))
                    // Wave 46 (lane Y1) — the BLOCK-LEVEL line-clamp cap
                    // (css-overflow-4 §5: `line-clamp: <n>` keeps the
                    // first N LINE BOXES and `continue: discard` makes the
                    // rest unpaintable), the iOS twin of Compose's wave-41
                    // LineClampCap. The leaf `.lineLimit` cannot reach line
                    // boxes that live in CHILD components (block-ellipsis-
                    // 012/-022/-027/-031/-015: every child painted
                    // unclamped on iOS while the Android cap passes), so
                    // the container caps here — INNERMOST of the box chain,
                    // on the content box, so padding / border / sizing /
                    // paint all wrap the capped box. Identity (no view
                    // node) for every component without a fixed-count
                    // clamp — LineClampCap.resolveCapPx returns nil on the
                    // wire gate — so the clamp-less corpus is byte-stable.
                    .engineLineClampCap(LineClampCap.resolveCapPx(
                        component: component,
                        // The same order-sorted in-flow list the child
                        // walk paints (out-of-flow boxes make no line box).
                        inFlowChildren: FlexboxApplier.sorted(inFlowChildren),
                        rootProperties: resolvedProperties,
                        // The root's metrics off the SAME TextConfig its
                        // own label lays out with (monospace-UA folded,
                        // declared px line-height, the `normal` flag).
                        root: LineClampRootMetrics(
                            rootProperties: resolvedProperties,
                            fontSizePx: style.text.fontSize ?? 16,
                            declaredLineHeightPx: style.text.lineHeight,
                            declaredNormal: style.text.lineHeightIsNormal)))
                    // Wave-56 L19 U3 — `contain: size | strict`
                    // (css-contain-2 §3.1): the content stops sizing the box.
                    // Inside applyBoxDecoration, so padding, border and
                    // declared sizes around it still count. Identity for every
                    // component without size containment.
                    .engineSizeContainment(SizeContainment.axes(of: component))
                    // Wave 58 (L9 U5): the outside marker of a box that is a
                    // list item by its own `display`.
                    .modifier(ownOutsideMarker(style: style))
                    .applyBoxDecoration(style, under: underLayer(style: style)))
            // Stage 2: non-negative-z positioned children attach via
            // `.overlay` ON the painted box — SwiftUI overlays paint
            // above everything applied so far, which is exactly step 8
            // (above the ancestor's background/border). The inner inset
            // pads the child ZStack from the border box down to the
            // PADDING box: css-position-3 §3.1 makes the positioned
            // ancestor's padding box the containing block, so `top:0 /
            // left:0` lands just INSIDE the border band. As a bonus the
            // overlay never feeds back into the container's measured
            // size — out-of-flow boxes don't size their ancestors
            // (css-position-3 §2.1), where the old shared ZStack let a
            // large abspos child inflate an auto-sized parent.
            // Wave 60: the negative children count from the padding edge of the box, so they go behind it before its margins
            // are drawn around it (a host that draws opacity or a transform holds them itself, StackingContext).
            let grounded = negativeZChildren.isEmpty || !wptCaptureMode
                ? decoratedBox
                : layered(negativeZChildren, AnyView(negativeLayer(style: style)), on: decoratedBox, behind: true, style: style)
            // Wave 62: positioned boxes of the flow that come after one of them are drawn at their turn.
            let withOverlay = overlaid(overlayChildren, on: grounded, style: style)
            // Stage 3: the group half of the style chain wraps box AND
            // overlay — parent opacity/filter/transform/margin apply to
            // positioned descendants too (they create stacking and
            // containing contexts, css-transforms-1 §3 / css-color-4
            // §2.1), which is why the overlay attaches BETWEEN the
            // halves and not after the finished chain.
            // Wave 59: a backdrop root keeps a picture of the box for the
            // backdrop filters below it (identity outside the backdrop passes).
            let grouped = stickyRoom(withOverlay, style: style)
                .backdropRoot(backdropPass != .disabled
                              && BackdropRootRule.establishes(displayProperties(now: now)), id: component.id)
                .applyGroupEffects(style)
            // Wave 63: a plain `if`, so that a box that has nothing to do with a sticky one gets no view more.
            let groupedBox = style.hasStickyPart
                ? AnyView(grouped.stickyMoved(style).applyRoom(style))
                : AnyView(grouped.applyRoom(style))
            // Phase 7 step 4: apply per-child positioning after container
            // selection so absolute/relative offsets stack on top of the
            // fully-styled element. Identity when position/zindex unset.
            // Wave 5: negative-z positioned children attach OUTSIDE the
            // styled box via `.background` — SwiftUI paints an outer
            // .background behind everything applied so far, which is
            // exactly Appendix E step 3 (behind this element's own
            // background). Their PositionApplier offsets anchor at the
            // same top-leading origin the overlay uses.
            let styledBox = negativeZChildren.isEmpty || wptCaptureMode
                ? groupedBox
                : layered(negativeZChildren, AnyView(negativeLayer(style: style)), on: groupedBox, behind: true, style: style)
            // Lane IOS-COLLAPSE (CSS 2.1 §8.3.1) — the hoisted bands: a
            // first-top / last-bottom child margin that collapses THROUGH
            // this unpadded/unbordered parent becomes TRANSPARENT outer
            // spacing attached AFTER applyStyle, so the parent's
            // background/borders (painted inside applyStyle) can never
            // cover the escaped region — the browser's collapse-through
            // geometry. The plan already BAKES the §8.3.1 max() rule
            // against the parent's DECLARED own margin (containerPlan reads
            // component.properties, never the override-folded style — the
            // fix for the nested double-count), so we consume the final
            // band directly. (nil plan / 0,0 → view tree unchanged.)
            // Lane UAM (BD-RC3): in WPT capture the plan ALSO folds each
            // child's UA default block margins (the browser-ref renders
            // with its UA sheet intact — a `<p>` child keeps its 1em).
            // wptCaptureMode is false on every property-fixture path, so
            // the 327 dark-stage baselines take the identity branch and
            // stay byte-identical.
            // Wave 42 (lane W5) — a §9.5.2-clearance-covered container
            // SUPPRESSES its §8.3.1 hoist band exactly like its per-child
            // overrides (the T4 wrapper would otherwise paint a 16px band
            // ABOVE the styled box on top of the cleared child's 20px
            // applied margin — two emulations moving one margin). This is
            // the SECOND containerPlan call site; the child-loop site in
            // contentOrPlaceholder suppresses with the same predicate, so
            // the two can never disagree about scope membership.
            let clearanceSuppressed =
                clearanceScopePlan?.scopeIds.contains(component.id) == true
            let hoistPlan = clearanceSuppressed
                ? nil
                : MarginCollapse.containerPlan(component: component, style: style,
                                               uaBlockMargins: wptCaptureMode,
                                               verticalFlow: verticalBlockFlowZ2() != nil,
                                               above: blockEdgesAbove)
            // Wave 26 (lane RES residual 3a): a composed ROOT's band is owned
            // by the harness's root-stack fold, which folds this exact number
            // into the same §8.3.1 max() as the root's own margin. Emitting it
            // here too would ADD where the browser takes ONE max — see
            // HoistBandSuppressedForKey for the worked example and why
            // subtraction cannot express it. The channel names one id and the
            // extractor's ids are hierarchical, so a nested container never
            // matches and keeps its band byte-identically.
            let bandSuppressed = MarginCollapse.suppressesHoistBand(
                suppressedForId: hoistBandSuppressedFor, componentId: component.id)
                // Wave 60: the parent's plan holds these margins already.
                || marginCollapseOverride?.ownsBands == true
            let bandTop = bandSuppressed ? 0 : (hoistPlan?.hoistTop ?? 0)
            let bandBottom = bandSuppressed ? 0 : (hoistPlan?.hoistBottom ?? 0)
            let banded = bandTop > 0 || bandBottom > 0
                ? AnyView(styledBox.padding(EdgeInsets(top: bandTop, leading: 0,
                                                       bottom: bandBottom, trailing: 0)))
                : styledBox
            let positioned = PositionApplier.apply(
                // Wave 62: a lifted box stands around its static place, not behind it.
                component.meta?.staticAxes?.shared(banded) ?? banded,
                aggregate: style.layout7,
                // Wave 56 (lane L5): `left`/`right` stay physical in an RTL container.
                rtlOrigin: PositionedRtlOrigin.decide(component.properties),
                zoom: style.zoom
            )
            // Wave 5 — `float: right | inline-end` (LTR: both anchor to
            // the containing block's right edge, CSS 2.1 §9.5.1 rule 1).
            // The greedy frame claims the containing block's width and
            // parks the styled box at its trailing edge — the harness-
            // scale half of float semantics (no sibling wrap-around).
            // left/inline-start floats already sit at the left edge in
            // this block-flow renderer, so they need no wrap.
            // Wave 7 (#33) — attach the interaction listeners on the
            // finished box. Gated per condition: a component without
            // hover/active/focus buckets attaches NOTHING (identity
            // branches inside InteractionBridge), keeping the
            // pre-wave-7 view hierarchy for the whole static corpus.
            Group {
                // Wave 59 (L9): in a right-to-left block the left float needs it (FloatSide).
                if let side = FloatSide.alignment(style.layout7?.float, rtl: outerDirection == .rightToLeft) {
                    positioned.frame(maxWidth: .infinity, alignment: side)
                } else {
                    positioned
                }
            }
            // Wave 57 (L6 U1) — an inline box's side borders stay outside its
            // vertical line (CSS 2.1 §10.8.1); WPT capture only.
            .modifier(VerticalInlineOverhang(insets: wptCaptureMode
                ? VerticalInlineBox.overhang(component, effective: resolvedProperties) : nil))
            .modifier(InteractionBridge(wantsHover: wantsCondition("hover"),
                                        wantsActive: wantsCondition("active"),
                                        wantsFocus: wantsCondition("focus"),
                                        hovered: $isHovered,
                                        pressed: $isPressed,
                                        focused: $isFocused))
        }
    }

    // MARK: - Container selection

    // Wave 8 (lane IOS paint-order): the old `layoutContainer` wrapper
    // — which ZStacked absoluteOverlay INSIDE the style chain — is
    // gone. Absolutely-positioned children now attach in styledContent
    // as an `.overlay` BETWEEN applyBoxDecoration and applyGroupEffects
    // so they paint above the container's background/border (CSS 2.1
    // Appendix E step 8 vs steps 2–4); see the three-stage build there.

    /// Wave 24 (lane GAPS-I) — this component's css-gaps-1 gap
    /// decorations, or nil when it declares none of the family. Read by
    /// the flex container branches below (the painter) and by the child
    /// loop (the per-item anchor gate).
    private var gapDecorationsConfig: GapDecorationsConfig? {
        // Wave 57 (L6 U3): a vertical container's gutters go by the turned axes.
        let vertical = wptCaptureMode && VerticalFlowSides.of(resolvedProperties) != nil
        return GapDecorationsExtractor.extract(
            from: vertical ? flowProperties(resolvedProperties) : component.properties)
    }

    /// The normal-flow container for this component's IN-FLOW children
    /// (block / flex / grid selection). Split out of the container
    /// build by the wave-3 absolute-positioning fix so the overlay wrap
    /// composes around any container kind.
    @ViewBuilder
    private func flowContainer(style: ComponentStyle) -> some View {
        // Phase 2: resolve gap via the new GapApplier. Row gap for vertical
        // stacks, column gap for horizontal. Zero when no gap/row/col-gap
        // is set on the IR.
        let gap = GapApplier.resolve(style.spacing.gap, context: style.spacing.context)
        // Phase 7 step 3: grid container selection. Runs ahead of the
        // flex-wrap branch so grid containers with wrap hints still
        // route to the LazyVGrid / Grid path.
        //
        // BUT: skip the grid path entirely when the component has no
        // children. SwiftUI's `LazyVGrid(columns: [.adaptive(...)])` is
        // greedy — with zero items it still expands to fill its parent's
        // available width (358 px in CaptureCanvas). Android's
        // LazyVerticalGrid + `wrapContentSize()` hugs content tight on
        // empty input, and web (post fit-content fix) does the same. The
        // visual-test fixtures Grid_Simple / Grid_ThreeCol /
        // Grid_FixedTracks have `display: grid` set but no children, so
        // they rendered ~358 px on iOS vs ~80–200 px on Android/web,
        // dragging the cross-platform SSIM down to 0.35–0.49.
        //
        // For an empty grid, "grid layout" has nothing to express anyway —
        // there are no items to place into tracks. Routing through the
        // block path (VStack(alignment: .leading)) makes iOS hug the
        // PlaceholderLabel just like the other platforms.
        // Wave 3: only IN-FLOW children count — a container whose only
        // children are absolutely positioned has zero flex/grid items
        // (css-flexbox-1 §4 / css-grid-1 §6) and lays out like an empty
        // block, exactly as the web reference does.
        let hasChildren = !inFlowChildren.isEmpty
        let gridKind: ContainerDecision.ContainerKind? = {
            guard hasChildren, let agg = style.layout7 else { return nil }
            // Explicit templates / auto-flow pick their container kind;
            // a bare `display: grid` with children (no template at all)
            // still IS a grid per css-grid-1 — a single auto column —
            // so route it through the CSS grid layout too instead of
            // falling to the legacy 2-col adaptive LazyVGrid.
            if let k = GridApplier.containerKind(for: agg) { return k }
            return agg.display == .grid ? .lazyVGrid : nil
        }()
        // Phase 7 step 2: route flex containers through the wrap
        // FlowLayout when `flex-wrap: wrap|wrap-reverse` is set.
        if let flow = multicolBoxFlow(style: style) {
            // Wave 58 (L4): boxes known to the pixel, drawn by a fragmentation plan.
            flow
                .environment(\.gridStretchHeight, nil)
                .environment(\.fillsLine, false)
                .environment(\.fillsColumn, false)
                .environment(\.flexStretchWidth, nil)
                .environment(\.wptBlockFlowFillWidth, nil)
                .environment(\.marginCollapseOverride, nil)
                .environment(\.containingBlockWidth, flow.size.width)
                .environment(\.containingBlockHeight, nil)
                // The column is the containing block, not a box further out with a `max-height`.
                .environment(\.verticalWrapLimit, nil)
                .environment(\.inheritedTextProperties, InheritedText.inheritable(from: resolvedProperties))
        } else if let plan = multicolPlaced {
            // Wave 59 (L1): absolute boxes cut with their containing block; the pieces are plain px boxes.
            MulticolPlacedView(plan: plan)
                .environment(\.gridStretchHeight, nil)
                .environment(\.fillsLine, false)
                .environment(\.fillsColumn, false)
                .environment(\.flexStretchWidth, nil)
                .environment(\.wptBlockFlowFillWidth, nil)
                .environment(\.marginCollapseOverride, nil)
                .environment(\.containingBlockWidth, plan.width)
                .environment(\.containingBlockHeight, nil)
                .environment(\.verticalWrapLimit, nil)
        } else if multicolGridRows != nil, let box = multicolBox(style: style) {
            // Wave 59 (L2): a grid in balanced columns breaks between its rows.
            MulticolGridRowsLayout(count: box.used.count, gapPx: CGFloat(box.gapPx)) {
                contentOrPlaceholder(style: style)
            }
        } else if let kind = gridKind {
            // Grid path — LazyVGrid / LazyHGrid / iOS 16 Grid.
            // Wave 60: with the rules in its gaps (GridGapRules).
            let rules = gapDecorationsConfig
            let isRuled = rules?.isActive == true && (component.text ?? "").isEmpty
            gridContainer(kind: kind, style: style, gap: gap)
                .modifier(GridGapRulesView(config: isRuled ? rules : nil, cells: isRuled
                    ? GridGapRules.cells(FlexboxApplier.sorted(inFlowChildren), style.layout7 ?? LayoutAggregate()) : []))
        } else if let layoutAgg = style.layout7,
           layoutAgg.display == .flex,
           layoutAgg.flexWrap == .wrap || layoutAgg.flexWrap == .wrapReverse {
            // Wave 48 (lane W7) — column-direction wrap: `flex-flow:
            // column wrap` lays its lines side by side HORIZONTALLY
            // (css-flexbox-1 §9.3 with a block main axis), which the
            // row-only FlowLayout could not express — WPT css-gaps
            // flex-gap-decorations-043/045 rendered as stacked rows.
            // Gated to plain `.wrap`: FlowLayout implements no reverse
            // line ordering (its named TODO), and both wave48-cal
            // wrap-reverse column tests pass on the row behaviour today.
            let verticalWrap = layoutAgg.flexWrap == .wrap
                && (layoutAgg.flexDirection == .column
                    || layoutAgg.flexDirection == .columnReverse)
            FlowLayout(
                horizontalSpacing: gap.column,
                verticalSpacing: gap.row,
                // Wave 25 (CAL-RC5): the cross-axis inputs §8.4/§9.6 need.
                // `alignItems` nil is the CSS initial `normal` → stretch,
                // so the wrap path finally sizes a width-only item to its
                // line (flex-gap-decorations-001/002 rendered empty).
                alignItems: layoutAgg.alignItems,
                // Only an explicit CSS cross size creates leftover space
                // for align-content to distribute — the same definiteness
                // test CSSFlexLayout applies on the nowrap path. Wave 48:
                // the cross axis of a COLUMN container is inline, so the
                // signal swaps to the declared width there.
                definiteCross: verticalWrap
                    ? style.size.width != nil
                    : style.size.height != nil,
                leastCross: wptCaptureMode && !verticalWrap ? FlexAutoMargins.leastContent(style, horizontal: false) : nil,
                // …and §9.6 distributes only under normal/stretch. Nil
                // (undeclared) is the initial `normal`, so the default
                // path is unchanged; a declared center/space-* keyword
                // now leaves the lines at their hypothetical cross size,
                // matching the Compose lane's FlexWrapLines gate.
                alignContent: layoutAgg.alignContent,
                // Wave 47 (lane Z7): §8.2 justify-content per wrapped
                // line — the same keyword the nowrap path already
                // honors, distributed by CSSFlexMath.mainOffsets.
                justifyContent: layoutAgg.justifyContent,
                // …and the definite-main signal that lets the Layout
                // claim the declared main size so the distribution sees
                // the free space (wave 48: the main axis of a column
                // container is block, so the signal swaps to height).
                definiteMain: verticalWrap
                    ? style.size.height != nil
                    : style.size.width != nil,
                // Wave 48: transpose every step onto the column axis.
                vertical: verticalWrap,
                // Wave 58 (L30 U4): column-reverse mirrors each column.
                // Wave 60: and row-reverse each row.
                reverse: verticalWrap ? layoutAgg.flexDirection == .columnReverse
                    : wptCaptureMode && layoutAgg.flexDirection == .rowReverse,
                // Wave 60: the lines from the other side, and a column as long as its box may be.
                reversedLines: wptCaptureMode && layoutAgg.flexWrap == .wrapReverse,
                mostMain: verticalWrap && wptCaptureMode && style.size.height == nil
                    ? SizeApplierResolve.exact(style.size.maxHeight, ctx: style.spacing.context, parent: 0, allowPercent: false) ?? .infinity
                    : nil,
                idealIsOneLine: wptCaptureMode,
                textRounding: wptCaptureMode ? 0.5 / BorderPixelSnap.scale : 0
            ) {
                contentOrPlaceholder(style: style)
            }
            // Wave 24 (lane GAPS-I): the gap-decorations painter. This
            // is the WRAP flex path — the only one that can produce the
            // multi-line geometry the css-gaps flex tests exercise. The
            // modifier is a no-op (returns the container unchanged) for
            // every container without an active rule, which is all of
            // the committed corpus.
            .gapDecorations(gapDecorationsConfig,
                            mainHorizontal: !(layoutAgg.flexDirection == .column
                                                || layoutAgg.flexDirection == .columnReverse),
                            reversed: verticalWrap && layoutAgg.flexDirection == .columnReverse)
        } else {
        // Wave 62: an inline-block with blocks in it is laid out as a block; boxes beside them share a line (BoxLine).
        switch wptCaptureMode && InlineBlockFlow.stacks(component, resolvedProperties) && floatFlow(style: style) == nil ? .block : style.layout.display {
        case .flexRow:
            // Fidelity wave 2 — real CSS flexbox via CSSFlexLayout. The
            // legacy HStack ignored flex-grow/shrink/basis (children
            // stayed at intrinsic size, FR_GrowBasis/FR_ShrinkBasis),
            // couldn't distribute justify-content free space, and never
            // stretched an auto-height child (FR_AlignSelf `d`). The
            // custom Layout implements css-flexbox-1 §8–§9 directly;
            // per-child parameters ride the ItemPlacement layout value
            // attached by ComponentHost (v2 placement contract).
            //
            // BUT only when there ARE children (css-flexbox-1 §4: flex
            // items are the container's in-flow children — an empty
            // container has zero items, so align-items/justify-content
            // have nothing to act on and its own box must not change).
            // The harness's PlaceholderLabel is NOT CSS content: the web
            // reference (apps/web-harness ComponentRenderer.tsx) rewrites
            // display→block for childless flex/grid containers so the
            // label lays out in normal block flow. Routing it through
            // CSSFlexLayout made `align-items: center` vertically centre
            // the label inside the declared height — the 055
            // Flex_AlignCenter regression (baseline/web keep it at the
            // top). Same guard as the empty-grid case below.
            if hasChildren {
                StickyCopies.around(CSSFlexLayout(
                    axis: .horizontal,
                    reverse: style.layout7?.flexDirection == .rowReverse,
                    justify: style.layout7?.justifyContent,
                    alignItems: style.layout7?.alignItems,
                    gap: gap.column,
                    // Only an explicit CSS main/cross size lets the layout
                    // flex against the proposal; otherwise it hugs content
                    // exactly like the web harness's fit-content box.
                    definiteMain: style.size.width != nil,
                    definiteCross: style.size.height != nil || style.size.fillsLine,
                    leastMain: FlexAutoMargins.leastContent(style, horizontal: true),
                    leastCross: FlexAutoMargins.leastContent(style, horizontal: false),
                    leastIsSize: wptCaptureMode
                ), hasStickyCopies) {
                    contentOrPlaceholder(style: style, copiesInStack: hasStickyCopies ? false : nil)
                }
                // Wave 24 (lane GAPS-I): the NOWRAP row path still has
                // item gaps to decorate — flex-gap-decorations-008 paints
                // five column rules on a single overflowing line.
                .gapDecorations(gapDecorationsConfig, mainHorizontal: true)
            } else {
                // Childless flex → block path, exactly like the empty
                // grid: the placeholder hugs top-leading and the outer
                // style chain still paints the declared box (height /
                // padding / background), matching web's display→block.
                // Wave 56 (L15 U5) — a flex row's OWN text is an anonymous flex
                // item (css-flexbox-1 §4), so align-items places it; WPT only.
                let place = wptCaptureMode
                    ? ChildlessFlexText.crossPlace(component, effective: resolvedProperties,
                                                   isStretched: gridStretchHeight != nil || style.size.fillsLine) : nil
                VStack(alignment: .leading, spacing: gap.row) {
                    contentOrPlaceholder(style: style)
                }
                // Fill the definite height only when there is a place to give;
                // a nil maximum keeps the hugging frame of every other box.
                .frame(minHeight: place == nil ? nil : FlexAutoMargins.leastContent(style, horizontal: false),
                       maxHeight: place == nil ? nil : .infinity, alignment: place ?? .topLeading)
            }
        case .flexColumn:
            // Column axis: main = vertical. Same engine as .flexRow —
            // this is what makes `justify-content: space-between`
            // finally act in column direction (FC_SpaceBetween).
            // Same childless guard as .flexRow above: zero flex items →
            // block path so the placeholder is never aligned/justified.
            if hasChildren {
                StickyCopies.around(CSSFlexLayout(
                    axis: .vertical,
                    reverse: style.layout7?.flexDirection == .columnReverse,
                    justify: style.layout7?.justifyContent,
                    alignItems: style.layout7?.alignItems,
                    gap: gap.row,
                    definiteMain: style.size.height != nil || style.size.fillsLine,
                    definiteCross: style.size.width != nil,
                    leastMain: FlexAutoMargins.leastContent(style, horizontal: false),
                    leastCross: FlexAutoMargins.leastContent(style, horizontal: true),
                    leastIsSize: wptCaptureMode
                ), hasStickyCopies) {
                    contentOrPlaceholder(style: style, copiesInStack: hasStickyCopies ? false : nil)
                }
                // Wave 24 (lane GAPS-I): column-direction twin. Here the
                // ITEM gaps are the ROW gaps, so the row-rule-* family
                // paints between items and column-rule-* between lines —
                // the swap lives in GapDecorationSegments.build.
                .gapDecorations(gapDecorationsConfig, mainHorizontal: false)
            } else {
                // Web parity (display→block rewrite for empty containers);
                // see the .flexRow comment for the full rationale.
                VStack(alignment: .leading, spacing: gap.row) {
                    contentOrPlaceholder(style: style)
                }
            }
        case .grid:
            // Grid subset: render as an adaptive LazyVGrid with 2 columns
            // when there ARE children. Empty grids fall through to the
            // block-style VStack path: `LazyVGrid(columns: [.adaptive(...)])`
            // is greedy and expands to fill the parent's available width
            // even with zero items, which mismatches Android (wrap content)
            // and web (fit-content) for the empty Grid_Simple /
            // Grid_ThreeCol / Grid_FixedTracks fixtures. See the gridKind
            // computation above for the matching guard.
            if hasChildren {
                LazyVGrid(
                    columns: [GridItem(.adaptive(minimum: 80), spacing: gap.column)],
                    spacing: gap.row
                ) {
                    contentOrPlaceholder(style: style)
                }
            } else {
                VStack(alignment: .leading, spacing: gap.row) {
                    contentOrPlaceholder(style: style)
                }
            }
        case .inline:
            // Wave 56 (L15 U3) — `<br>` ends a line (CSS 2.1 §9.4.2): an
            // inline host of text and breaks renders as ONE folded paragraph;
            // the HStack put its lines side by side.
            if let floats = floatFlow(style: style) {
                // Wave 60: an inline-block is a block inside, with its floats (CSS 2.1 §9.4.1).
                floatFlowView(floats, style: style)
            } else if RowHostBreaks.folds(component, effective: resolvedProperties) {
                VStack(alignment: .leading, spacing: 0) {
                    contentOrPlaceholder(style: style, interleaveRuns: true, hostIsRow: true)
                }
            } else {
                HStack(alignment: .firstTextBaseline, spacing: 4) {
                    contentOrPlaceholder(style: style)
                }
            }
        case .none:
            EmptyView()
        case .block:
            // Lane ios-multichild-multicol — Android parity: Compose
            // flips a block container carrying ColumnCount/ColumnWidth to
            // DisplayType.MULTI_COLUMN and distributes ALL its children
            // greedily across the used columns
            // (MultiColumnDistributionLayout). Route the multi-child
            // family through the mirroring MulticolGreedyLayout; the
            // single-child family keeps the vertical stack below, where
            // the wave-9 column fill basis and the wave-10 fragmentation
            // pass already own its parity (byte-identical under the gate).
            if wptCaptureMode, let table = columnTable(style: style) {
                // Wave 57 (L11 U6) — HTML §4.9.11: a table with spans goes on
                // real tracks; the row boxes have no paint of their own.
                spannedTable(table.grid, widths: table.widths)
            } else if wptCaptureMode, let grid = VerticalTableGrid.of(component, properties: resolvedProperties) {
                // Wave 58 (L6) — a vertical table: shared row and column sizes,
                // collapsed borders as grid lines. What VerticalTableGrid does
                // not model goes on to the row-by-row plan below.
                verticalTable(grid)
            } else if !HuggedColumn.aligns(component, resolved: resolvedProperties, style: style, capture: wptCaptureMode),
                      let track = tableTrackPlan() {
                // Wave-34 lane T (T1) — CSS 2.1 §17.6.1 separated-borders
                // TRACK placement, composed-WPT capture ONLY (the gate
                // lives in tableTrackPlan): a declared `table` /
                // `table-row-group` / `table-row` box places its children
                // on the §17.6.1 tracks instead of stacking them in the
                // VStack. The row is the one that matters — its cells run
                // in the INLINE direction, and iOS stacked them
                // vertically, which is why abspos-container-change-
                // dynamic-001's lime abspos landed at (16,38) instead of
                // the reference's (33,18). The dark-stage 327 corpus never
                // sets wptCaptureMode and declares no table display at
                // all, so its block containers keep the VStack byte-
                // identically.
                TableSeparatedLayout(
                    axis: track.axis,
                    spacing: track.spacing,
                    bandWidth: track.bandWidth,
                    bandHeight: track.bandHeight,
                    fromRight: track.fromRight,
                    fromBottom: track.fromBottom
                ) {
                    // Same content pass as every other container — the
                    // sorted in-flow children become the layout's
                    // subviews IN ORDER (abspos children ride the
                    // overlay, not this).
                    contentOrPlaceholder(style: style)
                }
                // The table box publishes its used spacing for the rows
                // below it; a row / row group publishes nothing and lets
                // its table's value flow through untouched.
                .environment(\.tableBorderSpacing, track.publish ?? tableBorderSpacing)
                // Wave 57 (L6 U4): the table's own mode, for its rows only.
                .environment(\.verticalTableFlow,
                             track.publish != nil ? ownVerticalTableFlow : verticalTableFlow)
                // Wave 52 L8 (M-E): only the TABLE (the one plan that
                // publishes spacing) harvests its UA-only <col>/<colgroup>
                // widths; row groups and rows pass the map through.
                .environment(\.tableCellColumnWidths, track.publish != nil && ownVerticalTableFlow == nil
                    // (A vertical table's columns are heights: no width floor.)
                    ? TableBoxTree.cellColumnWidths(
                        table: component,
                        inherited: InheritedText.inheritable(from: resolvedProperties))
                    : (track.publish != nil ? [:] : tableCellColumnWidths))
            } else if let text = multicolTextColumns(style: style) {
                // Wave 58 (L27): the container's own text, one label per column.
                HStack(alignment: .top, spacing: text.gapPx) {
                    ForEach(Array(text.columns.enumerated()), id: \.offset) { _, column in
                        inlineRunLabel(column, style: text.style, isFirst: true)
                            .frame(width: text.widthPx, alignment: .topLeading)
                    }
                }
            } else if multicolLine(style: style) != nil {
                // Wave 60: a paragraph with members; its label is cut into the columns.
                contentOrPlaceholder(style: style, interleaveRuns: true)
            } else if let plan = multicolParagraphs(style: style) {
                // Wave 60: headings and paragraphs, cut between two lines.
                MulticolSliceWindows(plan: plan.plan, containerWidthPx: plan.widthPx) { contentOrPlaceholder(style: style) }
            } else if let box = multicolRunStrip.flatMap({ _ in multicolBox(style: style) }),
                      let plan = multicolRunStrip?.plan(in: box) {
                // Wave 57 (L7 U2): text and blocks as one strip, cut per column
                // (MulticolRunStrip owns every gate); one subview per run.
                MulticolSliceWindows(plan: plan, containerWidthPx: box.widthPx) {
                    contentOrPlaceholder(style: style, interleaveRuns: true)
                }
            } else if multicolDistributes(style: style),
                      // Text of the container itself would be one more strip item.
                      component.text?.isEmpty != false,
                      let slices = multicolBox(style: style)?.slicePlan(
                        children: FlexboxApplier.sorted(inFlowChildren),
                        hasAbsposChildren: !outOfFlowChildren.isEmpty) {
                // Wave 56 (L17): a child cut by a column edge shows as one
                // window per column band (css-break-3 §4) instead of whole;
                // MulticolSlicePlan owns every gate.
                MulticolSliceWindows(plan: slices.plan, containerWidthPx: slices.widthPx) {
                    contentOrPlaceholder(style: style)
                }
            } else if multicolDistributes(style: style) {
                // ── X3 (wave 45): the iOS FLOAT-STRIP seam ──────────────
                // The wave-44 U8 strip model (CSS 2.1 §9.5 floats +
                // §9.5.2 clearance inside css-multicol-1 column boxes)
                // was pure-module-only on iOS: this branch never
                // delivered the float-clearance plan, so the CSS2
                // floats-clear-multicol family stacked its 250px floats
                // in-flow (wave-44 capture: red container band exposed,
                // cleared box at the top of the wrong column). Two
                // consumers, ONE decision (the Compose MultiColumnApplier
                // principle): the layout gets the proven specs as a
                // PARAMETER — a SwiftUI Layout cannot inject environment
                // into its subviews — and the SAME engagement's zero-flow
                // plan is published on the floatClearancePlan environment
                // BELOW, so floats measure zero-flow exactly when the
                // layout places by strip offsets.
                // Per-subview specs through the shared classifier, in the
                // exact contentOrPlaceholder order (leading text first) —
                // capture-gated like the roles hook, so the dark stage
                // threads nil by construction.
                let stripSpecs: [MulticolSpannerFlow.ChildSpec]? = wptCaptureMode
                    ? MulticolSpannerFlow.specsFor(
                        children: FlexboxApplier.sorted(inFlowChildren),
                        leadingText: component.text?.isEmpty == false)
                    : nil
                // The composition-time used-column GEOMETRY (count for the
                // N>1 gate, width for the W3 slice row below), through the
                // SAME MulticolMath + gap lane the layout itself resolves
                // with (the declared content-box width is the layout's
                // proposed width in the composed canvas).
                let stripUsed: MulticolMath.UsedColumns? =
                    flexContentSize(style: style, vertical: false)
                    .flatMap {
                        MulticolMath.usedColumns(
                            availableWidthPx: Double($0),
                            requestedCount: style.columns?.count,
                            requestedWidthPx: style.columns?.widthPx,
                            gapPx: Double(multicolUsedGapPx(style: style)))
                    }
                // The ONE engagement decision (columns tree owns the
                // gates): definite block-size, N>1, horizontal-tb, proven
                // specs + the shared pre-measure predicate. The definite
                // H gate reads the DECLARED height through the same
                // resolver lane as definiteBorderBox (paddings do not
                // matter for the >0 gate; the layout takes the live
                // proposed height as its H).
                let stripSeam = MulticolFloatStrip.engagedStrip(
                    specs: stripSpecs,
                    columnFillAuto: style.columns?.fillAuto == true,
                    definiteColumnBlockSizePx: ContainingBlockBasis
                        .definiteBorderBox(style: style, vertical: true)
                        .map(Double.init),
                    usedColumnCount: stripUsed?.count ?? 1,
                    horizontalWritingMode: WritingModeExtractor.extract(
                        from: resolvedProperties)?.isVertical != true)
                if let stripSeam, let stripUsed {
                    // ── W3 (wave 48): the css-break-3 §4 SLICE REPLAY ───
                    // The measure half the X3 seam still lacked: placing
                    // each child once in its anchor column left float ink
                    // taller than one column overflowing below it
                    // (wave48-cal iOS: aqua rows 111–360 vs the refs'
                    // sliced 111–210 on all 8 floats-clear-multicol
                    // cells). iOS fragments via renderer-composed clones
                    // (the wave-10 multicolFragmentRow precedent), so the
                    // row composes ONE clone of the whole strip content
                    // per used column; each MulticolFloatStripSliceLayout
                    // measures the clone under the zero-flow plan
                    // published below, builds the shared FS geometry, and
                    // shifts by −band·h behind .clipped() — exactly
                    // Compose's drawWithContent clip+translate replay,
                    // re-composed instead of re-drawn. Engagement (and
                    // EVERY strip decline, incl. the §7.1 C==0 balance
                    // case) was decided pre-measure by engagedStrip above
                    // — the Compose decline discipline's composition-time
                    // mapping (see MulticolFloatStripSlice.swift).
                    HStack(alignment: .top, spacing: multicolUsedGapPx(style: style)) {
                        // One slice window per used column — a band past
                        // the strip's ink shows an empty column, and the
                        // N-cap clip (css-overflow-3 §2) is structural.
                        ForEach(0..<stripUsed.count, id: \.self) { band in
                            MulticolFloatStripSliceLayout(
                                specs: stripSeam.specs,
                                columnFillAuto: stripSeam.columnFillAuto,
                                bandIndex: band,
                                columnCount: stripUsed.count,
                                columnWidthPx: stripUsed.widthPx,
                                columnGapPx: Double(multicolUsedGapPx(style: style))
                            ) {
                                // The SAME content pass as every container
                                // — the sorted in-flow children, cloned
                                // per column exactly like the wave-10
                                // fragment row clones its single child.
                                contentOrPlaceholder(style: style)
                            }
                            // The slice window: the layout claims exactly
                            // (W, h), so clipping to bounds IS clipping to
                            // the css-break-3 §4 column band.
                            .clipped()
                        }
                    }
                    // css-multicol-1 §2: the children's containing block
                    // is the COLUMN box — the same per-clone override the
                    // wave-10 fragment row publishes, so percent widths
                    // resolve against W, not the container width.
                    .environment(\.containingBlockWidth, CGFloat(stripUsed.widthPx))
                    // X3 (wave 45): the paint half — the engaged strip's
                    // §9.5.2 zero-flow plan (floats report zero flow
                    // height at their slot; ClearanceZeroFlow consumes it
                    // in the clones' block child loops). One decision,
                    // two consumers: the same engagement that composed
                    // this row published this plan.
                    .environment(\.floatClearancePlan, stripSeam.zeroFlowPlan)
                } else {
                    MulticolGreedyLayout(
                        // The §3 inputs, straight from the typed config —
                        // the same fields MulticolMath consumes everywhere.
                        requestedCount: style.columns?.count,
                        requestedWidthPx: style.columns?.widthPx,
                        // The used gap through the single shared resolver,
                        // so slots, fill basis and fragment plan agree.
                        gapPx: multicolUsedGapPx(style: style),
                        // Wave-21 wiring hook (lane MULTICOL): per-subview
                        // spanner-flow roles in contentOrPlaceholder order
                        // (leading text first) — capture only; nil keeps
                        // the dark-stage greedy layout byte-identical.
                        roles: wptCaptureMode
                            ? MulticolSpannerFlow.rolesFor(
                                children: FlexboxApplier.sorted(inFlowChildren),
                                leadingText: component.text?.isEmpty == false)
                            : nil,
                        // Wave-43 lane V6 — css-overflow-4 §5.3 `continue:
                        // discard`, from the typed columns config (the
                        // "Continue" IR property, DISCARD keyword).
                        // Threaded unconditionally because only the
                        // roles-gated spanner-flow branch consumes it —
                        // roles are nil outside capture, so the dark
                        // stage stays byte-identical (Compose threads the
                        // same flag via MultiColumnConfig.continueDiscard).
                        discardOverflow: style.columns?.continueDiscard ?? false,
                        wholeBoxes: wptCaptureMode && component.text?.isEmpty != false
                            && MulticolWholeBoxes.runDown(FlexboxApplier.sorted(inFlowChildren)),
                        wholeLeads: wptCaptureMode
                            ? MulticolWholeBoxes.leads(FlexboxApplier.sorted(inFlowChildren), fontPx: Double(style.text.fontSize ?? 16)) : [],
                        wholeTrail: wptCaptureMode ? MulticolWholeBoxes.trail(FlexboxApplier.sorted(inFlowChildren), fontPx: Double(style.text.fontSize ?? 16)) : 0
                    ) {
                        // Same content pass as every container: leading
                        // text (if any) and the sorted in-flow children
                        // become the layout's subviews IN ORDER — exactly
                        // the measurables Android's RenderContent hands
                        // its distribution layout (leading text included).
                        contentOrPlaceholder(style: style)
                    }
                    // X3 (wave 45): the clearance scope plan the
                    // plain-VStack branch publishes (wave-42 W5) — this
                    // branch simply never delivered it before X3. Outside
                    // capture it reduces to the inherited ambient value
                    // (clearanceScopePlan's wptCaptureMode guard), so the
                    // re-publish is the identity for the frozen corpus.
                    .environment(\.floatClearancePlan, clearanceScopePlan)
                }
            } else if let corner = verticalBlockStartCorner,
                      let childId = inFlowChildren.first?.id {
                // Wave 56 (L16 U3): one in-flow child with its own writing
                // mode stands at the block start, as wide as its content.
                contentOrPlaceholder(style: style)
                    .environment(\.verticalFlowScopeZ2, true)
                    .environment(\.verticalBlockStartOwner, childId)
                    .modifier(VerticalStaticModifier(origin: { box, size in
                        CGPoint(x: VerticalFlowStart.origin(box.width, size.width, atEnd: corner.right),
                                y: VerticalFlowStart.origin(box.height, size.height, atEnd: corner.bottom))
                    }))
            } else if let atoms = wptCaptureMode ? VerticalBoxLine.plan(component) : nil {
                // Wave 58 (L5 U1) — a vertical line made of words and inline
                // blocks, wrapped at the available inline size (§7.3.1).
                VerticalBoxLineLayout(
                    atoms: atoms,
                    // The own height or `max-height` comes first (U6).
                    limitPx: VerticalWrapLimit.of(style) ?? VerticalUprightGate.budgetPx(
                        style: style, parentLimitPx: verticalWrapLimit ?? verticalScrollerLimit,
                        viewport: styleViewport, wptCaptureMode: wptCaptureMode),
                    rightToLeft: WritingModeExtractor.extract(from: resolvedProperties)?.mode == .verticalRl
                ) {
                    contentOrPlaceholder(style: style)
                        // Wave 59: in a vertical block flow only the line fills the height, not its words.
                        .environment(\.verticalFlowScopeZ2, false)
                }
                // In a wider box the first line of `vertical-rl` is at the right.
                .modifier(VerticalRunEdgeModifier(atRight: VerticalRunEdge.standsAtRight(
                    mode: WritingModeExtractor.extract(from: resolvedProperties)?.mode ?? .horizontalTb,
                    properties: component.properties)))
            } else if let line = wptCaptureMode
                        ? VerticalInlineLine.of(component, effective: resolvedProperties) : nil {
                // Wave 57 (L6 U2) — a check box / radio and its label on one
                // vertical line (VerticalInlineLine owns the shape).
                VerticalInlineLineLayout(line: line) {
                    contentOrPlaceholder(style: style)
                        // On this line the control brings no line box of its own.
                        .environment(\.inlineAtomRunMember, true)
                }
            } else if let verticalBlockRtl = verticalBlockFlowZ2() {
                // ── Wave 47 (lane Z2): the VERTICAL block-flow seam ─────
                // css-writing-modes-4 §6: under vertical-rl/-lr the
                // block-flow direction is HORIZONTAL, so this container's
                // block-level children stack side-by-side (right→left for
                // vertical-rl) via VerticalBlockFlowLayout instead of the
                // VStack below. Every gate — WPT capture only (the
                // wave-19+ dark-stage precedent), the container's USED
                // writing mode vertical (inherited via resolvedProperties),
                // NO inline-level child (inline-LEVEL boxes flow along the
                // INLINE axis, i.e. exactly the VStack this replaces —
                // css-position position-absolute-center-002's green box of
                // inline-block spans IS the reference render), and no
                // leading text (a text run's vertical flow is the
                // VerticalTextFlowLayout lane's) — lives in
                // verticalBlockFlowZ2, which also logs the one modeled
                // gap (horizontal-axis §8.3.1 collapse) once. The Compose
                // twin is ComponentRenderer.kt's Z2 seam.
                VerticalBlockFlow(blockRtl: verticalBlockRtl,
                                  // Wave 58 (L5 U7): only a flow made there starts at the bottom.
                                  fromBottom: VerticalTextAmongBlocks.isRewritten(component)
                                    && WritingModeExtractor.extract(from: resolvedProperties)?.mode == .sidewaysLr,
                                  // Also the fill of a vertical parent (above).
                                  hasOwnHeight: style.size.height != nil || style.size.minHeight != nil) {
                    // Same content pass as every container — the sorted
                    // in-flow children become the layout's subviews in
                    // order (abspos children ride the overlay, not this).
                    // The children ARE in a modeled vertical flow: unlock
                    // the inline-axis fill / width-fill suppression for
                    // them (verticalFlowScopeZ2's blast-radius doc).
                    contentOrPlaceholder(style: style)
                        .environment(\.verticalFlowScopeZ2, true)
                }
            } else if let floatAvoid = floatAvoidShape {
                // Wave 53 (lane L4) — CSS 2.1 §9.5 float AVOIDANCE, tried
                // before the float runs: k px floats then ONE in-flow BFC root
                // (FloatAvoidPlan's gate G2–G8; G1 = wptCaptureMode). The
                // floats place by §9.5.1 and the BFC goes beside them instead
                // of below the stacked floats (contain-inline-size-bfc-
                // floats-001/-002, display-flow-root-002). Mutually exclusive
                // with blockFloatSegments() by G5; a container inside an active
                // §9.5.2 scope keeps the frozen path (its floats are W5's).
                FloatAvoidLayout(shape: floatAvoid, componentId: component.id) {
                    // Same content pass as every container — the sorted in-flow
                    // children become the layout's subviews in order.
                    contentOrPlaceholder(style: style)
                }
                // Re-publish the §9.5.2 scope plan for DESCENDANT block loops,
                // exactly like the VStack branch (id-keyed, so the identity here).
                .environment(\.floatClearancePlan, clearanceScopePlan)
            } else if let floats = floatFlow(style: style) {
                // Wave 60: text and boxes beside floats (FloatFlowHost), CSS 2.1 §9.5.
                floatFlowView(floats, style: style)
            } else if let floatSegments = blockFloatSegments() {
                // Wave-19 lane FLOAT — CSS 2.1 §9.5 float row packing,
                // composed-WPT capture ONLY (pin P8; the gate lives in
                // blockFloatSegments): consecutive left-floating block
                // siblings pack side-by-side instead of stacking in the
                // VStack (descendant-static-position-001's green+grey
                // pair rendered grey BELOW green here; justify-self-001
                // collapsed its 3/2/5/4 ref rows to a single column).
                // The dark-stage 327 corpus never sets wptCaptureMode,
                // so its block containers keep the VStack byte-identically.
                FloatBlockLayout(
                    // The pure segmentation over the SAME sorted child
                    // array contentOrPlaceholder renders — subview
                    // indices line up by construction (pins P1/P2).
                    segments: floatSegments,
                    // Mixed-content text renders as a leading subview
                    // BEFORE the children (contentOrPlaceholder's Bug-1
                    // branch) — the layout stacks it first.
                    leadingCount: (component.text?.isEmpty == false) ? 1 : 0,
                    // The VStack's spacing twin for the stacked items.
                    spacing: gap.row,
                    // Wave 56 (L13 U2) — the body's own float row wraps at
                    // the body width (§9.5.1 rule 7).
                    wrapAtContainer: RootFloatForest.isFloatRow(component) || clearanceScopePlan?.wrapRow == component.id
                ) {
                    // Same content pass as every container — the sorted
                    // in-flow children become the layout's subviews in
                    // order (abspos children ride the overlay, not this).
                    contentOrPlaceholder(style: style)
                }
            } else if let line = boxLine(style: style, rowGap: gap.row) {
                // Wave 60: boxes on a line of their own, or among blocks (BoxLine).
                line {
                    contentOrPlaceholder(style: style)
                        .environment(\.inlineAtomRunMember, true)
                }
            } else if let inlineSegments = blockInlineAtomSegments()
                        // Wave 56 (L15 U4) — a lone empty inline-block still
                        // stands on a §10.8.1 line box; WPT capture only.
                        ?? (wptCaptureMode ? SoleInlineBlockStrut.segments(
                                component, effective: resolvedProperties) : nil) {
                // Wave-20 lane W3 — CSS 2.1 §9.4.2 inline atom flow,
                // composed-WPT capture ONLY (pin P19; the gate lives in
                // blockInlineAtomSegments): consecutive inline-level UA
                // widgets / text-only anchors pack into wrapped rows
                // (css-ui appearance-auto-001's sixteen controls in a
                // 500px container) instead of stacking in the VStack.
                // The dark-stage 327 corpus never sets wptCaptureMode,
                // so its block containers keep the VStack byte-
                // identically.
                InlineAtomBlockLayout(
                    // The pure segmentation over the SAME sorted child
                    // array contentOrPlaceholder renders — subview
                    // indices line up by construction (pins P15).
                    segments: inlineSegments,
                    // Per-child atom specs from the SHARED UA geometry
                    // table (UAWidgetIntrinsics — the W2/W3 coordination
                    // point), index-aligned with the sorted children.
                    // Wave-33 C2 — a DECLARED inline-block carries its
                    // geometry on the wire, so its spec comes from the same
                    // predicate that admitted it to the run; everything
                    // else resolves through the UA table as before.
                    specs: FlexboxApplier.sorted(inFlowChildren).map {
                        Self.inlineBlockAtomSpec($0, container: component.properties)
                            ?? SoleInlineBlockStrut.spec(component, effective: resolvedProperties)
                            ?? UAFieldSize.atomSpec(UAWidgetIntrinsics.spec(Self.atomKindOf($0)), $0)
                    },
                    // Two boxes with no whitespace between them touch.
                    spaceAfter: InlineAtomSpacing.after(
                        rendered: FlexboxApplier.sorted(inFlowChildren),
                        siblings: component.children ?? [],
                        outOfFlow: Self.isOutOfFlow),
                    // Mixed-content text renders as a leading subview
                    // BEFORE the children — the layout stacks it first.
                    leadingCount: (component.text?.isEmpty == false) ? 1 : 0,
                    // The VStack's spacing twin for the stacked items.
                    spacing: gap.row
                ) {
                    // Atoms are OPAQUE: their content renders through the
                    // normal chain (W2's widget painting mounts inside) —
                    // this lane owns only their placement.
                    //
                    // Wave-38 lane N1: mark the subtree so the UA-widget
                    // mount hook skips the BLOCK line box (this layout
                    // already builds the run's line box — see
                    // `inlineAtomRunMember`). `.environment` is an inert
                    // modifier, so the Layout's subview list is unchanged.
                    contentOrPlaceholder(style: style)
                        .environment(\.inlineAtomRunMember, true)
                }
            } else {
                huggedColumn(style: style) { VStack(
                    alignment: .leading,
                    spacing: gap.row
                ) {
                    // Wave-32 lane R: the PLAIN block stack is the one
                    // container whose subviews nothing indexes — the three
                    // custom Layouts above (float rows, inline atoms, and the
                    // multicol/flex branches) align their measurables to the
                    // sorted child array plus `leadingCount`, so an extra
                    // anonymous-run subview would shift every one of them.
                    // Interleaving is therefore requested HERE and only here;
                    // every other branch keeps the pre-wave-32 content pass
                    // (leading text, then children) byte-for-byte. See
                    // InlineRunPlan's "HONEST SCOPE" note.
                    contentOrPlaceholder(style: style, interleaveRuns: true, copiesInStack: gap.row == 0 ? true : nil)
                } }
                // Wave 42 (lane W5) — publish the §9.5.2 clearance scope
                // plan for DESCENDANT block containers' child loops (this
                // body's own ForEach reads clearanceScopePlan directly —
                // see its kdoc). Id-keyed, so re-publishing an inherited
                // plan (or nil) is the identity for the frozen corpus.
                .environment(\.floatClearancePlan, clearanceScopePlan)
            }
        }
        }
    }

    // MARK: - §9.5.2 float clearance (wave 42, lane W5)

    /// The clearance scope plan ACTIVE for this container's children:
    /// an ancestor's plan when this container sits inside its scope,
    /// else a fresh resolve at eligible attach points (composed roots /
    /// BFC roots — FloatClearance.resolve's own gate), else whatever the
    /// ambient channel carried (inert outside its scope by id-keying).
    /// Computed — the ForEach consumption sites below must use THIS value
    /// (not the @Environment property) because an environment written on
    /// the VStack is invisible to the SAME body that attaches it, and the
    /// scope root's direct children are exactly where most adjustments
    /// live (negative-clearance-after-adjoining-float's float + clear
    /// are the red root's immediate children).
    private var clearanceScopePlan: FloatClearance.Plan? {
        // Nested scope level: the ancestor's plan covers this container.
        if let p = floatClearancePlan, p.scopeIds.contains(component.id) { return p }
        // Attach is capture-gated like every wave-19+ float path — the
        // dark-stage corpus never sets wptCaptureMode.
        guard wptCaptureMode else { return floatClearancePlan }
        // Fresh resolve (nil for everything but a proven §9.5.2 scope).
        return FloatClearance.resolve(component) ?? floatClearancePlan
    }

    /// The §9.5.2 margin override for one child, or nil: for the cleared
    /// box `appliedTopPx` IS the clearance-adjusted margin; absorbed
    /// chain members carry 0 (see FloatClearance.resolve). Rides the
    /// same `marginCollapseOverride` channel as the §8.3.1 plan — which
    /// is suppressed inside a clearance scope, so exactly ONE emulation
    /// ever moves a given margin.
    private func clearanceOverride(_ child: IRComponent) -> MarginCollapseOverride? {
        guard let adj = clearanceScopePlan?.adjustments[child.id],
              let top = adj.appliedTopPx else { return nil }
        return MarginCollapseOverride(top: CGFloat(top),
                                      bottom: CGFloat(adj.appliedBottomPx ?? 0))
    }

    /// Wave 56 (L16 U3) — the corner this vertical container places its one
    /// orthogonal child from, or nil. Capture-gated like the Z2 seam.
    private var verticalBlockStartCorner: VerticalFlowStart.Corner? {
        guard wptCaptureMode else { return nil }
        return VerticalBlockStartChild.corner(resolvedProperties, inFlow: inFlowChildren,
                                              hasText: component.text?.isEmpty == false)
    }

    /// Wave 57 (L15 U9) — how far this flex box's one baseline item moves
    /// down, or nil. Capture-gated like the rule above.
    private var verticalColumnBaselineDrop: CGFloat? {
        guard wptCaptureMode else { return nil }
        // The list the flex layouts read: VerticalFlexAxes (L6 U3) already places the item of a
        // container it turned, so that one is no COLUMN here and must not drop a second time.
        return VerticalColumnBaseline.drop(flowProperties(resolvedProperties), inFlow: inFlowChildren,
                                           hasText: component.text?.isEmpty == false)
    }

    /// Wave 56 (L16 U3 + U5a) — where an inset-free absolute child goes when
    /// this box's flow is not the plain top-left one; nil keeps the overlay's
    /// corner. The slot beside in-flow content wins over the empty container's
    /// start corner; the two shapes exclude each other.
    private func verticalStaticOrigin(_ child: IRComponent) -> ((CGSize, CGSize) -> CGPoint)? {
        guard wptCaptureMode else { return nil }
        if let slot = VerticalBlockStartChild.slot(owner: verticalBlockStartOwner, component: component,
                                                   merged: resolvedProperties, child: child) { return slot }
        guard VerticalFlowStart.isStatic(child.properties),
              // Wave 57 (L5 U5): positioned or not, an empty sized vertical
              // box gives its start corner.
              let corner = VerticalFlowStart.hostCorner(
                resolvedProperties, inFlowChildren: inFlowChildren.count,
                hasText: component.text?.isEmpty == false) else { return nil }
        return { box, size in
            CGPoint(x: VerticalFlowStart.origin(box.width, size.width, atEnd: corner.right),
                    y: VerticalFlowStart.origin(box.height, size.height, atEnd: corner.bottom))
        }
    }

    // MARK: - Absolute overlay (fidelity wave 3)

    /// Render the absolutely-positioned children on top of the in-flow
    /// content. Each child renders through ComponentRenderer as usual —
    /// its own body applies PositionApplier, whose flexible
    /// top-leading frame + offset resolves top/left against this
    /// ZStack's corner. Declaration order breaks paint ties, matching
    /// CSS tree order within paint step 8 (CSS 2.1 Appendix E).
    ///
    /// Anchoring (wave 8): the caller attaches this as an `.overlay` on
    /// the fully-painted border box, inset by the border band, so
    /// offsets anchor at the PADDING-box corner — exactly the
    /// containing block css-position-3 §3.1 assigns to absolutely
    /// positioned boxes (the ancestor's padding stays INSIDE the
    /// containing block, so `top: 0` overlaps it — matching web).
    /// This replaces the pre-wave-8 content-box approximation, which
    /// also let the container's border stroke paint OVER the children.
    @ViewBuilder
    private func absoluteOverlay(_ children: [IRComponent], style: ComponentStyle) -> some View {
        // Overlay half only — negative-z children paint behind the
        // styled box via the `body` background split (wave 5).
        // Wave 60: percentages and opposite sides count from the box as it was laid out (AbsposUsedBox).
        let noHeight = ContainingBlockBasis.paddingBox(style: style, vertical: true) == nil
            && absposUsedPaddingBoxHeight(style: style) == nil && AbsposUsedBox.needsHeight(children)
        let noWidth = ContainingBlockBasis.paddingBox(style: style, vertical: false) == nil
            && AbsposUsedBox.needsWidth(children)
        // Wave 62: alignment puts a marker in the box as it was laid out.
        let aligns = style.layout7?.display == .flex && children.contains { $0.id.hasSuffix(AncestorLift.place) }
        if wptCaptureMode, noHeight || noWidth || aligns {
            GeometryReader { geo in
                ZStack(alignment: .topLeading) {
                    positionedChildren(style: style, children: children, used: geo.size)
                }
                .frame(width: geo.size.width, height: geo.size.height, alignment: .topLeading)
            }
        } else {
            positionedChildren(style: style, children: children)
        }
    }

    /// Wave 62: the content box as it was laid out (`used`: with its padding), for the marker of a lifted box only.
    private func laidOut(_ child: IRComponent, _ style: ComponentStyle, _ used: CGFloat?, vertical: Bool) -> CGFloat? {
        guard child.id.hasSuffix(AncestorLift.place), let used else { return nil }
        return used - ContainingBlockBasis.paddingBand(style: style, vertical: vertical)
    }

    /// Wave 33 (lane C) — the §3.1 PADDING-box height of an AUTO-height
    /// positioned ancestor, for its abspos children only.
    ///
    /// `ContainingBlockBasis.paddingBox(vertical: true)` answers nil when
    /// this box's own `height` is indefinite, because that basis is built
    /// from the DECLARED size. CSS 2.2 §10.6.4 nonetheless resolves an
    /// abspos percentage height against the containing block's USED
    /// height, and §10.5's degradation to `auto` exempts absolutely
    /// positioned boxes by its own wording. `AbsposCbUsedHeight`
    /// evaluates §10.6.3 statically over the in-flow children and refuses
    /// (nil) everything it cannot know — so this is a pure ADDITION to
    /// what resolves, never an override.
    ///
    /// The `+ paddingBand` converts §10.6.3's CONTENT height into the
    /// §3.1 padding box the caller's channel is denominated in, through
    /// the SAME resolver `paddingBox` subtracts with, so the basis and the
    /// wave-8 overlay anchor cannot drift apart.
    ///
    /// WPT-capture gated, matching the AbsposInsetStretch / AbsposAutoMargin
    /// precedent: every dark-stage baseline render stays byte-identical.
    private func absposUsedPaddingBoxHeight(style: ComponentStyle) -> CGFloat? {
        guard wptCaptureMode else { return nil }
        guard let contentH = AbsposCbUsedHeight.contentHeightPx(
            ancestor: resolvedProperties,
            // meta.sourceTag is the only sighting of a bare `<table>` —
            // the converter never serializes UA defaults (H3's tag lane).
            ancestorTag: component.meta?.sourceTag,
            // Own text / inline runs make the content height a line-box
            // question no static rule can answer (H4).
            ancestorHasOwnContent: !(component.text ?? "").isEmpty
                || !(component.meta?.runs ?? []).isEmpty,
            children: (component.children ?? []).map(\.properties)
        ) else { return nil }
        return CGFloat(contentH) + ContainingBlockBasis.paddingBand(style: style, vertical: true)
    }

    /// Shared renderer for positioned children — used by BOTH halves of
    /// the wave-5 z-split (overlay ≥ 0, background < 0) so environment
    /// resets stay identical.
    @ViewBuilder
    private func positionedChildren(style: ComponentStyle,
                                    children: [IRComponent],
                                    used: CGSize? = nil) -> some View {
        // Inheritance flows into positioned children exactly like flow
        // children (css-cascade-4 — inheritance is by tree, not flow).
        // Wave 6: publish the RESOLVED declarations so children inherit
        // computed values (a var()-valued font-size flows down as px).
        let childInherited = InheritedText.inheritable(from: resolvedProperties)
        // Wave 57 (lane L3) — the lines the children draw, taken once for all.
        let childDecorations = DecorationPropagation.handedDown(
            component, properties: resolvedProperties, received: receivedDecorations)
        // Wave 9 — percent sizes of absolute children resolve against
        // the positioned ancestor's PADDING box (css-position-3 §3.1),
        // matching the wave-8 overlay anchor which already insets by the
        // border band only. The pre-wave-9 content-box approximation
        // subtracted the padding band too, under-resolving `width: 100%`
        // on children of padded ancestors (basis and anchor disagreed).
        let childCB = ContainingBlockBasis.paddingBox(style: style, vertical: false) ?? used?.width
        // Wave 9 — the HEIGHT basis (same padding-box rule): definite
        // ancestor height − painted borders, or nil when indefinite so
        // the child's percent height keeps degrading to auto. This is
        // the fix for the gate capture's zero-area `height: 100%` child.
        // Wave 33 (lane C) — when the DECLARED channel above has nothing
        // (this ancestor's `height` is auto), fall back to its USED
        // content height under CSS 2.2 §10.6.3 plus its own padding band,
        // i.e. the §3.1 PADDING box the declared lane would have
        // published. §10.5's percent-height degradation exempts
        // absolutely positioned boxes by its own wording, and §10.6.4
        // resolves their percentage against the used height — which is
        // knowable here because the ancestor's in-flow content is
        // measured before its out-of-flow descendants are placed. The
        // declared lane always wins (this is `??`, never an override),
        // and the rule refuses everything it cannot evaluate statically,
        // so the only corpus box it moves is absolute-tables-007's green
        // table. See AbsposCbUsedHeight's H1–H7 pin table.
        let childCBH = ContainingBlockBasis.paddingBox(style: style, vertical: true)
            ?? absposUsedPaddingBoxHeight(style: style) ?? used?.height
        // Lane FLEX-SAFE — when THIS positioned ancestor is a flex
        // container, an inset-less abspos child sits at its STATIC
        // POSITION: the sole-flex-item hypothetical (css-flexbox-1
        // §4.1), so align-self (incl. the safe/unsafe overflow keywords
        // riding the Generic wire) shifts the child off the overlay's
        // top-leading anchor. Nil for every non-flex ancestor — their
        // children keep the block-flow anchor.
        let parentFlexDirection: FlexDirectionKeyword? =
            style.layout7?.display == .flex
                ? (style.layout7?.flexDirection ?? .row)  // CSS initial: row
                : nil
        ForEach(Array(children.enumerated()), id: \.offset) { _, child in
            // Static-position shift — computed per child (the safe
            // fallback depends on the CHILD's own size). Wave 19 (lane
            // FLEX): WPT capture routes through the FULL physical
            // resolver (AbsposStaticPosition — both axes, *_REVERSE +
            // writing modes honored, RC-A6 painted-frame extents); the
            // dark-stage corpus keeps the wave-18 cross-only shift
            // byte-identically. Zero for non-flex ancestors either way.
            let staticShift: CGSize = parentFlexDirection == nil
                ? .zero
                : (wptCaptureMode
                    // Full resolver: raw container wire (the resolved
                    // declarations — same list the flex container reads)
                    // + the CONTENT-box extents. Wave 52 (lane L7, T2):
                    // the sole-flex-item alignment container is the
                    // content box (css-flexbox-1 §4.1), not the §3.1
                    // padding box childCB/childCBH stay for percent bases;
                    // staticOffset adds the padding-start edge itself. The
                    // height keeps the wave-33 used-height fallback
                    // (absposUsedPaddingBoxHeight minus its padding band =
                    // the used content height, CSS 2.2 §10.6.3).
                    ? AbsposStaticPosition.staticOffset(
                        containerProperties: resolvedProperties,
                        childProperties: child.properties,
                        containerW: flexContentSize(style: style, vertical: false) ?? laidOut(child, style, used?.width, vertical: false),
                        containerH: flexContentSize(style: style, vertical: true)
                            ?? laidOut(child, style, used?.height, vertical: true)
                            ?? absposUsedPaddingBoxHeight(style: style).map {
                                $0 - ContainingBlockBasis.paddingBand(style: style, vertical: true)
                            },
                        wptCaptureMode: true)
                    // Wave-18 machinery, byte-identical for dark stage.
                    : AbsposStaticAlignment.staticCrossOffset(
                        flexDirection: parentFlexDirection,
                        childProperties: child.properties,
                        containerW: childCB,
                        containerH: childCBH))
            // Wave 11 (lane IOS grid-abspos, css-grid-1 §9.2) — when
            // THIS positioned ancestor is a GRID container, an
            // inset-less abspos child sits at its static position "as
            // if it were the sole grid item in a grid area whose edges
            // coincide with the CONTENT edges of the grid container":
            // the shift moves the child from the overlay's padding-box
            // anchor to the content-box origin and applies the
            // sole-item align-self/justify-self (defaulting to the
            // container's align-items/justify-items) alignment there.
            // Zero for every non-grid ancestor, and per axis whenever
            // an explicit inset owns that axis (css-position-3 §3.5) —
            // mutually exclusive with the flex shift above (display is
            // never flex AND grid), so the sum below never composes.
            let gridShift = AbsposGridStaticPosition.staticOffset(
                parentStyle: style,
                // Wave 57 (L11 U5): the child's grid lines pick its area.
                containerProperties: resolvedProperties,
                childProperties: child.properties,
                hasItems: !inFlowChildren.isEmpty)
            // Wave-21 wiring hook (lane MULTICOL, B-RC4b) — when THIS
            // ancestor is a MULTICOL container, an inset-less abspos
            // following a column-span:all sibling anchors at its
            // POST-SPANNER static position (css-position-3 §3.1 inside
            // the css-multicol-1 §6 flow): the pure module resolves the
            // shared SP-table slot from statically-declared sibling
            // heights. Zero for every non-multicol ancestor, outside
            // capture, and when no spanner precedes the child — the
            // frozen overlay anchor everywhere else.
            let multicolShift = MulticolAbsposStatic.staticOffset(
                columns: style.columns,
                siblings: component.children ?? [],
                childId: child.id,
                contentWidthPx: flexContentSize(style: style, vertical: false),
                gapPx: multicolUsedGapPx(style: style),
                ctx: style.spacing.context,
                wptCaptureMode: wptCaptureMode)
            // Wave 58 (L26): a block parent's padding, on the axes without an
            // inset; excludes the three shifts above.
            let blockShift = wptCaptureMode
                ? AbsposBlockStaticPosition.staticOffset(parent: component, style: style,
                                                         properties: resolvedProperties, child: child)
                : .zero
            // Wave 60: under the lines of the text that comes before it.
            let lineShift = wptCaptureMode
                ? staticPlaceAfterText(child, style: style, properties: resolvedProperties, used: used) : .zero
            let blockAbove = standingUnder([child], style: style)[child.id]
            let shifts: [CGSize] = [staticShift, gridShift, multicolShift, blockShift, lineShift]
            let moved: CGSize = shifts.reduce(CGSize.zero) { (sum: CGSize, one: CGSize) -> CGSize in
                CGSize(width: sum.width + one.width, height: sum.height + one.height)
            }
            // v2: children render through ComponentHost (placement
            // parent-data attached; inert here — the overlay ZStack
            // reads no layout values).
            ComponentHost(component: child)
                // Wave 56 (lane L10, U2) — center/end static alignment of an
                // AUTO-height child, which staticShift cannot size ahead of
                // layout. Identity (nil claim) for every other child.
                .modifier(AbsposMeasuredAlign(plan: !wptCaptureMode || parentFlexDirection == nil || child.meta?.staticAxes?.y == true
                    ? nil
                    : AbsposStaticPosition.measuredVerticalPlan(
                        containerProperties: resolvedProperties,
                        childProperties: child.properties,
                        containerH: flexContentSize(style: style, vertical: true))))
                // Wave 60: and across, for a child without a width.
                .modifier(AbsposMeasuredAcross(plan: !wptCaptureMode || parentFlexDirection == nil || child.meta?.staticAxes?.x == true ? nil
                    : AbsposStaticPosition.measuredHorizontalPlan(
                        containerProperties: resolvedProperties, childProperties: child.properties,
                        containerW: flexContentSize(style: style, vertical: false)
                            ?? used.map { $0.width - ContainingBlockBasis.paddingBand(style: style, vertical: false) })))
                // Wave 58 (L30, 58.26): the same for a grid child of unknown size.
                .modifier(AbsposGridMeasuredAlign(plan: child.meta?.staticAxes != nil ? nil : AbsposGridMeasured.plan(
                    parentStyle: style, containerProperties: resolvedProperties, childProperties: child.properties,
                    hasItems: !inFlowChildren.isEmpty)))
                // The static-position offset — applied on the HOST so
                // the child's own PositionApplier (which only runs for
                // explicit insets, gated off above) never composes
                // with it on the same axis. Flex, grid and multicol
                // shifts are mutually exclusive (display is exactly one
                // of flex/grid/block-multicol), so adding them keeps
                // exactly one lane's geometry.
                // Wave 56 (L16): a vertical flow's static position, which
                // excludes the three shifts below; identity when nil.
                .modifier(VerticalStaticModifier(origin: verticalStaticOrigin(child)))
                .offset(child.meta?.staticAxes.map { CGSize(width: $0.x ? 0 : moved.width, height: $0.y ? 0 : moved.height) }
                    ?? (blockAbove.map { CGSize(width: moved.width, height: marginUnder($0, style: style)) } ?? moved))
                // Wave 62: a lifted child stands where its wrapper says, not where this box would put it.
                .modifier(StaticPlaceShift(id: child.id, axes: child.meta?.staticAxes ?? (blockAbove != nil ? StaticAxes(x: false, y: true) : nil)))
                .environment(\.staticRoom, nil)
                // Reset the size-injection channels: an absolute child
                // never stretch-inherits grid/flex geometry (it is not
                // an item of the parent's formatting context).
                .environment(\.gridStretchHeight, nil)
                .environment(\.fillsLine, false)
                .environment(\.fillsColumn, false)
                .environment(\.flexStretchWidth, nil)
                // Round 4: block-fill is root-scoped — a child never inherits
                // the stacked root's fill width (it has its own box).
                .environment(\.wptBlockFlowFillWidth, nil)
                // Margin collapse (lane IOS-COLLAPSE): out-of-flow boxes
                // never collapse (css-position-3 §2.1 / CSS 2.1 §8.3.1
                // "in-flow" precondition) — reset so a grandparent's
                // plan can't reach a positioned child's margins.
                .environment(\.marginCollapseOverride, nil)
                .environment(\.containingBlockWidth, childCB)
                // Wave 9 — the height basis, same always-write reset
                // discipline as the width channel (nil for indefinite
                // ancestors, so a grandparent's basis never leaks).
                .environment(\.containingBlockHeight, childCBH)
                // Wave 57 (L5 U6): the in-flow parent's limit, not this box's.
                .environment(\.verticalWrapLimit, nil)
                .environment(\.inheritedTextProperties, childInherited)
                // Wave 57 (lane L3) — css-text-decor-3 §2.1.
                .modifier(HandDownDecorations(lines: childDecorations, hadLines: !propagatedDecorations.isEmpty))
                // Wave 57 (L9 U5): lists below a list have no UA margins.
                .environment(\.insideList, insideList || UABlockEdgeContext.isList(component))
                // Custom-property scope (wave 6): positioned children
                // sit in the same slot-parent chain as flow children —
                // the merged store flows down uncut (css-variables-1 §2).
                .environment(\.cssVariables, mergedVariables)
        }
    }

    // MARK: - Grid container (Phase 7 step 3)

    /// Render a grid container — routes to LazyVGrid / LazyHGrid for plain
    /// track-list grids or to iOS 16's Grid/GridRow for template-areas
    /// grids. Spanning within LazyVGrid isn't supported by SwiftUI, so
    /// template-areas components go through the Grid path.
    @ViewBuilder
    private func gridContainer(
        kind: ContainerDecision.ContainerKind,
        style: ComponentStyle,
        gap: (row: CGFloat, column: CGFloat)
    ) -> some View {
        let agg = style.layout7  // safe — gridKind only fires when non-nil
        let hasHeight = wptCaptureMode && (style.size.height != nil || style.size.fillsLine)
        let leastHeight = wptCaptureMode ? FlexAutoMargins.leastContent(style, horizontal: false) : nil
        switch kind {
        case .lazyVGrid:
            // Fidelity wave 1: real CSS-grid subset via CSSGridLayout.
            // LazyVGrid centred items, ignored placement/spans, ignored
            // grid-template-rows, and expanded greedily to the canvas
            // width — all four flagged in the grid-2col/nested-3level
            // wave. v2: per-item placement arrives WITH the subviews via
            // ItemPlacementKey (attached by ComponentHost); this call
            // passes ONLY the container's own policy (tracks, gaps,
            // *-items defaults) — zero child knowledge (design §2.1).
            StickyCopies.around(CSSGridLayout(
                // Column tracks from the template; a template-less grid
                // is a single auto column per css-grid-1 §7.1.
                tracks: agg?.gridTemplateColumns?.tracks.map(\.kind) ?? [.automatic],
                // Row template feeds fixed row heights (60px tracks in
                // grid-2col/010_G2_AlignSelf).
                rowTemplate: agg?.gridTemplateRows?.tracks.map(\.kind),
                // Implicit rows take the first grid-auto-rows size.
                autoRows: agg?.gridAutoRows?.tracks.first?.kind,
                // Container-side alignment defaults — each arriving
                // item's justify/align-self resolves against these
                // inside the Layout (css-align-3 §6).
                justifyItems: agg?.justifyItems,
                alignItems: agg?.alignItems,
                rowGap: gap.row,
                columnGap: gap.column,
                // Explicit CSS width ⇒ fr/% tracks split the proposal;
                // otherwise fit-content hug (web harness parity).
                definiteWidth: style.size.width != nil,
                // Wave-19 RC-A2: container justify-content — content
                // distribution of the track group (css-align-3 §5.1); the
                // aggregate keyword FlexboxExtractor already parses.
                // Wave-19 RC-A2: direction:rtl is NOT passed — SwiftUI's
                // ambient layoutDirection environment (set by
                // TypographyApplier from the same Direction wire, inherited
                // from ancestors otherwise) mirrors the Layout's placement
                // itself; CSSGridLayout solves in logical space (see its
                // header note + SkepticRtlGridPlacementTests).
                justifyContent: agg?.justifyContent,
                alignContent: hasHeight || leastHeight != nil ? agg?.alignContent : nil,
                stretchesRows: (hasHeight || leastHeight != nil) && FlexWrapPlan.alignContentStretches(agg?.alignContent),
                ownHeight: hasHeight, leastHeight: leastHeight
            ), hasStickyCopies) {
                contentOrPlaceholder(style: style, copiesInStack: hasStickyCopies ? false : nil)
            }
        case .lazyHGrid:
            // Column auto-flow — rows drive the LazyHGrid layout.
            let items = GridApplier.gridItems(
                for: agg?.gridTemplateRows,
                columnGap: gap.row
            )
            LazyHGrid(rows: items, spacing: gap.column) {
                contentOrPlaceholder(style: style)
            }
        case .grid:
            // Template-areas grids (wave 5) — SAME CSSGridLayout engine
            // as plain track-list grids. The old iOS 16 Grid/GridRow
            // path matched children to cells BY NAME (child "box1" only
            // rendered if an area was literally called "box1"): children
            // whose name matched no area were DROPPED, and a child whose
            // area spanned N cells rendered N duplicate copies. Instead,
            // each child's own grid-area claim (a NAMED line riding
            // ItemPlacement) is resolved against this template inside
            // the Layout — browser-verified semantics in
            // GridPlacer.resolveNames.
            StickyCopies.around(CSSGridLayout(
                // Column tracks: explicit template wins; otherwise the
                // area template's width defines that many auto columns
                // (css-grid-1 §7.3: each column in the areas grammar
                // creates an explicit auto track).
                tracks: agg?.gridTemplateColumns?.tracks.map(\.kind)
                    ?? Array(repeating: GridTrack.Kind.automatic,
                             count: max(1, agg?.gridTemplateAreas?.map(\.count).max() ?? 1)),
                // Row template / implicit-row sizing identical to the
                // plain-grid path above.
                rowTemplate: agg?.gridTemplateRows?.tracks.map(\.kind),
                autoRows: agg?.gridAutoRows?.tracks.first?.kind,
                justifyItems: agg?.justifyItems,
                alignItems: agg?.alignItems,
                rowGap: gap.row,
                columnGap: gap.column,
                definiteWidth: style.size.width != nil,
                // The named-area map — consumed only by the claims
                // resolver (css-grid-1 §8.3).
                templateAreas: agg?.gridTemplateAreas,
                // Wave-19 RC-A2: same distribution input as the plain
                // track-list path above (one behavior, two entries);
                // direction:rtl rides the ambient layoutDirection
                // environment, not a Layout input (see CSSGridLayout).
                justifyContent: agg?.justifyContent,
                alignContent: hasHeight || leastHeight != nil ? agg?.alignContent : nil,
                stretchesRows: (hasHeight || leastHeight != nil) && FlexWrapPlan.alignContentStretches(agg?.alignContent),
                ownHeight: hasHeight, leastHeight: leastHeight
            ), hasStickyCopies) {
                contentOrPlaceholder(style: style, copiesInStack: hasStickyCopies ? false : nil)
            }
        default:
            // Fallback — vertical stack. Keeps the switch exhaustive.
            huggedColumn(style: style) {
                VStack(alignment: .leading, spacing: gap.row) {
                    contentOrPlaceholder(style: style)
                }
            }
        }
    }

    /// Wave 60: a box as wide as its widest text, whose other texts stand at the middle or the end of that width.
    @ViewBuilder
    private func huggedColumn<Content: View>(style: ComponentStyle, @ViewBuilder _ stack: () -> Content) -> some View {
        if HuggedColumn.aligns(component, resolved: resolvedProperties, style: style, capture: wptCaptureMode) {
            FitContentWidthLayout { stack() }
        } else {
            stack()
        }
    }

    // MARK: - Grid stretch pre-pass (fidelity wave 1, v2-refactored)

    /// Static stretch-height map for a `display: grid` container, keyed
    /// by SORTED-CHILD index — the paint-chain half of grid stretch
    /// (css-align-3 §9): the row height is injected into the child's
    /// environment so its OWN background/border paint at the stretched
    /// height (an outer .frame can't reach the child's paint chain).
    ///
    /// v2 note: this is a RENDERER pre-pass over this component's own
    /// children, not container-side child inspection — the placement
    /// requests it simulates come from the exact same
    /// ItemPlacementExtractor claims ComponentHost attaches for
    /// CSSGridLayout, so the simulated assignment provably matches what
    /// the Layout resolves at measure time. Returns nil for non-grid
    /// parents so contentOrPlaceholder skips the env injection entirely.
    /// `widths` (wave 59, L8 U5) is the inline half: GridStretchWidth, WPT capture only.
    private func gridStretch(style: ComponentStyle) -> (heights: [Int: CGFloat], widths: [Int: CGFloat], areas: [Int: CGFloat], rows: [Int: CGFloat])? {
        // Only grid containers with children get a plan. Mirrors the
        // gridKind decision in flowContainer: an explicit template
        // routes to the grid path even without `display: grid` (legacy
        // behaviour of GridApplier.containerKind).
        // Wave 3: plan over IN-FLOW children only — absolute children
        // are not grid items (css-grid-1 §6) and render via the overlay.
        let rawChildren = inFlowChildren
        // Wave 5: template-areas grids (.grid kind) now flow through the
        // same CSSGridLayout, so they take the same stretch plan.
        let kind = style.layout7.flatMap { GridApplier.containerKind(for: $0) }
        guard let parentAgg = style.layout7,
              parentAgg.display == .grid
                || kind == .lazyVGrid || kind == .grid,
              !rawChildren.isEmpty else { return nil }
        // Same ordering contentOrPlaceholder renders with (CSS `order`).
        let children = FlexboxApplier.sorted(rawChildren)
        // A parent that carries text AND children renders the text as a
        // leading placeholder — CSS wraps loose grid text in an
        // anonymous grid ITEM, so it participates in placement (as a
        // nil-placement subview: auto-placed, start-aligned).
        let hasLeadingText = (component.text?.isEmpty == false)
        var requests: [GridItemRequest] = []
        // Track per-child "block size may stretch" flags for the env map.
        var stretchFlags: [Bool] = []
        if hasLeadingText {
            // The anonymous text item auto-places at the first free cell.
            requests.append(GridItemRequest())
        }
        // Same template facts CSSGridLayout.claims() resolves against —
        // keeping this simulation bit-identical to the Layout (wave 5:
        // named lines + negative indices resolve before assignment).
        let areas = parentAgg.gridTemplateAreas
        let explicitRows = max(parentAgg.gridTemplateRows?.tracks.count ?? 0,
                               areas?.count ?? 0)
        let cols = parentAgg.gridTemplateColumns?.tracks.count
            ?? max(1, areas?.map(\.count).max() ?? 1)
        for child in children {
            // The child's v2 placement claims — SAME extraction the
            // ComponentHost attaches, so this simulation and the
            // CSSGridLayout resolution can never drift.
            let claim = ItemPlacementExtractor.extract(from: child.properties)
            requests.append(GridPlacer.resolveNames(claim.grid.request,
                                                    areas: areas,
                                                    columnCount: cols,
                                                    explicitRowCount: explicitRows))
            // Stretch candidate: effective block-axis keyword is
            // stretch/normal/auto (the grid default) AND the child has
            // no explicit block size in the IR (css-align-3 §9 auto-size
            // precondition — the explicitHeight fact on the claim).
            let effAlign: AlignmentKeyword? = {
                if let s = claim.grid.alignSelf, s != .auto { return s }
                return parentAgg.alignItems
            }()
            let stretchy = effAlign == nil || effAlign == .stretch || effAlign == .normal
            stretchFlags.append(stretchy && !claim.explicitHeight)
        }
        // Resolve stretch heights: every row the item covers must be a
        // statically-knowable FIXED track — a `grid-template-rows` px
        // entry inside the template, or the `grid-auto-rows` px size for
        // implicit rows (wave 5: the old plan handled only span-1 items
        // inside the template, so LineNumbers items hugged 30px in 40px
        // auto-rows and LineSpans `d` never covered its 2-row span).
        var stretchHeights: [Int: CGFloat] = [:]
        let rowTracks = parentAgg.gridTemplateRows?.tracks
        let autoRow = parentAgg.gridAutoRows?.tracks.first?.kind
        // Row gap joins the summed tracks for multi-row spans — same
        // resolver lane the container's own layout call uses.
        let rowGapPx = GapApplier.resolve(style.spacing.gap,
                                          context: style.spacing.context).row
        let (cells, rowCount) = GridPlacer.assign(requests, columnCount: cols)
        let offset = hasLeadingText ? 1 : 0
        for i in 0..<children.count where stretchFlags[i] {
            let cell = cells[i + offset]
            // Sum the fixed heights of every covered row; bail on the
            // first non-fixed one (content-sized rows stretch to content
            // — an identity the paint chain already renders).
            var total: CGFloat = 0
            var allFixed = true
            for r in cell.row..<(cell.row + cell.rowSpan) {
                if let tpl = rowTracks, r < tpl.count {
                    // Explicit template row — only a px literal is static.
                    if case .fixed(let px) = tpl[r].kind { total += px }
                    else { allFixed = false; break }
                } else if case .fixed(let px)? = autoRow {
                    // Implicit row — grid-auto-rows px size (§7.6).
                    total += px
                } else {
                    allFixed = false; break
                }
            }
            // Spanning items cover the (span−1) gaps too (css-align-3
            // gutters are part of the spanned area, browser-verified:
            // rows 3→5 of 36px tracks + 6px gap stretch to 78px).
            if allFixed {
                stretchHeights[i] = total + rowGapPx * CGFloat(cell.rowSpan - 1)
            }
        }
        guard wptCaptureMode else { return (stretchHeights, [:], [:], [:]) }
        let own = Array(cells.dropFirst(offset))
        let columnGap = GapApplier.resolve(style.spacing.gap, context: style.spacing.context).column
        let contentWidth = hasLeadingText || style.size.width == nil ? nil : flexContentSize(style: style, vertical: false)
        let want: (IRComponent) -> TableFittedColumns.Want? = { child in
            TableCellExtents(text: cellTextExtents).of(child, inherited: InheritedText.inheritable(from: resolvedProperties))
        }
        let extent: (IRComponent) -> CGFloat? = { child in want(child).map { CGFloat($0.line) } }
        let least: (IRComponent) -> CGFloat? = { child in want(child).map { CGFloat($0.least) } }
        let widths = GridStretchWidth.plan(children: children, cells: own, parent: parentAgg, columnGap: columnGap,
                                           contentWidth: contentWidth, extent: extent, least: least)
        let itemAreas = GridStretchWidth.areas(children: children, cells: own, parent: parentAgg, columnGap: columnGap,
                                               contentWidth: contentWidth, extent: extent, least: least)
        // Wave 61: and the heights of the areas.
        let rows = GridRowAreas.rows(parentAgg, count: max(rowCount, areas?.count ?? 0), gap: rowGapPx,
                                     height: flexContentSize(style: style, vertical: true),
                                     stretches: FlexWrapPlan.alignContentStretches(parentAgg.alignContent))
        return (stretchHeights, widths, itemAreas, GridRowAreas.areas(own, rows: rows, gap: rowGapPx))
    }

    // MARK: - Flex stretch geometry (fidelity wave 2)

    /// Definite CONTENT size of a flex container on one axis: declared
    /// border-box size minus the padding band and painted border widths
    /// (CSS 2.1 §8.1 box model; the harness renders border-box). Nil when
    /// the size is not declared/resolvable — indefinite containers
    /// can't statically size children (depends on measurement; deferred).
    func flexContentSize(style: ComponentStyle, vertical: Bool) -> CGFloat? {
        // Wave 9 — the arithmetic moved verbatim to ContainingBlockBasis
        // (pure, XCTest-pinnable): declared border-box size − padding
        // band − painted borders. The height axis additionally gained
        // the wave-9 definite-basis rule there (an ancestor-published
        // containing-block height lets a percent height resolve, CSS
        // 2.1 §10.5, instead of the old unconditional skip).
        ContainingBlockBasis.contentBox(style: style, vertical: vertical)
    }

    /// Static main-axis flex plan (fidelity wave 2). CSSFlexLayout places
    /// children at their §9.7-resolved main sizes, but a flexed child's
    /// own paint chain (background/border) still hugs its intrinsic size
    /// — the resolved size has to be folded into the child's SizeConfig
    /// the same way grid/flex stretch is (env injection). This pre-pass
    /// re-runs the pure CSSFlexMath with statically-knowable inputs and
    /// returns one main size per sorted child, or nil when any input is
    /// dynamic (auto basis with no explicit main size, indefinite
    /// container, anonymous leading text) — those fall back to the
    /// Layout-only path where positions are right but paint hugs.
    private func flexMainPlan(style: ComponentStyle,
                              children: [IRComponent],
                              column: Bool) -> [CGFloat?]? {
        // Definite main-axis content size or bail.
        let hugged = wptCaptureMode && !column ? huggedRowWidth(style: style, children: children) : nil
        guard let available = hugged ?? flexContentSize(style: style, vertical: column)
        else { return nil }
        // A leading text placeholder participates in the Layout as an
        // extra item — index mapping would shift; no wave fixture mixes
        // text with flexed children, so bail honestly.
        guard component.text?.isEmpty != false else { return nil }
        let ctx = style.spacing.context
        // Main-axis gap through the same resolver as the container.
        let g = GapApplier.resolve(style.spacing.gap, context: ctx)
        let gap = column ? g.row : g.column
        // Wave 60: in a capture the items are measured, and solved with their real least sizes (FlexRowContent).
        if wptCaptureMode, !column, let solved = solvedRow(children, available: available, gap: gap, wraps: false) { return solved }
        var items: [CSSFlexMath.ItemInput] = []
        // Wave 52 (lane L10, 7(b)): per item, the border + padding band
        // the injected (border-box FRAME) width adds to a percent arm's
        // content-box size; 0 for every pre-wave-52 arm.
        var frameBand: [CGFloat] = []
        for child in children {
            // Flex factors from the child's aggregate.
            var a = LayoutAggregate()
            FlexboxExtractor.extract(from: child.properties, into: &a)
            let basisPx: CGFloat? = {
                if case .px(let p)? = a.flexBasis { return p }
                return nil
            }()
            // Wave 52 (lane L10, 7(b)): the child's flex claim — a percent
            // basis resolves against this definite content main size
            // (css-flexbox-1 §9.2 step 3.A); nil keeps the old bail below.
            let claim = ItemPlacementExtractor.extract(from: child.properties).flex
            let pct = basisPx == nil
                ? CSSFlexMath.percentBasis(claim, available: available) : nil
            // Explicit main size fallback (css-flexbox-1 §9.2 step 3.A —
            // basis auto defers to the main-size property).
            let cs = SizeExtractor.extract(from: child.properties)
            let explicit: CGFloat? = column
                ? SizeApplierResolve.exact(cs.height, ctx: ctx,
                                           parent: CGFloat(ctx.viewportHeight),
                                           allowPercent: false)
                // Wave 3: child percent widths resolve against THIS
                // container's containing block for the static plan —
                // close enough for the plan's purposes (the child's own
                // paint pass re-resolves against the container's
                // content box via the environment channel).
                : SizeApplierResolve.exact(cs.width, ctx: ctx,
                                           parent: ctx.containingBlockWidth)
            // Content-derived basis (text measurement) is not statically
            // knowable — bail to the dynamic path.
            guard let basis = basisPx ?? pct ?? explicit else { return nil }
            // Wave 58 (L27): nor is a calc-size() minimum (CalcSizeMinLayout).
            guard (column ? cs.minHeightCalc : cs.minWidthCalc) == nil else { return nil }
            // The web harness's 50×30 min floor applies per axis when
            // the child declares nothing there (StyleBuilder.minFloor)
            // — it clamps flexed sizes in the browser too (a browser
            // min-width beats flex shrink/grow, §9.7 min violation).
            let floor = StyleBuilder.minFloor(for: cs)
            // Wave 61: on a page a size in px is that of the content box as well (`width: 60px; padding: 5px` is 70px).
            let banded = pct != nil || wptCaptureMode
            // Wave 52 (lane L10): the percent arm is new, so it takes the
            // paint chain's own rule — no harness floor in WPT capture
            // (StyleBuilder drops it there); the px / explicit arms keep
            // their pre-wave-52 floor byte-identically.
            let minMain = (pct != nil && wptCaptureMode) ? 0
                : ((column ? floor.height : floor.width) ?? 0)
            items.append(.init(basis: basis, min: minMain,
                               grow: CGFloat(a.flexGrow ?? 0),
                               shrink: CGFloat(a.flexShrink ?? 1),
                               // Outer extent: negative margins (M2) and,
                               // for the percent arm, the content-box
                               // extras — the same value the Layout uses.
                               outer: CSSFlexMath.outer(claim, horizontal: !column,
                                                        percentResolved: banded)))
            frameBand.append(!banded ? 0
                : CSSFlexMath.frameExtra(claim, horizontal: !column, borderBoxOnly: true))
        }
        // The flexed CONTENT sizes → the border-box frames the paint
        // chain's fold expects (identity unless a percent arm resolved).
        return zip(CSSFlexMath.mainSizes(items: items, available: available, gap: gap),
                   frameBand).map { $0 + $1 }
    }

    /// Wave 60: the width of a row that is as wide as its content and has items in per cent of it.
    private func huggedRowWidth(style: ComponentStyle, children: [IRComponent]) -> CGFloat? {
        guard FlexRowContent.sharesItsOwnWidth(component, children) else { return nil }
        let handed = InheritedText.inheritable(from: resolvedProperties)
        let extents = FlexItemExtent(cells: TableCellExtents(text: cellTextExtents))
        return FlexRowContent.hugged(children, gap: GapApplier.resolve(style.spacing.gap, context: style.spacing.context).column,
                                     most: flexContentSize(style: style, vertical: false)) { extents.of($0, inherited: handed) }
    }

    /// Wave 60: the widths of a row whose items grow or shrink.
    private func solvedRow(_ children: [IRComponent], available: CGFloat, gap: CGFloat, wraps: Bool) -> [CGFloat?]? {
        let handed = InheritedText.inheritable(from: resolvedProperties)
        let extents = FlexItemExtent(cells: TableCellExtents(text: cellTextExtents))
        return FlexRowContent.plan(children, available: available, gap: gap, wraps: wraps) { extents.of($0, inherited: handed) }
    }

    /// Wave 60: the same for every line of a wrapping row, when something grows in it.
    private func solvedWrapRow(style: ComponentStyle, children: [IRComponent], column: Bool) -> [Int: CGFloat]? {
        guard wptCaptureMode, !column, component.text?.isEmpty != false,
              children.contains(where: { ($0.properties.last { $0.type == "FlexGrow" }?.data["normalizedValue"]?.doubleValue ?? 0) > 0 }),
              let available = flexContentSize(style: style, vertical: false),
              let widths = solvedRow(children, available: available,
                                     gap: GapApplier.resolve(style.spacing.gap, context: style.spacing.context).column, wraps: true)
        else { return nil }
        // A hair less than the line: the layout adds the widths up again.
        return Dictionary(uniqueKeysWithValues: widths.enumerated().compactMap { i, w in w.map { (i, $0 - 0.02) } })
    }

    // MARK: - Wrap-flex cross stretch (wave 25, lane ISTRETCH — CAL-RC5)

    /// Static §8.4 stretch plan for a WRAPPING flex row, keyed by
    /// sorted-child index: the forced cross size each stretch item's own
    /// paint chain must adopt, or nil when no item stretches / the plan
    /// is not statically knowable.
    ///
    /// WHY THE RENDERER OWNS THIS. `FlowLayout` already sizes the LINES
    /// (§9.6) and proposes each stretch item its line's cross extent —
    /// but a SwiftUI proposal is advisory, and an IR child ignores it
    /// (it answers `sizeThatFits` with its intrinsic cross for every
    /// proposal, `.infinity` included; measured through the live path in
    /// FlexWrapStretchTests). Compose has no such gap: `FlexWrapRow`
    /// measures a stretch item with a FIXED cross band,
    /// `Constraints(0, main, lineCross, lineCross)`. The iOS equivalent
    /// of that hard constraint is the FORCED cross frame this plan
    /// injects — folded into the child's SizeConfig via the
    /// `gridStretchHeight` channel (same fold the grid row-stretch and
    /// the column-flex main size use) so the child's background/border
    /// paint at the line's cross size instead of hugging 30px.
    ///
    /// The two runs are the same arithmetic by construction: both call
    /// `FlexWrapPlan.breakLines` / `.stretchLines`. This one feeds it
    /// statically-knowable IR facts; `FlowLayout` feeds it measurements.
    /// Where a fact is NOT static (content-sized item, percent cross, a
    /// padded/bordered box whose frame depends on box-sizing) the plan
    /// returns nil for the whole container — an item painted at a size
    /// the Layout does not place it at would be worse than the wave-24
    /// hug, so nothing is guessed.
    ///
    /// Returns nil for column-direction containers on purpose. Wave 48
    /// (lane W7) UPDATE to the rationale: FlowLayout now lays out real
    /// columns (`vertical: true`), so the old "there is no column line
    /// geometry" argument is gone — but the injection channel for a
    /// column line's cross size is the INLINE axis (flexStretchWidth),
    /// not this plan's gridStretchHeight, and no wave48-cal column-wrap
    /// test has a stretching item (043/045's items all declare widths).
    /// The inline-axis twin stays unimplemented and NAMED here rather
    /// than half-wired: a column container with a genuinely stretching
    /// item still gets correct PLACEMENT and line geometry from
    /// FlowLayout, while the item's own paint hugs — the wave-24
    /// behaviour, scoped to that one case.
    private func flexWrapStretchPlan(style: ComponentStyle,
                                     children: [IRComponent],
                                     column: Bool) -> [Int: CGFloat]? {
        // Row-direction wrap containers only (see the doc note above).
        guard !column, !children.isEmpty, let parentAgg = style.layout7 else { return nil }
        // §9.6 fires only under `align-content: normal | stretch` — the
        // SAME gate FlowLayout applies to the line arithmetic.
        guard FlexWrapPlan.alignContentStretches(parentAgg.alignContent) else { return nil }
        // A leading text placeholder is an extra Layout subview, so the
        // index mapping would shift — bail honestly (same rule as
        // flexMainPlan).
        guard component.text?.isEmpty != false else { return nil }
        // Both axes must be definite: the main axis to break lines
        // against, the cross axis to have leftover space at all. The
        // cross test mirrors the `definiteCross:` argument the container
        // hands FlowLayout, so the two agree on when §9.6 applies.
        guard style.size.height != nil,
              let mainAvail = flexContentSize(style: style, vertical: false),
              let crossAvail = flexContentSize(style: style, vertical: true)
        else { return nil }
        let ctx = style.spacing.context
        // Gaps through the container's own resolver — main is
        // `column-gap` for a row container, cross is `row-gap`.
        let gaps = GapApplier.resolve(style.spacing.gap, context: ctx)
        var mains: [CGFloat] = []
        var crosses: [CGFloat] = []
        var stretchy: [Bool] = []
        for child in children {
            let cs = SizeExtractor.extract(from: child.properties)
            // Flex factors — `flex-basis: <length>` wins over `width`
            // on the main axis (css-flexbox-1 §9.2 step 3.A).
            var agg = LayoutAggregate()
            FlexboxExtractor.extract(from: child.properties, into: &agg)
            // SKEPTIC (wave 25) — the plan's per-child index must address
            // the SAME box FlowLayout places, and two display values break
            // that 1:1 map: `none` contributes no Layout subview at all
            // (ComponentRenderer short-circuits it), and `contents`
            // splices the child's OWN children in as siblings. Either one
            // shifts every later index and changes the item COUNT the
            // §9.3 line breaking runs over, so the injected cross size
            // would belong to a different line than the Layout's. Measured
            // symptom before this guard: three items with the middle one
            // `display:none` had the plan break 2 lines of 50 while
            // FlowLayout made ONE 110pt line — the two survivors painted
            // 50pt tall inside a 110pt band. Refuse the container instead.
            guard agg.display != DisplayKeyword.none,
                  agg.display != DisplayKeyword.contents else { return nil }
            // Wave 48 (lane W7) — the basis is adopted ONLY for an
            // inflexible item (`flex-grow: 0`), mirroring FlowLayout's
            // measure-time rule EXACTLY (see its header, item 2): the
            // wrap paths run no §9.7 resolution, so a basis that grow
            // would rewrite must not feed the line breaking either —
            // otherwise this plan and the Layout would break lines at
            // different indices. Percent bases resolve against the
            // definite main the guard above already demanded
            // (css-flexbox-1 §7.2.3), same clamp as the Layout's.
            let basisPx: CGFloat? = {
                guard (agg.flexGrow ?? 0) == 0 else { return nil }
                if case .px(let p)? = agg.flexBasis { return min(p, mainAvail) }
                return agg.flexBasis?.share(of: mainAvail).map { min($0, mainAvail) }
            }()
            // Main size: percent widths resolve against THIS container's
            // content box, which is the child's containing block.
            let mainExplicit = SizeApplierResolve.exact(cs.width, ctx: ctx,
                                                        parent: mainAvail)
            // A content-derived main size needs text measurement — the
            // line breaking would be a guess, so abandon the plan.
            guard let main = basisPx ?? mainExplicit else { return nil }
            mains.append(main)
            // Cross size: the §9.4-step-7 input. Percent heights are
            // refused (allowPercent: false — same conservatism as the
            // nowrap main plan).
            let crossExplicit = SizeApplierResolve.exact(cs.height, ctx: ctx,
                                                         parent: crossAvail,
                                                         allowPercent: false)
            // SKEPTIC (wave 25) — a DECLARED cross size this static lane
            // cannot turn into points (a percent, which `allowPercent:
            // false` above refuses; a calc()/var() the converter left
            // unresolved; min/max/fit-content; or the explicit `auto`
            // keyword) is NOT the same thing as an ABSENT one, and the two
            // were being conflated: `crossExplicit == nil` fed both the
            // §8.4 stretch test below and hypotheticalCross's auto branch,
            // so such an item was counted as stretching AND estimated at
            // the empty-box floor. Both are fictions — StyleBuilder's fold
            // only adopts an injected height when `size.height == nil`, so
            // the item renders at whatever its own declaration resolves to
            // while the LINE was sized from 30pt that nobody measures.
            // Measured symptom before this guard: `height: 50%` on one of
            // four items produced 55 + 10 + 50 = 115pt of lines inside a
            // declared 110pt box (it overflowed), where the pre-lane hug
            // stayed at 95. Refuse the whole container — the same
            // no-guessing rule the padding/margin/content-size arms use.
            guard cs.height == nil || crossExplicit != nil else { return nil }
            guard let cross = FlexWrapPlan.hypotheticalCross(
                explicitCrossPx: crossExplicit,
                clampedCross: cs.minHeight != nil || cs.maxHeight != nil,
                isEmptyLeaf: (child.children?.isEmpty ?? true)
                    && (child.text?.isEmpty ?? true),
                hasCrossBands: Self.declaresBoxBands(child),
                // The harness's synthetic minimum box (MinBoxFloor):
                // 30pt on the product/baseline path, dropped entirely
                // under WPT capture — so an empty leaf is 0 there.
                emptyFloorPx: wptCaptureMode ? 0 : (StyleBuilder.minFloor(for: cs).height ?? 0))
            else { return nil }
            crosses.append(cross)
            // §8.3/§8.4 stretch precondition: the resolved alignment is
            // stretch AND the item has an AUTO cross size (an explicit
            // height always wins).
            let align = CSSFlexMath.resolvedAlign(self: agg.alignSelf,
                                                  items: parentAgg.alignItems)
            stretchy.append(align == .stretch && crossExplicit == nil)
        }
        // §9.3 + §9.4 step 7/8 — identical calls to FlowLayout's.
        let lines = FlexWrapPlan.breakLines(mainSizes: mains,
                                            containerMain: mainAvail,
                                            gap: gaps.column)
        let base = lines.map { line in
            (line.first...line.last).map { crosses[$0] }.max() ?? 0
        }
        let lineCross = FlexWrapPlan.stretchLines(base: base,
                                                  containerCross: crossAvail,
                                                  gap: gaps.row)
        var plan: [Int: CGFloat] = [:]
        for (li, line) in lines.enumerated() {
            for i in line.first...line.last where stretchy[i] {
                // Only a line that actually GREW injects anything: with
                // no leftover cross space the item already measures at
                // the line's cross size, and writing the value anyway
                // would turn a `minHeight` floor into an exact frame on
                // boxes the committed corpus renders today.
                if lineCross[li] > crosses[i] { plan[i] = lineCross[li] }
            }
        }
        return plan.isEmpty ? nil : plan
    }

    /// Wave 48 (lane W7) — the MAIN-size twin of [flexWrapStretchPlan]:
    /// the forced main (inline, row direction) size a wrap item's own
    /// paint chain must adopt when its `flex-basis` resolves statically.
    /// FlowLayout now SIZES such an item at its basis (its header, item
    /// 2), but a SwiftUI proposal is advisory and an IR child ignores it
    /// — without this fold WPT flex-gap-decorations-025's
    /// `flex-basis: 100%` items are PLACED on their own 390pt lines while
    /// their teal backgrounds still paint at intrinsic 0pt width.
    ///
    /// Same adoption rule as the Layout, by construction: inflexible
    /// items only (`flex-grow: 0` — the wrap paths run no §9.7, so a
    /// grow-rewritten basis must not be painted either), px bases
    /// directly, percent bases against the container's definite main
    /// content size (css-flexbox-1 §7.2.3), clamped to it. Items with
    /// padding/border/margin are refused ([declaresBoxBands]) — the
    /// basis-to-frame conversion depends on box-sizing, and a wrong
    /// frame is worse than the hug. Row direction only: a column
    /// container's main is the BLOCK axis whose injection channel
    /// (gridStretchHeight) is owned by other plans, and no wave48-cal
    /// column-wrap test carries a flex basis — named, not wired.
    private func flexWrapMainPlan(style: ComponentStyle,
                                  children: [IRComponent],
                                  column: Bool) -> [Int: CGFloat]? {
        // Row-direction wrap containers only (see the doc note above).
        guard !column, !children.isEmpty else { return nil }
        // A leading text placeholder shifts the 1:1 index map — bail
        // honestly (same rule as flexWrapStretchPlan / flexMainPlan).
        guard component.text?.isEmpty != false else { return nil }
        // The percent base: this container's definite main CONTENT size.
        // Indefinite → a percent basis behaves as auto (§7.2.3) and a px
        // basis still resolves (no base needed).
        let mainAvail = flexContentSize(style: style, vertical: false)
        var plan: [Int: CGFloat] = [:]
        for (i, child) in children.enumerated() {
            var agg = LayoutAggregate()
            FlexboxExtractor.extract(from: child.properties, into: &agg)
            // display:none / contents children break the plan-to-subview
            // index map — refuse the whole container, exactly like the
            // stretch plan (its SKEPTIC note has the measured symptom).
            guard agg.display != DisplayKeyword.none,
                  agg.display != DisplayKeyword.contents else { return nil }
            // Inflexible items only — the Layout's identical gate.
            guard (agg.flexGrow ?? 0) == 0 else { continue }
            // Padding/border/margin: the basis-to-frame conversion needs
            // the effective box-sizing — refuse rather than guess (the
            // stretch plan's declaresBoxBands rationale, main-axis).
            guard !Self.declaresBoxBands(child) else { continue }
            switch agg.flexBasis {
            case .px(let p)?:
                // Clamped like the Layout (Compose KNOWN-GAP parity).
                plan[i] = mainAvail.map { min(p, $0) } ?? p
            default:
                // A share needs the definite base; indefinite → auto, like auto/content/absent: measured, no fold.
                if let avail = mainAvail, let share = agg.flexBasis?.share(of: avail) { plan[i] = min(share, avail) }
            }
        }
        return plan.isEmpty ? nil : plan
    }

    /// Does this component declare padding, a border, or a margin? The
    /// wrap stretch plan refuses all three:
    ///  • padding/border inflate the frame by an amount that depends on
    ///    the effective `box-sizing` (WPT capture flips it to
    ///    content-box), so the frame extent is not derivable from the IR
    ///    alone;
    ///  • a margin makes the item's OUTER cross size (what §9.4 step 7
    ///    measures, and what FlowLayout sees when it measures the
    ///    subview) differ from the box size this plan would inject —
    ///    injecting the line cross as the BOX height would then push the
    ///    outer size past the line.
    /// Over-refusal is deliberate: `BorderRadius` paints nothing into
    /// layout but still bails. A skipped stretch leaves the wave-24
    /// hug; a wrong one paints at a size the Layout never places.
    private static func declaresBoxBands(_ component: IRComponent) -> Bool {
        component.properties.contains {
            $0.type.hasPrefix("Padding") || $0.type.hasPrefix("Border")
                || $0.type.hasPrefix("Margin")
        }
    }

    // MARK: - Text wrap width (lane IOS-TEXT fix 1)

    /// The CONTENT-BOX inline size a real-text run wraps at — the input
    /// to the greedy pre-break in PlaceholderLabel. An explicit IR width
    /// resolves through the SAME subtraction lane the flex plan uses
    /// (flexContentSize: declared border-box width − padding band −
    /// painted borders); a fit-content box wraps at the containing-block
    /// cap (css-sizing-3 §5.1 — the widest the box can lay out before
    /// text must wrap), minus this element's own padding + borders. Nil
    /// only when the arithmetic degenerates (≤ 0).
    func textWrapWidth(style: ComponentStyle) -> CGFloat? {
        // Declared width → definite content box, same lane as flex.
        if let w = flexContentSize(style: style, vertical: false) { return w }
        // Fit-content: the proposal cap is the containing block…
        var w = style.spacing.context.containingBlockWidth
        if let staticRoom { w = min(w, staticRoom) }
        // …minus the element's own padding band (same resolver lane as
        // the paint chain, StyleBuilder.horizontalPaddingPx)…
        w -= StyleBuilder.horizontalPaddingPx(style)
        // …and its painted border widths (border-style:none = used 0,
        // CSS 2.1 §8.5.3 — the same hasBorder gate flexContentSize uses).
        if let b = style.borderSides {
            w -= b.start.hasBorder ? (b.start.effectiveWidth ?? 0) : 0
            w -= b.end.hasBorder   ? (b.end.effectiveWidth ?? 0)   : 0
        }
        return w > 0 ? w : nil
    }

    // MARK: - Multicol distribution (lane ios-multichild-multicol)

    /// The USED column-gap for a multicol container, in px — the single
    /// resolver behind the wave-9 fill basis, the wave-10 fragment plan
    /// AND the greedy distribution slots (they must agree or the fill
    /// width and the slot width drift apart). A declared ColumnGap/Gap
    /// resolves through the SAME GapApplier lane the flow container's
    /// spacing uses; an UNDECLARED gap is `normal`, which for multicol
    /// containers is 1em (css-align-3 §8) — the element's resolved
    /// font-size, NOT the GapConfig zero default (that zero is right for
    /// flex/grid, where `normal` means no gap). Non-multicol callers get
    /// 0 without touching the resolver.
    private func multicolUsedGapPx(style: ComponentStyle) -> CGFloat {
        // Only multicol containers consume a column-gap basis.
        guard style.columns?.isMulticolContainer == true else { return 0 }
        // Declared gap (Gap shorthand expands to ColumnGap on the
        // converter, but check both — GapExtractor reads both).
        if resolvedProperties.contains(where: {
            $0.type == "ColumnGap" || $0.type == "Gap" }) {
            // Percent column-gap resolves against the inline axis — the
            // container's content-box width (the same flexContentSize
            // subtraction the childCB channel publishes).
            return GapApplier.resolve(style.spacing.gap,
                                      context: style.spacing.context,
                                      parentWidth: flexContentSize(style: style,
                                                                   vertical: false)).column
        }
        // `column-gap: normal` = 1em for multicol (css-align-3 §8).
        return CGFloat(style.spacing.context.fontSizePx)
    }

    /// Wave 57 (L7 U2) — this container's text and blocks as one column strip,
    /// or nil for every other shape; WPT capture only.
    private var multicolRunStrip: MulticolRunStrip? {
        guard wptCaptureMode, component.meta?.runs != nil else { return nil }
        // Not `resolvedProperties`: that list reads `inFlowChildren`, which reads
        // this. Own declarations last, so they win over the inherited ones.
        return MulticolRunStrip.resolve(component, properties: inheritedTextProperties + component.properties)
    }

    /// Wave 58 (L4) — this container's boxes when MulticolBoxFlow can plan them; WPT capture only.
    private var multicolBoxTree: MulticolBoxTree? {
        // The plan needs the width before layout: declared, or handed down by the parent.
        guard wptCaptureMode, component.children?.isEmpty == false,
              wptBlockFlowFillWidth != nil || component.properties.contains(where: { $0.type == "Width" })
        else { return nil }
        return MulticolBoxTree.of(component, inherited: inheritedTextProperties) {
            PropertyTracker.logOnce(key: "multicol-box-flow-" + $0, message: "multicol: no box plan, " + $0)
        }
    }

    /// Wave 59 (L1) — this container's columns when they hold absolute boxes that are cut with a box in them;
    /// WPT capture only. A container that an outer column edge cuts keeps its rows of columns.
    private var multicolPlaced: MulticolPlacedBoxes.Plan? {
        guard wptCaptureMode, multicolNestedCuts[component.id] == nil else { return nil }
        return MulticolPlacedBoxes.plan(component, inherited: inheritedTextProperties) {
            PropertyTracker.logOnce(key: "multicol-placed-" + $0, message: "multicol: no plan for absolute boxes, " + $0)
        }
    }

    /// Wave 59 (L2) — the rows of the one grid in this multicol container; WPT capture only.
    private var multicolGridRows: [IRComponent]? { wptCaptureMode ? MulticolGridRows.of(component) : nil }

    private func multicolBoxFlow(style: ComponentStyle) -> MulticolBoxFlowView? {
        guard let tree = multicolBoxTree,
              let width = flexContentSize(style: style, vertical: false) ?? containingBlockWidth else { return nil }
        return MulticolBoxFlowView(tree: tree, widthPx: Double(width), rule: gapDecorationsConfig?.column,
                                   ruleColor: style.text.color ?? .primary)
    }

    /// Wave 58 (L27) — this container's own text shared out over its columns, or
    /// nil for every other shape; WPT capture only. MulticolTextColumns decides.
    private func multicolTextColumns(style: ComponentStyle)
        -> (columns: [String], widthPx: CGFloat, gapPx: CGFloat, style: ComponentStyle)? {
        guard MulticolTextColumns.soleText(component) != nil, !style.text.noWrap, !style.text.preservesSpaces,
              let box = multicolBox(style: style),
              let lineHeight = Self.effectiveLineHeight(
                declared: style.text.lineHeight, declaredNormal: style.text.lineHeightIsNormal,
                fontSizePx: style.text.fontSize ?? 16, wptCaptureMode: wptCaptureMode) else { return nil }
        let label = PlaceholderLabel(name: component.name, rawText: component.text, color: nil,
                                     textConfig: style.text, backgroundColor: nil,
                                     wptCaptureMode: wptCaptureMode, lang: component.meta?.lang,
                                     horizontalWritingMode: true)
        let width = CGFloat(box.used.widthPx)
        guard let columns = MulticolTextColumns.resolve(component, box: box, lineHeight: lineHeight, breakText: {
            label.lines(at: width, clamp: $0)
        }) else { return nil }
        // `max-lines` counts in each column (css-overflow-4 §5.2); the lines are chosen.
        var own = style
        own.text.lineClampLimit = nil
        return (columns, width, CGFloat(box.gapPx), own)
    }

    /// Wave 60: the columns of a container of headings and paragraphs (MulticolParagraphs).
    private func multicolParagraphs(style: ComponentStyle) -> (plan: MulticolSlicePlan, widthPx: Double)? {
        let children = FlexboxApplier.sorted(inFlowChildren)
        let wrapper = MulticolParagraphs.wrapper(children, fontPx: Double(style.text.fontSize ?? 16))
        let blocks = wrapper?.blocks ?? children
        // Wave 60: a rule about breaks holds for one paragraph alone as well (MulticolBreakRules).
        let ruled = MulticolBreakRules.holds(component, blocks)
        // One paragraph is cut like many where nothing limits the height of the columns.
        let lone = blocks.count == 1 && style.size.height == nil && style.size.maxHeight == nil && style.columns?.continueDiscard != true
        guard wptCaptureMode, blocks.count > 1 || (ruled || lone || ColumnTextAmongBlocks.isRow(component)) && blocks.count == 1, outOfFlowChildren.isEmpty, component.text?.isEmpty != false,
              ruled || lone || wrapper != nil || ColumnTextAmongBlocks.isRow(component) || multicolDistributes(style: style), blocks.allSatisfy({ MulticolParagraphs.isText($0, ruled: ruled) }),
              let box = multicolBox(style: style) else { return nil }
        var handed = InheritedText.inheritable(from: resolvedProperties)
        if wrapper != nil, let own = children.first?.properties {
            handed = InheritedText.inheritable(from: InheritedText.merge(own: own, inherited: handed))
        }
        let across = CGFloat(box.used.widthPx - (wrapper?.across ?? 0))
        var parts: [MulticolParagraphs.Block] = [], margins: [(top: Double, bottom: Double)] = []
        for block in blocks {
            guard let own = MulticolParagraphs.used(block, handed: handed, fontPx: style.text.fontSize ?? 16) else { return nil }
            let text = StyleBuilder.build(from: own).text
            guard !text.noWrap, !text.preservesSpaces, (text.textIndentPx ?? 0) == 0 else { return nil }
            var config = text
            InstalledNamedFonts.apply(to: &config, properties: own, enabled: true)
            let lineHeight = Self.effectiveLineHeight(declared: text.lineHeight, declaredNormal: text.lineHeightIsNormal,
                                                      fontSizePx: text.fontSize ?? 16, wptCaptureMode: true)
                ?? LineBoxMetrics.contentHeight(fontSizePx: text.fontSize ?? 16, design: config.fontDesign, faceName: config.fontFaceName)
            let label = PlaceholderLabel(name: block.name, rawText: MulticolParagraphs.letters(block), color: nil, textConfig: config, backgroundColor: nil,
                                         wptCaptureMode: true, lang: block.meta?.lang, horizontalWritingMode: true)
            let count = max(1, label.lines(at: across, clamp: nil).count)
            parts.append(.init(gap: 0, lines: count, height: Double(lineHeight), rules: .of(block, parent: component)))
            guard let margin = MulticolParagraphs.margins(block, fontPx: Double(text.fontSize ?? 16)) else { return nil }
            margins.append(margin)
        }
        for (i, gap) in MulticolParagraphs.gaps(margins).enumerated() { parts[i].gap = gap }
        // The space over the box around them meets the margin of the first one (CSS 2.1 §8.3.1).
        if let wrapper { parts[0].gap = wrapper.collapses ? max(parts[0].gap, wrapper.top) : parts[0].gap + wrapper.top }
        let row = MulticolBreakRules.row(component, fontPx: style.text.fontSize ?? 16)
        return MulticolParagraphs.plan(parts, in: box, row: row, markRoomPx: MulticolParagraphs.markRoom(blocks),
                                       trail: wrapper == nil ? margins.last?.bottom ?? 0 : 0).map { ($0, box.widthPx) }
    }

    /// Wave 60: the columns of a container whose whole content is one line of text and members.
    private func multicolLine(style: ComponentStyle) -> MulticolCaptureBox? {
        guard wptCaptureMode, component.meta?.runs?.isEmpty == false, outOfFlowChildren.isEmpty, component.children?.isEmpty == false,
              let box = multicolBox(style: style), box.used.count > 1,
              usedFold(style: style, hostIsRow: false) != nil else { return nil }
        return box
    }

    /// Wave 56 (L17) — this multicol container's used box, WPT capture only.
    private func multicolBox(style: ComponentStyle) -> MulticolCaptureBox? {
        guard wptCaptureMode else { return nil }
        return MulticolCaptureBox(style: style, properties: resolvedProperties,
                                  gapPx: multicolUsedGapPx(style: style))
    }

    /// The distribution gate: does THIS container route its children
    /// through MulticolGreedyLayout (Android's greedy multi-child column
    /// distribution) instead of the block vertical stack?
    ///
    /// Android parity map: Compose flips a BLOCK container to
    /// DisplayType.MULTI_COLUMN whenever ColumnCount/ColumnWidth is
    /// present (ComponentRenderer.extractDisplayConfig) and routes ALL
    /// its children through MultiColumnDistributionLayout. iOS keeps the
    /// SINGLE-child family on its established paths (wave-9 column fill
    /// + wave-10 fragmentation — both byte-identical under this gate),
    /// so only 2+ in-flow children distribute; a lone child in column 0
    /// is visually identical to the vertical stack anyway (D6 pins that
    /// degenerate case in the shared table).
    private func multicolDistributes(style: ComponentStyle) -> Bool {
        // §2: a multicol container needs a non-auto count or width…
        style.columns?.isMulticolContainer == true
            // …on a BLOCK container (the Android flip only rewrites
            // DisplayType.BLOCK; declared flex/grid/inline displays keep
            // their own formatting context on both platforms)…
            && style.layout.display == .block
            // …with 2+ in-flow children (absolute boxes ride the overlay
            // and never distribute — css-multicol-1 §2 in-flow only).
            // Wave-21 wiring hook (lane MULTICOL): under WPT capture,
            // spanners don't count — a sole flow child + spanner routes to
            // the vertical stack where the balanced fragment row owns it.
            && (wptCaptureMode
                ? MulticolSpannerFlow.flowCount(
                    MulticolSpannerFlow.rolesFor(children: inFlowChildren)) >= 2
                : inFlowChildren.count >= 2)
    }

    // MARK: - Float row packing (wave-19 lane FLOAT)

    /// The block container's float-run plan, or nil when this container
    /// keeps the plain VStack — the iOS twin of Compose
    /// ComponentRenderer.blockFloatSegments (pins P1/P2/P8).
    ///
    /// nil when ANY of:
    ///  • not in composed-WPT capture (P8 — the dark-stage 327 corpus
    ///    must keep the VStack byte-identically);
    ///  • the sorted in-flow children contain no ≥2 streak of
    ///    left-floating siblings (run-free containers stay frozen).
    /// The segmentation runs over the SAME `FlexboxApplier.sorted`
    /// array contentOrPlaceholder renders, so FloatBlockLayout's
    /// subview indices line up by construction.
    // MARK: - Table separated tracks (wave-34 lane T)

    /// One box's resolved CSS 2.1 §17.6.1 track plan — the parameters
    /// `TableSeparatedLayout` needs, plus what (if anything) this box
    /// publishes to its descendants.
    struct TableTrackPlan {
        /// `.vertical` for the table box and its row groups; `.horizontal`
        /// for a row, whose cells run in the inline direction.
        let axis: TableSeparatedLayout.Axis
        /// Spacing inserted between successive children.
        let spacing: CGFloat
        /// §17.6.1's outer band, horizontal half (table box only).
        let bandWidth: CGFloat
        /// §17.6.1's outer band, vertical half (table box only).
        let bandHeight: CGFloat
        /// Non-nil only for a TABLE box: the used spacing its rows read.
        let publish: TableSeparatedTracks.Spacing?
        /// Wave 57 (L6 U4), vertical tables only: rows start right …
        var fromRight: Bool = false
        /// … and cells at the bottom (VerticalTableFlow).
        var fromBottom: Bool = false
    }

    /// Wave 57 (L11 U6): this table's cells on spanning tracks — every cell box
    /// first, then every content above it. The cells skip the child loop, so they
    /// get here what the row would have passed on.
    private func spannedTable(_ grid: TableSpanGrid.Grid, widths: [Double]?) -> some View {
        let spacing = TableSeparatedTracks.usedSpacing(
            properties: resolvedProperties, sourceTag: component.meta?.sourceTag) ?? .zero
        if let parts = stickyParts(grid) {
            // Wave 63: with cells, rows or groups that stick.
            return AnyView(asTableCells(StickyTable(parts: parts, grid: grid, layout: { layers, areas in
                TableSpanLayout(grid: grid, spacing: spacing, layers: layers, widths: widths, areas: areas)
            }) { stickyLayer($0, grid, parts) }))
        }
        let layers = TableCellLayers.order(grid)
        return AnyView(asTableCells(TableSpanLayout(grid: grid, spacing: spacing, layers: layers, widths: widths) {
            ForEach(layers.indices, id: \.self) { n in
                switch layers[n] {
                case .box(let i): TableCellBox(cell: grid.cells[i].component, borders: !grid.resolved)
                case .lines(let i): TableCellBox(cell: grid.cells[i].component, ground: false)
                case .content(let i): ComponentHost(component: TableSpanGrid.contentLayer(grid.cells[i].component))
                case .ground, .area, .whole: EmptyView()                                     // only in a table that sticks
                }
            }
        }))
    }

    /// Wave 59 (L9): this table on shared columns, with their used widths where the
    /// cells do not simply fit (TableColumnPlan), or nil for every other box.
    private func columnTable(style: ComponentStyle) -> (grid: TableSpanGrid.Grid, widths: [Double]?)? {
        let spacing = TableSeparatedTracks.usedSpacing(
            properties: resolvedProperties, sourceTag: component.meta?.sourceTag) ?? .zero
        return TableColumnPlan.of(component, properties: resolvedProperties, style: style,
                                  spacing: spacing.horizontalPx, text: cellTextExtents)
    }

    /// The least and the one-line width of a text in this tree, for the boxes that are
    /// measured before the layout (table cells, and since wave 60 grid items).
    private func cellTextExtents(_ text: String, _ spans: [InlineRunFlow.Span]?, _ properties: [IRProperty],
                                 _ lang: String?) -> TableFittedColumns.Want? {
        var config = StyleBuilder.build(from: properties).text
        // The face it is drawn in, not the generic one.
        InstalledNamedFonts.apply(to: &config, properties: properties, enabled: wptCaptureMode)
        return PlaceholderLabel(name: "", rawText: text, color: nil, textConfig: config, backgroundColor: nil,
                                wptCaptureMode: wptCaptureMode, lang: lang,
                                inlineSpans: spans, horizontalWritingMode: true).extents()
    }

    /// Wave 58 (L6): this vertical table on shared tracks (VerticalTableLayout).
    private func verticalTable(_ grid: VerticalTableGrid.Grid) -> some View {
        let spacing = TableSeparatedTracks.usedSpacing(
            properties: resolvedProperties, sourceTag: component.meta?.sourceTag) ?? .zero
        let used = component.with(properties: resolvedProperties, children: component.children)
        return asTableCells(VerticalTable(picture: VerticalTablePicture(grid, table: used), spacing: spacing))
            // The rows are skipped; a table inside a cell sets its own.
            .environment(\.verticalTableFlow, nil)
    }

    /// What the cells of a table laid out without its row boxes still need.
    private func asTableCells<Cells: View>(_ cells: Cells) -> some View {
        cells
        // A cell's containing block is the cell area, not this table's: no
        // stretch, fill or margin plan of an outer container may reach it.
        .environment(\.gridStretchHeight, nil)
        .environment(\.fillsLine, false)
        .environment(\.fillsColumn, false)
        .environment(\.flexStretchWidth, nil)
        .environment(\.wptBlockFlowFillWidth, nil)
        .environment(\.containingBlockWidth, nil)
        .environment(\.containingBlockHeight, nil)
        .environment(\.verticalWrapLimit, nil)
        .environment(\.marginCollapseOverride, nil)
        .environment(\.inheritedTextProperties, InheritedText.inheritable(from: resolvedProperties))
        .environment(\.cssVariables, mergedVariables)
    }

    /// The §17.6.1 track plan for THIS box, or nil when it keeps the plain
    /// VStack — the iOS analogue of the `blockFloatSegments` /
    /// `blockInlineAtomSegments` gates below.
    ///
    /// nil when ANY of:
    ///  • not in composed-WPT capture — the dark-stage 327 corpus must
    ///    keep the VStack byte-identically (it declares no table display
    ///    anywhere, so this is belt-and-braces, not the load-bearing gate);
    ///  • this box's role is not a table / row-group / row;
    ///  • it has no in-flow children, so there are no tracks to place.
    ///
    /// Wave 38 (lane N2) — the role now reads the HTML UA channel
    /// (`TableBoxTree.roleOf(_:sourceTag:)`) as well as the declared
    /// keyword. The css-tables corpus is HTML markup with no author
    /// `display`, so before this the gate saw NO table anywhere in 29 of
    /// the section's 48 tests and every `<table>` stacked its cells
    /// vertically; `meta.sourceTag` is the UA sheet's only sighting on the
    /// wire. A declared `display` still wins — the fallback fires only
    /// where the wire declared none.
    ///
    /// The plan runs over the SAME `inFlowChildren` array
    /// `contentOrPlaceholder` renders, so subview indices line up by
    /// construction — the discipline every custom Layout in this file
    /// shares.
    private func tableTrackPlan() -> TableTrackPlan? {
        // Composed-WPT capture only, mirroring the float / inline-atom gates.
        guard wptCaptureMode else { return nil }
        // css-tables-3 §2.1 role: declared keyword first, HTML UA tag second.
        let role = TableBoxTree.roleOf(resolvedProperties,
                                       sourceTag: component.meta?.sourceTag)
        let arrangement = TableSeparatedTracks.arrangement(role)
        guard arrangement != .none else { return nil }
        // No children ⇒ no tracks; the box keeps its ordinary box painting.
        guard !inFlowChildren.isEmpty else { return nil }
        if role == .table {
            // The table box owns the value. A nil answer means
            // `border-collapse: collapse` — §17.6.2's model has NO
            // border-spacing ("the border-spacing property is ignored"),
            // but its rows still stack and its cells still run inline, so
            // the tracks stay and only their spacing goes to zero.
            //
            // Wave 56 (L14 U2): cells that all have the same border share it
            // (§17.6.2), so the tracks then move BACK by one border width.
            let used = CollapsedTableGeometry.overlap(
                properties: resolvedProperties,
                sourceTag: component.meta?.sourceTag,
                children: component.children) ?? TableSeparatedTracks.usedSpacing(
                properties: resolvedProperties,
                // The HTML UA sheet's 2px is keyed on the `<table>`
                // ELEMENT, and meta.sourceTag is its only sighting — the
                // same channel AbsposCbUsedHeight's H3 lane reads.
                sourceTag: component.meta?.sourceTag) ?? .zero
            if let vertical = ownVerticalTableFlow {
                return vertical.plan(isRow: false, spacing: used, band: true, publish: used)
            }
            return TableTrackPlan(
                axis: .vertical,
                // §17.6.1: successive rows are separated by the VERTICAL
                // border-spacing.
                spacing: CGFloat(used.verticalPx),
                // …and the table box carries the outer band on all four
                // sides, which is what puts its first cell at +2,+2.
                // (A shared border is no band: the overlap is negative.)
                bandWidth: TableSeparatedTracks.outerBandApplies(role)
                    ? CGFloat(max(0, used.horizontalPx)) : 0,
                bandHeight: TableSeparatedTracks.outerBandApplies(role)
                    ? CGFloat(max(0, used.verticalPx)) : 0,
                publish: used)
        }
        // Row group / row: the value was published by the enclosing table.
        // Nil (no table ancestor) degrades to the CSS initial 0 rather
        // than inventing a band — a stray `display: table-row` still lays
        // its cells out inline, which is the part §17.6.1 and §17.6.2 agree on.
        let inherited = tableBorderSpacing ?? .zero
        // Wave 57 (L6 U4): inside a vertical table both axes are exchanged.
        if let vertical = verticalTableFlow {
            return vertical.plan(isRow: arrangement == .inlineRow, spacing: inherited,
                                 band: false, publish: nil)
        }
        switch arrangement {
        case .blockStack:
            // A row group is transparent for row ordering (§2.1): it
            // stacks rows exactly like the table, but sits INSIDE the
            // table's band, so it adds none of its own.
            return TableTrackPlan(axis: .vertical,
                                  spacing: CGFloat(inherited.verticalPx),
                                  bandWidth: 0, bandHeight: 0, publish: nil)
        case .inlineRow:
            // The fix: cells of a row run in the inline direction,
            // separated by the HORIZONTAL border-spacing.
            return TableTrackPlan(axis: .horizontal,
                                  spacing: CGFloat(inherited.horizontalPx),
                                  bandWidth: 0, bandHeight: 0, publish: nil)
        case .none:
            return nil
        }
    }

    /// Wave 57 (L6 U4) — the flow THIS table box gives its rows, nil when it is
    /// horizontal. Read only where the box is known to be a table.
    private var ownVerticalTableFlow: VerticalTableFlow? {
        guard wptCaptureMode, let sides = VerticalFlowSides.of(resolvedProperties) else { return nil }
        let collapse = resolvedProperties.last { $0.type == "BorderCollapse" }
        let keyword = ValueExtractors.normalize(ValueExtractors.extractKeyword(collapse?.data))
        return VerticalTableFlow(sides: sides, separated: keyword != "COLLAPSE")
    }

    /// Wave 57 (L6) — the used list with a vertical box's axes said in this
    /// runtime's horizontal words: flex (U3), and a vertical table's row without
    /// the edges it does not have (U4). Identity outside WPT capture.
    private func flowProperties(_ properties: [IRProperty]) -> [IRProperty] {
        guard wptCaptureMode else { return properties }
        if let table = verticalTableFlow,
           TableBoxTree.roleOf(properties, sourceTag: component.meta?.sourceTag) == .row {
            return table.rowBox(properties)
        }
        // Wave 58 (L6): VerticalTableLines draws a collapsing vertical table's border.
        if VerticalTableGrid.of(component, properties: properties)?.collapsed == true {
            return VerticalTableLines.withoutBorder(properties)
        }
        return VerticalFlexAxes.turned(component, properties)
    }

    /// The §9.5 float-avoidance shape this container lays out with, or nil. ONE
    /// read for the branch choice and for the fill width its children receive
    /// (wave 56, L13 U4), so the two can never disagree. G1 (capture only) and
    /// the §9.5.2-scope exclusion live here.
    private var floatAvoidShape: FloatAvoidPlan.Shape? {
        guard wptCaptureMode, clearanceScopePlan?.scopeIds.contains(component.id) != true else { return nil }
        return clearanceScopePlan?.stacks[component.id]   // wave 58: floats that also clear
            ?? FloatAvoidPlan.shape(component, containerProperties: resolvedProperties)
    }

    private func blockFloatSegments() -> [FloatRowPacking.Segment]? {
        // P8 — composed-WPT capture only (the environment flag the
        // capture screen sets; property fixtures / dark stage never do).
        guard wptCaptureMode else { return nil }
        // The exact render order of the child subviews (CSS `order`).
        let children = FlexboxApplier.sorted(inFlowChildren)
        // Wave-20 W3: the container's own Direction keyword decides how
        // the LOGICAL float/clear members map to physical sides
        // (css-logical-1 §2.1: rtl swaps inline-start/end). Read from
        // the container's declared properties only — the engine has no
        // inherited-direction channel, and the corpus (descendant-
        // static-position-002/004) declares physical `right` anyway.
        let rtl = component.properties.contains {
            $0.type == "Direction" &&
                ValueExtractors.extractKeyword($0.data)?.uppercased() == "RTL"
        }
        // Per-sibling facts: float side + the `<br clear>` break shape
        // (childless Clear-only marker — pin P2).
        let facts = children.map { child -> FloatRowPacking.ChildFacts in
            var fact = FloatRowPacking.facts(from: child.properties,
                                             hasChildren: child.children?.isEmpty == false,
                                             rtl: rtl)
            fact.lineBreak = child.meta?.role == "line-break"
            fact.fixedWidth = FloatRowPacking.hasFixedWidth(child.properties)
            fact.relativeWidth = !fact.fixedWidth && child.properties.contains {
                $0.type == "Width" && ValueExtractors.extractKeyword($0.data)?.lowercased() != "auto"
            }
            fact.clearing = FloatMixedRow.clearing(child)
            return fact
        }
        // Segment once; only a plan with an actual run leaves the VStack.
        let oneSided = FloatRowPacking.segment(facts)
        // Wave 59: a clearance plan places these floats itself (a multicol strip, §9.5.2).
        let placed = clearanceScopePlan?.adjustments ?? [:]
        let planned = children.contains { placed[$0.id] != nil }
        let segments = planned ? oneSided : FloatMixedRow.joined(oneSided, facts: facts)
        return segments.contains(where: { $0.isRun }) ? segments : nil
    }

    // MARK: - Inline atom flow (wave-20 lane W3)

    /// The block container's inline-atom plan, or nil when this
    /// container keeps the plain VStack — the iOS twin of Compose
    /// ComponentRenderer.blockInlineAtomSegments (pins P15/P19).
    ///
    /// nil when ANY of:
    ///  • not in composed-WPT capture (P19 — the dark-stage 327 corpus
    ///    must keep the VStack byte-identically);
    ///  • the sorted in-flow children contain no ≥2 streak of
    ///    inline-level atoms (run-free containers stay frozen).
    /// The segmentation runs over the SAME `FlexboxApplier.sorted`
    /// array contentOrPlaceholder renders, so InlineAtomBlockLayout's
    /// subview indices line up by construction.
    /// Wave 60: this block's lines when they hold boxes, or nil for every shape
    /// BoxLine leaves to others; WPT capture only.
    private func boxLine(style: ComponentStyle, rowGap: CGFloat) -> BoxLineLayout? {
        guard wptCaptureMode, component.meta?.runs?.isEmpty != false,
              (component.text ?? "").allSatisfy(\.isWhitespace) else { return nil }
        let children = FlexboxApplier.sorted(inFlowChildren)
        guard let groups = BoxLine.groups(children) else { return nil }
        // Controls and links at the start of the line have their own packer.
        let packed = style.text.textAlign == .leading ? blockInlineAtomSegments() : nil
        let hasControl = BoxLine.hasControl(children)
        if let packed, hasControl, !BoxLine.isTorn(groups, runs: packed.filter(\.isRun).map(\.indices)) { return nil }
        let size = style.text.fontSize ?? 16
        let height = Self.effectiveLineHeight(
            declared: style.text.lineHeight, declaredNormal: style.text.lineHeightIsNormal,
            fontSizePx: size, wptCaptureMode: true)
            ?? LineBoxMetrics.contentHeight(fontSizePx: size, design: style.text.fontDesign, faceName: style.text.fontFaceName)
        let box = ShiftedSpanLineGrowth.box(size: size, lineHeight: height,
                                            face: .of(name: style.text.fontFaceName, design: style.text.fontDesign))
        // The packer knows one line only, that of the reference's own text (UAWidgetIntrinsics.strutAscentPx).
        if packed != nil, !hasControl, style.text.fontFaceName == nil, abs(size - 16) < 0.5, abs(height - 20) < 0.5 { return nil }
        let wide = cellTextExtents("x x", nil, resolvedProperties, nil)?.line ?? 0
        let close = cellTextExtents("xx", nil, resolvedProperties, nil)?.line ?? 0
        let spaces = InlineAtomSpacing.after(rendered: children, siblings: component.children ?? [], outOfFlow: Self.isOutOfFlow)
        let anchor: CGFloat = style.text.textAlign == .center ? 0.5 : style.text.textAlign == .trailing ? 1 : 0
        let marks = zip(children, spaces).map { child, space -> (align: BoxLine.Align, space: Bool, breaks: Bool, below: CGFloat?) in
            let below = ControlOnLine.below(Self.atomKindOf(child), child) ?? BoxLine.lowerSide(child, below: box.down)
            return (BoxLine.align(child), space, child.meta?.sourceTag?.lowercased() == "br", below)
        }
        return BoxLineLayout(
            groups: groups,
            marks: marks,
            strut: BoxLine.Strut(up: box.up, down: box.down, space: CGFloat(max(0, wide - close)), halfX: size * 0.27),
            anchor: anchor, fills: style.size.width != nil, breaks: !style.text.noWrap, spacing: rowGap,
            pulls: children.map(BoxLine.pull))
    }

    private func blockInlineAtomSegments() -> [InlineAtomFlow.Segment]? {
        // P19 — composed-WPT capture only, mirroring the float gate.
        guard wptCaptureMode else { return nil }
        // The exact render order of the child subviews (CSS `order`).
        let children = FlexboxApplier.sorted(inFlowChildren)
        // Per-sibling atom facts from the decoded wire: originating tag
        // (meta.sourceTag), a declared Display override, element
        // children and text presence (the text-only-anchor guard, P15).
        // One predicate, two consumers (fix 3): the SAME isInlineAtom
        // read also guards the wptBlockFlowFillWidth fold, so the set of
        // children the fold skips and the set the atom rows pack are
        // equal by construction.
        // Wave-33 lane C (C2) — the SECOND atom family: an author-declared
        // `display: inline-block` box with a definite size. Same §9.4.2
        // packing, different geometry SOURCE (the wire, not the UA table),
        // so it enters the identical run. Deliberately OR'd here and NOT
        // folded into `isInlineAtom`: that predicate's other consumer is
        // the wptBlockFlowFillWidth guard, and a declared inline-block
        // already carries its own width, so widening it there would change
        // a fold this lane has not measured.
        let atomFlags = children.map {
            Self.isInlineAtom($0) || Self.inlineBlockAtomSpec($0, container: component.properties) != nil
        }
        // Segment once; only a plan with an actual run (≥2 consecutive
        // atoms) leaves the VStack — mirror of the float gate.
        let segments = InlineAtomFlow.segment(atomFlags)
        guard segments.contains(where: { $0.isRun }) else { return nil }
        // Wave 60: links that are words of a sentence belong to its paragraph.
        let line = InlineRunFlow.fold(runs: component.meta?.runs, children: children,
                                      totalChildCount: component.children?.count ?? 0,
                                      containerProperties: resolvedProperties, containerLang: component.meta?.lang)
        return line == nil && lineFold(style: nil, children: children) == nil ? segments : nil
    }

    /// Wave 60 (LineFold): the line that keeps its boxes and its sentence where the exact fold refused it.
    /// Without `style` the boxes are not measured.
    private func lineFold(style: ComponentStyle?, children: [IRComponent]) -> InlineRunFlow.Folded? {
        guard wptCaptureMode else { return nil }
        guard let style else {
            return LineFold.fold(component, children: children, properties: resolvedProperties, font: .asked)
        }
        let room = textWrapWidth(style: style) ?? 10_000
        return LineFold.fold(component, children: children, properties: resolvedProperties, font: lineFont(style)) { child, inherited, font in
            let probe = LineAtomProbe.measure(atomView(child, inherited: inherited, style: style), available: room,
                                              first: LineAtom.standsOnFirstLine(child))
            let size = CGSize(width: max(0, probe.size.width - BoxLine.pull(child)), height: probe.size.height)
            // A control the runtime draws itself has no text for SwiftUI: its table says where it stands.
            guard UAWidgetsResolve.resolve(component: child, properties: child.properties) != nil else {
                let first = FirstItemBaseline.of(child, height: probe.size.height) { item in
                    LineAtomProbe.measure(atomView(item, inherited: inherited, style: style), available: room).size.height
                }
                var box = LineAtom.box(child, size: size, baseline: first ?? probe.baseline, font: font)
                box.beyond = probe.size.width - size.width
                return box
            }
            let descent = ControlOnLine.descent(Self.atomKindOf(child), child)
            return LineAtom.box(child, size: probe.size, baseline: probe.size.height - descent, font: font)
        }
    }

    /// The one paragraph this box's text and inline children make, nil when there is none.
    private func usedFold(style: ComponentStyle, hostIsRow: Bool) -> InlineRunFlow.Folded? {
        let children = FlexboxApplier.sorted(inFlowChildren)
        if LineFold.isBetter(children), let line = lineFold(style: style, children: children) { return line }
        return InlineRunFlow.fold(runs: component.meta?.runs,
                                  children: children,
                                  totalChildCount: component.children?.count ?? 0,
                                  containerProperties: resolvedProperties,
                                  containerLang: component.meta?.lang,
                                  hostIsRow: hostIsRow)
            ?? lineFold(style: style, children: children)
    }

    /// The font of this box's own line.
    private func lineFont(_ style: ComponentStyle) -> LineAtom.Font {
        let size = style.text.fontSize ?? 16
        let line = Self.effectiveLineHeight(
            declared: style.text.lineHeight, declaredNormal: style.text.lineHeightIsNormal,
            fontSizePx: size, wptCaptureMode: true)
            ?? LineBoxMetrics.contentHeight(fontSizePx: size, design: style.text.fontDesign, faceName: style.text.fontFaceName)
        let face = ShiftedSpanLineGrowth.Face.of(name: style.text.fontFaceName, design: style.text.fontDesign)
        let named = style.text.fontFaceName.flatMap { UIFont(name: $0, size: size) }
        return LineAtom.Font(size: size, ascent: (face.ascentEm * size).rounded(), descent: (face.descentEm * size).rounded(),
                             line: line, halfX: (named?.xHeight ?? size * 0.546) / 2)
    }

    /// A box that stands on a line of this one, as wide as it wants to be.
    /// `width` is its measured margin box: a placed child counts its own sides from it.
    private func atomView(_ child: IRComponent, inherited: [IRProperty], style: ComponentStyle, width: CGFloat? = nil) -> some View {
        let sides = UAWidgetsResolve.resolve(component: child, properties: child.properties) == nil
            ? EdgeInsets() : ControlOnLine.margins(Self.atomKindOf(child), child)
        return ComponentHost(component: width.map { LineAtom.pinned(child, width: $0) } ?? child)
            .padding(sides)
            .environment(\.inlineAtomRunMember, true)
            .environment(\.inheritedTextProperties, inherited)
            .environment(\.containingBlockWidth, textWrapWidth(style: style))
            .environment(\.containingBlockHeight, flexContentSize(style: style, vertical: true))
            .environment(\.verticalWrapLimit, VerticalWrapLimit.of(style))
            .environment(\.wptBlockFlowFillWidth, nil)
            .environment(\.gridStretchHeight, nil)
            .environment(\.fillsLine, false)
            .environment(\.fillsColumn, false)
            .environment(\.flexStretchWidth, nil)
            .environment(\.marginCollapseOverride, nil)
            .environment(\.cssVariables, mergedVariables)
            .environment(\.wptCaptureMode, wptCaptureMode)
            .environment(\.styleViewport, styleViewport)
            // A decoration stops at a box that stands on the line (css-text-decor-3 §2.1).
            .environment(\.propagatedDecorations, [])
    }

    /// Wave-33 lane C (C2) — the declared-inline-block AtomSpec for one
    /// child, or nil when it is not that family. Split out so the two
    /// consumers (the segmenter above and the run's spec resolution in
    /// `styledContent`) read the SAME predicate and can never disagree
    /// about which children are in the run. Static + pure so the XCTest
    /// pins it against the real wire without a render surface.
    static func inlineBlockAtomSpec(
        _ component: IRComponent,
        container: [IRProperty]
    ) -> UAWidgetIntrinsics.AtomSpec? {
        InlineBlockAtom.spec(
            properties: component.properties,
            // B6 — own text / inline runs are the statically visible
            // line-box source; either moves the baseline off the bottom
            // margin edge (§10.8.1) and the box leaves this lane.
            hasOwnText: component.text?.isEmpty == false,
            hasOwnRuns: component.meta?.runs?.isEmpty == false,
            // B7 — the strut pins are solved for the harness's default line
            // box; a declared container line-height invalidates them
            // (absolute-tables-013's `line-height: 0` <td>).
            containerDeclaresLineHeight: container.contains { $0.type == "LineHeight" },
            isEmpty: component.children?.isEmpty != false && component.pseudos == nil
        )
    }

    /// Wave-20 fix 3 — the per-COMPONENT twin of the per-child atom
    /// facts in blockInlineAtomSegments: does this component itself
    /// qualify as an inline-level UA-widget atom (P15)? Consumed by the
    /// wptBlockFlowFillWidth fold guard in `styledContent` — an atom is
    /// inline-block by UA default (CSS 2.1 §10.3.9 shrink-to-fit), so
    /// the §10.3.3 block fill must never stretch it. Static + pure so
    /// the XCTest pins it against the real appearance-auto-001 wire
    /// without a render surface (the suppressesNamePlaceholder pattern).
    static func isInlineAtom(_ component: IRComponent) -> Bool {
        InlineAtomFlow.isAtom(
            tag: component.meta?.sourceTag,
            // css-display-3 §2: a declared non-inline display takes the
            // box out of the inline flow — same read the segmenter does.
            displayKeyword: component.properties.first(where: { $0.type == "Display" })
                .flatMap { ValueExtractors.extractKeyword($0.data)?.uppercased() },
            hasElementChildren: component.children?.isEmpty == false,
            hasText: component.text?.isEmpty == false
        )
    }

    /// A run member's widget kind for the shared UA geometry table
    /// (UAWidgetIntrinsics). The `type`/`multiple` attributes ride the
    /// wire as `meta.attrs` (the wave-20 widget-identity contract) and
    /// are decoded into IRMeta.attrs by lane W2's capsule — an absent
    /// capsule (pre-wave-20 wires, non-widget tags) folds to the
    /// textField/menulist defaults exactly like the HTML parser's
    /// missing-attribute states.
    static func atomKindOf(_ child: IRComponent) -> UAWidgetIntrinsics.Kind {
        UAWidgetIntrinsics.kind(
            tag: child.meta?.sourceTag,
            // The wire's `type` attribute (present-in-source only).
            typeAttr: child.meta?.attrs?.type,
            // The wire's boolean `multiple` presence (listbox height).
            multiple: child.meta?.attrs?.multiple == true
        )
    }

    // MARK: - Content

    /// Wave 57 (lane L3) — the ancestors' lines under this box's own text.
    var receivedDecorations: [DecorationColorOps.DecorationLine] {
        DecorationPropagation.stops(tag: component.meta?.sourceTag, properties: component.properties)
            ? [] : propagatedDecorations
    }

    /// Do `above`, the first children of the block, put nothing on its first line?
    private func beginsBlock(_ above: ArraySlice<IRComponent>, _ plan: InlineRunPlan.Plan?) -> Bool {
        let force = PlacedInForce(surface: mediaEnvironment)
        return above.indices.allSatisfy { (plan?.before[$0] ?? []).isEmpty && FirstLineIndent.leavesLine(force.of(above[$0])) }
    }

    /// Wave-32 lane R — ONE anonymous inline run, painted at its slot in the
    /// child walk.
    ///
    /// Routed through `PlaceholderLabel` for the same reason the leading-text
    /// site is: SwiftUI's `Text` inherits no styling, so a bare `Text(run)`
    /// would drop the component's font, colour, line-height and text-indent
    /// and the run would not match the glyphs around it. Every argument here
    /// is the leading-text call's argument — this is the SAME run, moved.
    ///
    /// The element's own lines come with it (RunDecorations.swift).
    /// - Parameter isFirst: does the text begin the block? Only its first line has the `text-indent`.
    @ViewBuilder
    private func inlineRunLabel(_ written: String, style: ComponentStyle, isFirst: Bool) -> some View {
        // A space at the start of a line goes (css-text-3 §4.1.2), and would take the strip of the indent with it.
        let text = isFirst && wptCaptureMode && !TextAmongBlocks.isGap(written) && !TextAmongBlocks.preservesSpaces(resolvedProperties)
            ? String(written.drop { TextAmongBlocks.isGap(String($0)) }) : written
        PlaceholderLabel(
            name: text,
            // Without it an underscore in the text is taken for a name's.
            rawText: text,
            // Same currentColor bottom-out as the leading-text label: spec
            // BLACK under the WPT ref injection, the stage default otherwise.
            color: style.text.color
                ?? (currentColorBottomsOut
                        ? WPTCanvas.captureTextInk(
                            wptCaptureMode: wptCaptureMode,
                            defaultInk: InheritedText.defaultTextColor)
                        : nil),
            textConfig: isFirst ? style.text : FirstLineIndent.behindFirstLine(style.text, capture: wptCaptureMode),
            backgroundColor: style.backgroundColor,
            clipTextGradient: nil,
            fillWidth: style.size.width != nil,
            wptCaptureMode: wptCaptureMode,
            wrapWidth: textWrapWidth(style: style),
            // Wave 40 (lane T2) — the component's COMPUTED content
            // language (`meta.lang`), the input the `hyphens: auto`
            // dictionary gate needs. nil for every CSS-envelope fixture.
            lang: component.meta?.lang,
            // Wave 57 — the element's own lines (`<u>` around a block child).
            decorations: DecorationWire.runLines(component),
            // Wave 57 (lane L3) — the lines of the boxes around this one.
            receivedDecorations: receivedDecorations + DecorationPropagation.uaLine(component),
            // Wave 52 (lane L9, F4) — the drawn-marker clamp the pre-break
            // bakes; nil for no clamp / a suppressed marker / bare max-lines.
            blockEllipsisClamp: GreedyLineBreaker.drawnClamp(
                limit: style.text.lineClampLimit, properties: component.properties),
            // Wave 53 (lane L2, D3) — the pre-break's soft-hyphen clause is
            // horizontal-only; the merged list carries an inherited mode.
            horizontalWritingMode: WritingModeExtractor.extract(from: resolvedProperties)?.isVertical != true,
        ).indentingFirstLine()
    }

    /// Wave 57 (L4 U5) — hands `RubyLineLayout` this renderer's own label for
    /// the bases and the readings (css-ruby-1; see RubyPairs.swift).
    private func rubyLine(_ line: RubyPairs.Line, style: ComponentStyle) -> some View {
        // The block's own computed size when it (or an ancestor) declares one,
        // else the 16px default.
        let basePx = style.text.fontSize ?? 16
        let declared = resolvedProperties.contains { $0.type == "FontSize" }
        let readingPx = RubyPairs.readingSize(basePx: basePx, declared: declared)
        // The ink every run without a colour takes; the underline needs it spelled out.
        let ink = style.text.color ?? WPTCanvas.captureTextInk(
            wptCaptureMode: wptCaptureMode, defaultInk: InheritedText.defaultTextColor)
        // The layout paints the one underline, so neither label may.
        var baseText = style.text
        baseText.underline = false
        // The UA sheet's `rt { font-size: 50%; line-height: normal }`.
        var readingText = baseText
        readingText.fontSize = readingPx
        readingText.lineHeight = nil
        // One label per text, exactly as the leading-text site builds it.
        let label = { (text: String, config: TextConfig) in
            PlaceholderLabel(name: text, rawText: text, color: ink, textConfig: config,
                             backgroundColor: style.backgroundColor,
                             wptCaptureMode: wptCaptureMode, lang: component.meta?.lang,
                             horizontalWritingMode: true)
        }
        let readings: [[String]] = line.pairs.map { RubyPairs.letters($0.reading, start: line.start) }
        return RubyLineLayout(parts: readings.map(\.count), start: line.start, under: line.under, basePx: basePx, readingPx: readingPx) {
            ForEach(Array(line.pairs.enumerated()), id: \.offset) { i, pair in
                label(pair.base, baseText)
                ForEach(Array(readings[i].enumerated()), id: \.offset) { _, part in label(part, readingText) }
            }
            if line.underlined { Rectangle().fill(ink) }
        }
        // The block's text style set the platform underline on everything in it.
        .modifier(OwnedDecorationSuppressor(underline: true, strikethrough: false))
    }

    ///
    /// Wave-32 lane R: `interleaveRuns` is opt-in per CALL SITE, not derived
    /// from the component. Only the plain block `VStack` passes true — every
    /// other branch hands its subviews to a custom `Layout` that indexes them
    /// against the sorted child array plus a `leadingCount`, so an extra
    /// anonymous-run subview would silently shift every placement. False
    /// keeps this function byte-identical to wave 31.
    @ViewBuilder
    private func contentOrPlaceholder(style: ComponentStyle,
                                      interleaveRuns: Bool = false,
                                      // Wave 56 (L15 U3): see RowHostBreaks.
                                      hostIsRow: Bool = false,
                                      // Wave 63: a stack without gaps, or a StickyCopies.
                                      copiesInStack: Bool? = nil) -> some View {
        // ── wave-30 lane-3 OWN-DISPLAY marker (fix B1, see
        // StyleEngine/lists/ListItemMarkerGate.swift). css-lists-3 §3.1
        // attaches the ::marker to the BOX, not the tag: a
        // `display: list-item` element that is not an `<li>` under a list
        // container generates one too, and both natives painted nothing for
        // it. Emitted FIRST — ahead of the root ::before below — because CSS
        // orders ::marker before ::before (the same ordering web's
        // NodeRenderer spells out at its `markerNode` positional argument).
        // Skipped for every component that is not a self-marking `inside`
        // list item, i.e. for the whole 327-pair dark stage and every tagged
        // `<li>` (those keep the parent-loop markerPlacement path).
        if let handed = handedListMarker, handed.itemId == component.id {
            // Wave 56 (R1) — an `<li>` whose content starts with a block box: the
            // list resolved its marker and handed it down, for this same line.
            ownListMarker(style: style, painted: handed.painted,
                          markerText: handed.text, type: handed.type, ink: handed.ink)
        } else if ListItemMarkerGate.rendersOwnLeadingMarker(
                sourceTag: component.meta?.sourceTag,
                properties: resolvedProperties),
                  // Wave 56 (R1) — marker and text are one line: the leaf
                  // label below paints it.
                  ownMarkerPrefix.isEmpty {
            let markerText = ListItemMarkerGate.ownMarkerText(resolvedProperties)
            ownListMarker(style: style, painted: markerText, markerText: markerText,
                          type: ListItemMarkerGate.ownMarkerConfig(resolvedProperties).type)
        }
        // ── wave-28 lane-PG ROOT-SCOPE generated box (see RootPseudoBox.swift).
        // This function is the ONE content emitter every container branch
        // calls, so emitting here puts the box FIRST in the flow — exactly
        // where web's NodeRenderer puts its ::before span and where Compose's
        // RenderContent puts its twin. Nil for every component that is not a
        // body-root carrying a paintable `pseudos` bucket, i.e. for the whole
        // 327-pair dark stage and for every ordinary element.
        if let pseudoSpec = RootPseudo.specFor(component: component, role: "before") {
            RootPseudoBoxView(
                spec: pseudoSpec,
                // css-contain-1 §3.1: a contained body does not propagate its
                // direction to the viewport, so the root-owned box keeps the
                // root's own `ltr` and sits physically left.
                pinInlineStart: RootPseudo.containmentBlocksDirectionPropagation(
                    RootPseudo.containKeywords(of: component))
            )
        }
        // ── Wave-20 lane-W2 UA-widget mount hook (the ONLY renderer entry
        // for widget content). WPT capture only: a form-control component
        // (meta.sourceTag + meta.attrs, css-ui-4 §7 appearance ≠ none)
        // paints its Chromium-lookalike replica INSTEAD of text/children
        // content — painting lives in StyleEngine/widgets/UAWidget*.
        // Dark stage: wptCaptureMode is false on every 327 path → no-op.
        if wptCaptureMode,
           let spec = UAWidgetsResolve.resolve(component: component,
                                               properties: resolvedProperties) {
            // Wave-38 lane N1 — the BLOCK-context line box. A widget packed
            // into an inline atom RUN is already placed against its row
            // baseline by InlineAtomBlockLayout, so it paints flush; a LONE
            // widget is block-stacked and, before this lane, its wrapper
            // advanced by the bare border-box height (css-ui
            // appearance-revert-001 drifted 33px over 14 rows → 0.8222).
            // UAWidgetBlockLine supplies the missing §10.8 leading.
            let blockLead = inlineAtomRunMember
                ? nil
                : UAWidgetsResolve.blockLead(component: component,
                                             properties: resolvedProperties)
            // Padding OUTSIDE the replica and INSIDE the component box: the
            // widget's own background/border (already painted on the box by
            // the modifier chain) keeps its geometry, while the block
            // advance grows to the line box height. CSS px == pt at the
            // capture scale. Nil lead keeps the frozen, UNMODIFIED view —
            // an explicit branch rather than a zero padding, so every
            // pre-wave-38 widget composition is byte-identical.
            // Wave 56 (U4) — a button stretched between its insets fills the
            // used box. It is out of flow, so no line box adds a lead.
            // Wave 60: one a flex row sized is drawn at that size (UAFieldSize).
            // A wide mark is no lower than its own padding and border, which are not painted.
            let markRoom = UAWidgetView.markRoom(spec.kind, resolvedProperties)
            let item = UAFieldSize.itemBox(
                spec, component.properties, width: flexStretchWidth, height: gridStretchHeight,
                natural: UAWidgetsGeometry.intrinsicSize(spec: spec, measure: UAWidgetView.measureLabel))
            if item == nil, UAFieldSize.isShare(spec.kind, component.properties) {
                // Wave 60: the bar takes the width its box got.
                let height = UAWidgetsGeometry.intrinsicSize(spec: spec, measure: UAWidgetView.measureLabel).h
                GeometryReader { proxy in
                    UAWidgetView(spec: spec, box: CGSize(width: proxy.size.width, height: height))
                }
                .frame(height: height)
                .padding(.top, CGFloat(blockLead?.topPx ?? 0))
                .padding(.bottom, CGFloat(blockLead?.bottomPx ?? 0))
            } else if let box = item ?? UAButtonStretch.usedBox(spec, component.properties, size: style.size) {
                UAWidgetView(spec: spec, box: box)
            } else if let lead = blockLead {
                UAWidgetView(spec: spec, scale: UAWidgetView.markScale(spec.kind, resolvedProperties))
                    .frame(maxWidth: markRoom, minHeight: markRoom.map { _ in StyleBuilder.paddingAndBorderBands(style).v })
                    .padding(.top, CGFloat(lead.topPx))
                    .padding(.bottom, CGFloat(lead.bottomPx))
                    .padding(.leading, CGFloat(lead.startPx))
            } else {
                UAWidgetView(spec: spec, scale: UAWidgetView.markScale(spec.kind, resolvedProperties))
                    .frame(maxWidth: markRoom, minHeight: markRoom.map { _ in StyleBuilder.paddingAndBorderBands(style).v })
            }
        }
        // ── Wave-39 lane A2 REPLACED-ELEMENT mount branch (the ONLY renderer
        // entry for image content). Structurally the twin of the widget branch
        // above and placed immediately after it for the same reason: a
        // replaced element's CONTENT replaces the text/children path, so it
        // must claim the leaf before that path runs. Ordering between the two
        // is not load-bearing — the widget lane owns `input`, this one owns
        // img/embed/object/video, and the two tag sets are disjoint by
        // construction (ReplacedImageContent.replacedTags).
        //
        // NOT gated on wptCaptureMode, unlike the widget branch: a
        // `meta.attrs.src` is production wire (schema/spec/04), not a capture
        // affordance, and a real SDUI host pointing DocumentImageRegistry at
        // its own asset directory should paint images too. The dark-stage 327
        // pairs carry no `meta.attrs.src`, so `isCandidate` is false for every
        // one of them and their view tree is untouched.
        //
        // A DECLINED source falls through to the branches below — byte-for-byte
        // the behaviour this component had before the channel existed. That is
        // why `resolve` is called in the condition rather than inside the body:
        // an undelivered asset must look like an undelivered asset, never like
        // a renderer bug.
        else if ReplacedImageContent.isCandidate(component),
                let decodedImage = DocumentImageRegistry.shared.picture(of: component, resolvedProperties) {
            ReplacedImageView(
                decoded: decodedImage,
                // The two axes' definiteness comes from the SAME style the
                // sizing chain consumed, so the content can never disagree
                // with the box about which axis was declared.
                mode: ReplacedBoxSizing.mode(
                    widthDefinite: ReplacedBoxSizing.isDefinite(style.size.width),
                    heightDefinite: ReplacedBoxSizing.isDefinite(style.size.height),
                    aspectRatio: decodedImage.aspectRatio),
                fit: ReplacedImageContent.fit(of: resolvedProperties),
                alignment: ReplacedImageContent.position(of: resolvedProperties),
                offsets: ObjectOffset.of(resolvedProperties),
                // Wave-42 W6 — CSS 2.1 §10.4 min/max resolution for the
                // both-axes-auto row, off the SAME finished style the sizing
                // chain clamps the box with (boxSizing already effective —
                // the fold above this branch), so box and content agree.
                // Identity when the wire declares no min/max bounds.
                resolved: ReplacedImageContent.constrainedAutoContentSize(
                    style: style,
                    intrinsicWidthPx: decodedImage.intrinsicWidthPx,
                    intrinsicHeightPx: decodedImage.intrinsicHeightPx,
                    aspectRatio: decodedImage.aspectRatio),
                interpolation: ObjectViewBox.interpolation(resolvedProperties),
                alt: component.meta?.attrs?.alt ?? component.text
            )
        }
        // Wave 57 (L4 U5) — a ruby box, or a block holding only one, is ONE line.
        else if let ruby = RubyPairs.resolve(component, effective: resolvedProperties) {
            rubyLine(ruby, style: style)
        }
        // The placeholder only appears when the component has NO
        // children at all — a parent whose children are ALL absolutely
        // positioned still renders empty in-flow content (web parity:
        // ComponentRenderer.tsx keys the placeholder on
        // `children.length`), while its boxes arrive via the overlay.
        else if component.children?.isEmpty == false {
            // Bug 1 mixed-content fix — see
            // testing/titan/investigations/swarm-002/css-text-decor__text-decoration-decorating-box-thickness-001.json
            //
            // When the parent carries text AND children, render the text
            // as a leading sibling so the parent's text-decoration / color
            // / font has a glyph stream to attach to. SwiftUI's Text
            // inherits no styling so we route through PlaceholderLabel to
            // pick up the parent's TextConfig (font, color, line-height,
            // text-indent) exactly the way the leaf-text branch below does.
            // Without this fix, components shaped like
            // <div>abc <span>x</span> def</div> only rendered the child's
            // "x" — the parent's underline had nothing to draw under.
            // Known limitation: leading-only; full inline-flow ordering
            // would need an interleaved inlineRuns IR shape.
            // (v2 rename: the wire field is `text`, formerly `_text`.)
            // ── Wave-44 lane U2: REAL inline flow for `meta.runs` ───────
            // (wave-45 X1: gate widened to Compose parity — see the fold's
            // banner for the ring and the corpus simulation proof.)
            // When every referenced child is a plain inline text member
            // (or an admitted glyphless EMPTY member), the container's
            // inline content is ONE paragraph (CSS 2.1 §9.4.2 — one inline
            // formatting context), so the fold below hands ONE folded
            // string to the exact leaf-text machinery (greedy pre-break +
            // pinned line boxes) instead of stacking each run as its own
            // label. nil — hence the wave-32 stacked path below,
            // byte-for-byte — for every unsupported shape (glyph atoms,
            // block members, styled spans, out-of-flow siblings…), each
            // refusal logged in InlineRunFlow.
            let inlineFlow = interleaveRuns
                ? usedFold(style: style, hostIsRow: hostIsRow)
                : nil
            // ── Wave-32 lane R: the ordered inline content ──────────────
            // `meta.runs` says where this component's own text sits RELATIVE
            // to its children (spec 03 §4.1) — the shape the single `text`
            // string cannot express, and the one the CSS2 static-position
            // family is decided by. When a plan resolves it is
            // AUTHORITATIVE: the leading label below is suppressed (its
            // string is the concatenation the runs were split FROM, so
            // painting both would double the glyphs) and each run is emitted
            // at its slot in the child walk instead. nil — hence completely
            // inert — for every component without the key, for every
            // non-plain container (see the `interleaveRuns` doc), and for a
            // list the fold cannot express (InlineRunPlan.resolve's proof).
            // Wave 44 (lane U2): the engaged inline FLOW wins over the
            // stacked plan — computing both would be dead work, and the
            // flow consumes every child the plan would interleave.
            let runPlan = (interleaveRuns && inlineFlow == nil)
                ? InlineRunPlan.resolve(component.meta?.runs,
                                        children: FlexboxApplier.sorted(inFlowChildren))
                    // Wave 57 (L9 U7): the space between two blocks makes no line.
                    .map { TextAmongBlocks.withoutBlockGaps(
                        $0, children: FlexboxApplier.sorted(inFlowChildren),
                        properties: resolvedProperties) }
                : nil
            // Wave 44 (lane U2) — the engaged fold renders HERE, as the
            // container's single paragraph, through the SAME label the
            // leading-text branch uses: same currentColor bottom-out,
            // same TextConfig, same greedy pre-break at the content-box
            // wrap width, same parent decoration wire. The children the
            // fold consumed are dropped from the child walk below (the
            // `children` binding), so no glyph paints twice.
            if let flow = inlineFlow {
                // X1: an admitted EMPTY member's strut/border ink is a
                // stated loss (the fold's banner) — leave the breadcrumb
                // the Compose seam leaves, once per host per process.
                let _ = flow.droppedEmptyMembers > 0
                    ? PropertyTracker.logOnce(
                        key: "inline-run-flow:dropped-empty:\(component.id)",
                        message: "meta.runs fold dropped "
                            + "\(flow.droppedEmptyMembers) empty member(s) — "
                            + "component \(component.id)")
                    : false
                // Wave 47 (lane Z6): a styled member's border box is the
                // span ring's STATED LOSS (InlineSpanRing's banner — a
                // character-style ring cannot paint a box) — named per
                // host so a capture can be audited from the log alone.
                let spanLosses = flow.spans.flatMap { $0.statedLossTypes }
                let _ = spanLosses.isEmpty
                    ? false
                    : PropertyTracker.logOnce(
                        key: "inline-span:stated-loss:\(component.id)",
                        message: "styled-span fold STATED LOSS: "
                            + spanLosses.joined(separator: ";")
                            + " — component \(component.id)")
                // X1: the paragraph's TextConfig — the host's, with an
                // ADOPTED member `hyphens` injected (the fold only adopts
                // when the host declared none, so this never overrides a
                // host declaration; behavior-neutral for `manual`, the
                // css-text-3 §5.3 initial the label already assumes).
                let foldTextConfig: TextConfig = {
                    var cfg = style.text
                    if let adopted = flow.adoptedHyphensMode {
                        cfg.hyphensMode = adopted
                    }
                    // Wave 60: the fold wrote the letters (MemberCase).
                    if flow.cased { cfg.textCase = nil }
                    // Wave 58 (L27): `last` may stand on the member that ends the text.
                    if component.meta?.runs?.last?.child != nil {
                        cfg.hanging = HangingPunctuation.extract(
                            host: resolvedProperties, lastMember: component.children?.last)
                    }
                    return cfg
                }()
                PlaceholderLabel(
                    // The name is dead weight here — `rawText` wins in
                    // the label's visibleText resolution — but keeps the
                    // component identifiable in view debugging.
                    name: component.name,
                    // The folded paragraph: parent runs and member text
                    // interleaved exactly as the wire orders them.
                    rawText: flow.text,
                    // Same ink chain as the leading-text site: declared
                    // color, else the WPT/stage currentColor bottom-out.
                    color: style.text.color
                        ?? (currentColorBottomsOut
                                ? WPTCanvas.captureTextInk(
                                    wptCaptureMode: wptCaptureMode,
                                    defaultInk: InheritedText.defaultTextColor)
                                : nil),
                    textConfig: foldTextConfig,
                    backgroundColor: style.backgroundColor,
                    clipTextGradient: nil,
                    // text-align has room to act only in an explicit-width
                    // box (the leading-text site's exact gate).
                    fillWidth: style.size.width != nil,
                    // Composed-mode line-box pin + padding-0 (Round 4).
                    wptCaptureMode: wptCaptureMode,
                    // The content-box wrap width — the fold's whole point:
                    // the paragraph breaks greedily where Chromium breaks
                    // it, members included (GreedyLineBreaker).
                    wrapWidth: textWrapWidth(style: style),
                    // The container's computed content language (`meta.
                    // lang`) — the hyphens:auto dictionary gate. X1: an
                    // ADOPTED `auto` is safe with this lang because the
                    // fold's lang-divergence gate only adopts a member
                    // `auto` whose language equals the paragraph's
                    // (css-text-3 §5.3 language-appropriate resource).
                    lang: component.meta?.lang,
                    // The container's own decoration wire propagates over
                    // its whole inline content (css-text-decor-3 §2.1) —
                    // exactly the paragraph this label paints. Members
                    // with their OWN wire refused the fold upstream.
                    decorations: DecorationWire.decorationLines(
                        from: component.meta?.decorations, text: component.text),
                    // Wave 47 (lane Z6) — the STYLED-SPAN ring: the
                    // fold's member ranges over `rawText`, rendered as a
                    // per-segment Text concatenation inside the label
                    // (the ranges must be mapped through the label's own
                    // string surgery, so the split happens in there).
                    // nil for every span-less fold keeps the label
                    // byte-identical to wave 45.
                    inlineSpans: flow.spans.isEmpty ? nil : flow.spans,
                    // Wave 57 (lane L3) — the members' own underlines.
                    memberDecorations: flow.lines,
                    memberBoxes: flow.boxes,
                    lineAtoms: flow.items,
                    atomView: { AnyView(atomView($0.component, inherited: $0.inherited, style: style, width: $0.box.width)) },
                    // Wave 57 (lane L3) — the lines of the boxes around this one.
                    receivedDecorations: receivedDecorations + DecorationPropagation.uaLine(component),
                    // Wave 52 (lane L9, F4) — the drawn-marker clamp the pre-break
                    // bakes; nil for no clamp / a suppressed marker / bare max-lines.
                    blockEllipsisClamp: GreedyLineBreaker.drawnClamp(
                        limit: style.text.lineClampLimit, properties: component.properties),
                    // Wave 53 (lane L2, D3) — horizontal-only soft-hyphen clause
                    // (the fold itself already refuses vertical hosts).
                    horizontalWritingMode: WritingModeExtractor.extract(from: resolvedProperties)?.isVertical != true
                ).indentingFirstLine().ellipsised(component.properties).answering(reportHere).besideFloats(bandHere, columns: multicolLine(style: style))
            }
            if let t = component.text, !t.isEmpty, runPlan == nil,
               // Wave 44 (lane U2): the engaged flow already carries the
               // parent's runs text inside the paragraph — the leading
               // label would double those glyphs (same suppression
               // contract as runPlan, one binding over).
               inlineFlow == nil {
                PlaceholderLabel(
                    name: t,
                    // Wave-5 gate follow-up — same currentColor
                    // bottom-out as the leaf label below: web resolves
                    // the leading-text run's currentColor to the
                    // harness body's #eee when no ancestor declares
                    // color (stage contract), so the honest fallback is
                    // the opaque default text color, not the pick.
                    // corpus-v4.1 ink sub-boundary: in WPT capture the
                    // inherit chain ends at the ref injection's
                    // `:where(body) { color:#000 }` instead, so the
                    // bottom-out routes through captureTextInk — spec
                    // BLACK in WPT mode, the near-white stage default
                    // verbatim everywhere else (327 baselines).
                    color: style.text.color
                        ?? (currentColorBottomsOut
                                ? WPTCanvas.captureTextInk(
                                    wptCaptureMode: wptCaptureMode,
                                    defaultInk: InheritedText.defaultTextColor)
                                : nil),
                    textConfig: style.text,
                    backgroundColor: style.backgroundColor,
                    clipTextGradient: nil,
                    // text-align only has room to act when the box is
                    // wider than the glyph run — i.e. when the IR set an
                    // explicit width (see fillWidth doc on the label).
                    fillWidth: style.size.width != nil,
                    // Thread the parent renderer's resolved WPT flag so the
                    // composed-mode line-box pin + padding-0 fire (Round 4).
                    wptCaptureMode: wptCaptureMode,
                    // Lane IOS-TEXT fix 1 — the content-box wrap width for
                    // the greedy pre-break (leading text wraps exactly like
                    // leaf text: same box, same containing block).
                    wrapWidth: textWrapWidth(style: style),
                    // Wave 40 (lane T2) — the component's COMPUTED content
                    // language (`meta.lang`); see the leaf site below.
                    lang: component.meta?.lang,
                    // Wave 22 (lane DECOR): this run renders the COMPONENT's
                    // own text, so it owns the component's
                    // `meta.decorations` list too — the mixed-content
                    // sibling of the leaf site below. Nil for every
                    // non-collapsed component.
                    decorations: DecorationWire.decorationLines(
                        from: component.meta?.decorations, text: component.text),
                    // Wave 58 — the bold / slanted words of the sentence.
                    inlineSpans: PhraseStyles.spans(component.meta?.textStyles, text: component.text,
                                                    weight: style.text.fontWeightNumeric),
                    // Wave 57 (lane L3) — the lines of the boxes around this one.
                    receivedDecorations: receivedDecorations + DecorationPropagation.uaLine(component),
                    // Wave 52 (lane L9, F4) — the drawn-marker clamp the pre-break
                    // bakes; nil for no clamp / a suppressed marker / bare max-lines.
                    blockEllipsisClamp: GreedyLineBreaker.drawnClamp(
                        limit: style.text.lineClampLimit, properties: component.properties),
                    // Wave 53 (lane L2, D3) — horizontal-only soft-hyphen clause.
                    horizontalWritingMode: WritingModeExtractor.extract(from: resolvedProperties)?.isVertical != true
                )
            }
            // Phase 7 step 2: sort children by CSS `order` BEFORE rendering.
            // SwiftUI has no runtime analogue, so the reordering happens
            // at build time. When no child carries Order, this is a no-op.
            // Wave 3: in-flow children only — absolute/fixed boxes render
            // via the styledContent overlay (see absoluteOverlay).
            // Wave 44 (lane U2): an engaged inline flow CONSUMED every
            // child into the paragraph label above (the fold's all-claimed
            // gate proves there are no others), so the child walk empties —
            // rendering them again would double every member's glyphs.
            let children = inlineFlow == nil ? FlexboxApplier.sorted(inFlowChildren) : []
            // Parent aggregate for flex-child decoration. Nil fallback
            // keeps us on the legacy-layout path when Phase 7 has not
            // touched this component.
            let parentAgg = style.layout7
            // Grid stretch map (fidelity wave 1): nil for non-grid
            // parents. Every child gets the env value SET explicitly —
            // including nil — so a grandparent's injection can never
            // leak past its own children.
            let gridStretch = gridStretch(style: style)
            // Inheritable text declarations for the children — computed
            // from the MERGED, variable-RESOLVED list so grandparents'
            // values ride through parents that don't redeclare them
            // (transitive cascade) and children inherit COMPUTED values
            // (css-cascade-4 §7.3 — a var()-valued font-size flows down
            // as the resolved pixels, keeping chained em bases honest).
            let childInherited = InheritedText.inheritable(from: resolvedProperties)
            // Wave 57 (lane L3) — the lines the children draw, taken once for all.
            let childDecorations = DecorationPropagation.handedDown(
                component, properties: resolvedProperties, received: receivedDecorations)
            // Fidelity wave 2 — flex parents route through CSSFlexLayout
            // (single-line) which consumes per-child ItemPlacement.flex
            // claims. FlowLayout (wrap) keeps the legacy FlexChildModifier.
            let isWrapFlex = parentAgg?.flexWrap == .wrap
                || parentAgg?.flexWrap == .wrapReverse
            let isCSSFlex = parentAgg?.display == .flex && !isWrapFlex
            // Wave 24 (lane GAPS-I, css-gaps-1): does THIS container
            // paint gap decorations? Computed once for the whole child
            // loop; false for every component in the committed corpus
            // (no fixture carries a *-rule-* property that resolves to
            // ink), so the per-child anchor below attaches nowhere and
            // the baseline view tree is byte-identical.
            let gapDecorActive = gapDecorationsConfig?.isActive == true
            // Column flex? Decides which axis counts as "cross" for the
            // stretch checks below.
            let isColumn = parentAgg?.flexDirection == .column
                || parentAgg?.flexDirection == .columnReverse
            // Definite cross-axis CONTENT size of this flex container —
            // needed to stretch auto-cross-size children with painted
            // backgrounds (css-flexbox-1 §8.3 / css-align-3 §9). Like the
            // wave-1 grid fix, an outer .frame can't reach the child's
            // paint chain, so the value is injected via the environment
            // and folded into the child's own SizeConfig.
            let flexLineCross: CGFloat? = isCSSFlex
                ? flexContentSize(style: style, vertical: !isColumn)
                : nil
            // Static §9.7 main sizes for paint-chain injection (nil when
            // any input is dynamic — Layout still positions correctly).
            let flexMainSizes: [CGFloat?]? = isCSSFlex
                ? flexMainPlan(style: style, children: children, column: isColumn)
                : nil
            // Wave 25 (lane ISTRETCH, CAL-RC5) — the WRAP path's twin of
            // `flexStretch`: FlowLayout only PROPOSES its line cross to a
            // stretch item and an IR child ignores proposals, so the
            // forced cross size is injected into the child's own
            // SizeConfig here (see flexWrapStretchPlan). Nil — hence
            // completely inert — for every container whose lines have no
            // leftover cross space to hand out, which is all of the
            // committed corpus.
            let flexWrapStretch: [Int: CGFloat]? = isWrapFlex
                ? flexWrapStretchPlan(style: style, children: children,
                                      column: isColumn)
                : nil
            // Wave 48 (lane W7) — the wrap path's MAIN-size fold: a
            // statically-resolved `flex-basis` (px, or percent of a
            // definite container main) must reach the item's own paint
            // chain, because FlowLayout only PROPOSES the basis size and
            // an IR child ignores proposals (flex-gap-decorations-025:
            // 100%-basis items placed on their own lines but painting at
            // intrinsic 0pt). Nil for every container without such a
            // basis claim — the whole committed corpus.
            let flexWrapMain: [Int: CGFloat]? = isWrapFlex
                ? (solvedWrapRow(style: style, children: children, column: isColumn)
                    ?? flexWrapMainPlan(style: style, children: children,
                                    column: isColumn)
                    // Wave 56 (L15 U6) — a single-line `column wrap` container
                    // in WPT capture: items fill its width where the wire
                    // proves it (the plan above is nil for every column).
                    ?? (wptCaptureMode && parentAgg?.flexDirection == .column
                            && style.size.height == nil && component.text?.isEmpty != false
                        ? flexContentSize(style: style, vertical: false).flatMap {
                            ColumnWrapFillWidth.plan(containerWidth: $0, items: children,
                                                     alignItems: parentAgg?.alignItems)
                        }
                        : nil))
                : nil
            // Fidelity wave 3 — containing-block publication
            // (css-sizing-3 §5.1): children resolve percent widths
            // against THIS box's content width. Definite only when our
            // own width is statically known (flexContentSize subtracts
            // the padding band + painted borders); nil resets the
            // channel for fit-content parents so a grandparent's basis
            // never leaks past its own children.
            let childCB: CGFloat? = flexContentSize(style: style, vertical: false)
            // Wave 9 — the HEIGHT twin (CSS 2.1 §10.5): in-flow children
            // resolve percent heights against this box's CONTENT-box
            // height when it is statically definite; nil (indefinite —
            // auto-height parents, the root ScrollView) keeps the
            // percent-height skip. Same publication + reset discipline
            // as the width channel above.
            let childCBH: CGFloat? = flexContentSize(style: style, vertical: true)
            // Lane IOS-COLLAPSE (CSS 2.1 §8.3.1) — the block container's
            // margin-collapse plan: one used-(top,bottom) override per
            // child of THIS ForEach (containerPlan derives them from the
            // identical sorted in-flow array, so indices line up by
            // construction). Nil for non-block/ineligible containers —
            // children then keep their declared margins untouched.
            // Lane UAM (BD-RC3): same UA-default fold as the hoist-band
            // call in styledContent — the two MUST pass the identical flag
            // or the bands and the per-child overrides would disagree.
            // Wave 42 (lane W5) — the active §9.5.2 clearance plan for
            // THIS child loop (computed, not the @Environment read — the
            // scope root's own children consume it in this same body).
            let clearancePlan = clearanceScopePlan
            let collapsePlan = (clearancePlan?.scopeIds.contains(component.id) == true)
                // A clearance-covered container SUPPRESSES its §8.3.1
                // plan: the clearance plan owns every absorbed/overridden
                // margin in its scope, and both emulations moving the
                // same margins would double the spacing (the T4 wrapper's
                // 16px hoist band — FloatClearance.kt's twin contract).
                ? nil
                : MarginCollapse.containerPlan(component: component,
                                               style: style,
                                               uaBlockMargins: wptCaptureMode,
                                               // Same answer as the hoist-band
                                               // call in styledContent.
                                               verticalFlow: verticalBlockFlowZ2() != nil,
                                               above: blockEdgesAbove)
            // Wave-9 regression fix — the USED column-gap feeding the
            // multicol fill basis (css-multicol-1 §3 via MulticolMath in
            // wptChildFillWidth). Factored into multicolUsedGapPx (lane
            // ios-multichild-multicol) because the greedy distribution
            // container in flowContainer needs the IDENTICAL used gap —
            // one resolver, three consumers (fill basis, fragment plan,
            // distribution slots) that agree by construction.
            let multicolFillGap: CGFloat = multicolUsedGapPx(style: style)
            // Lane ios-multichild-multicol — css-multicol-1 §2: when THIS
            // container distributes its children across column boxes
            // (flowContainer's MulticolGreedyLayout branch), each child's
            // containing block is the COLUMN box, so the width channel
            // must publish the §3 USED column width, not the container's
            // content width — the same override multicolFragmentRow
            // applies for the single-child fragment clones. Nil when the
            // container does not distribute (single child / non-multicol)
            // or its own width is indefinite (no invented geometry).
            let multicolColumnCB: CGFloat? = {
                // Only the distribution branch re-parents to column boxes.
                // Wave 57 (L7 U2): or a strip, whose blocks sit in columns too.
                // Wave 59 (L2 U2): or the rows of a grid do.
                let inColumns = multicolDistributes(style: style) || multicolRunStrip != nil
                    || multicolGridRows != nil
                guard inColumns, let cb = childCB,
                      // The same §3 fit the layout itself computes — same
                      // inputs (content width, config, used gap), so the
                      // published basis matches the laid-out column width.
                      let used = MulticolMath.usedColumns(
                        availableWidthPx: Double(cb),
                        requestedCount: style.columns?.count,
                        requestedWidthPx: style.columns?.widthPx,
                        gapPx: Double(multicolFillGap))
                else { return nil }
                // The used per-column inline size in px.
                return CGFloat(used.widthPx)
            }()
            // Wave 59 (L2 U2): the cell of a grid of equal tracks.
            let gridCellCB: CGFloat? = wptCaptureMode && style.layout7?.display == .grid
                && style.size.width != nil
                ? GridCellBasis.width(
                    tracks: style.layout7?.gridTemplateColumns, contentWidth: childCB,
                    gapPx: GapApplier.resolve(style.spacing.gap, context: style.spacing.context).column,
                    items: inFlowChildren)
                : nil
            // Wave 43 (lane V4) — the HTML ordinal plan for this container's
            // items, computed ONCE per parent because an item's ordinal
            // depends on its SIBLINGS: `<ol start>` sets the base and
            // `<li value>` resets the running counter (HTML §4.4.5/§4.4.8),
            // neither of which the raw ForEach index below can see —
            // counter-list-item painted "1. 2. 3." where Chromium paints
            // "30. 31. 32." (ios-ref 0.761, wave42-final). Index-aligned
            // with `children` (the SAME sorted array the loop walks); nil
            // for non-list parents via the uaDefault gate, so every other
            // container keeps the exact pre-wave-43 index math.
            // Wave 44 (lane U5) closed the wave-43 WIRE GAP: the producer
            // now forwards `<ol reversed>` (extract-fixture.mjs
            // LIST_BOOLEAN_ATTR_KEYS, presence-`true` per HTML §4.4.5's
            // boolean-attribute rule) and the strict reader admits it
            // (IRWireV2Reader attrKeys / IRAttrs.reversed), so the
            // css-lists-3 §4.4.2 countdown wave 43 implemented and
            // unit-tested finally receives its input — absent attr decodes
            // nil, `== true` keeps every unreversed list on the exact
            // pre-wave-44 up-count. MEASURED: wave43-final css-lists/
            // counter-list-item.html's "Reversed ordered lists" column
            // repeated the forward numbering (ios-ref 0.754, FAIL).
            let listOrdinals: [Int]? =
                ListMarkerResolver.uaDefault(sourceTag: component.meta?.sourceTag) == nil
                    ? nil
                    : ListOrdinal.ordinals(startAttr: component.meta?.attrs?.start,
                                           reversed: component.meta?.attrs?.reversed == true,
                                           children: children)
            let columnFills = HuggedColumn.aligns(component, resolved: resolvedProperties, style: style, capture: wptCaptureMode)
            let levels = stickyLevels(children)
            let copies = copiesInStack == nil || levels == nil ? nil : stickyCopies(children)
            ForEach(Array(children.enumerated()), id: \.offset) { index, child in
                // Wave-32 lane R: the anonymous inline runs that precede THIS
                // child, emitted immediately before it so the wire's document
                // order survives into the stack. Empty (hence no extra
                // subview at all) for every index the plan does not name, and
                // for every container that did not ask to interleave — so the
                // view tree outside the ~1,138-component `_runs` population is
                // untouched. Routed through PlaceholderLabel, exactly like the
                // leading-text site above, so a run picks up the parent's
                // TextConfig (font, colour, line-height) rather than SwiftUI's
                // inherited-nothing default.
                ForEach(Array((runPlan?.before[index] ?? []).enumerated()), id: \.offset) { place, runText in
                    inlineRunLabel(runText, style: style, isFirst: place == 0 && beginsBlock(children[..<index], runPlan))
                }
                // Build the child's aggregate once so FlexChildModifier
                // (legacy wrap path) and the stretch env computation can
                // read align-self / flex-basis / flex-grow without
                // re-parsing. This is a duplicated pass over the child's
                // property list, but it's cheap (string-compare loop).
                // (The CSSFlexLayout inputs themselves now ride the v2
                // ItemPlacement layout value attached by ComponentHost —
                // extracted from the same properties, so identical.)
                let childAgg: LayoutAggregate? = {
                    guard parentAgg?.display == .flex else { return nil }
                    var a = LayoutAggregate()
                    FlexboxExtractor.extract(from: child.properties, into: &a)
                    return a.touched ? a : nil
                }()
                // Fidelity wave 2 — crossAuto mirrors css-flexbox-1
                // §8.3's stretch precondition: no explicit cross-axis
                // size in the IR (used by the stretch env injection).
                let crossAuto = !child.properties.contains {
                    isColumn ? ($0.type == "Width" || $0.type == "InlineSize")
                             : ($0.type == "Height" || $0.type == "BlockSize")
                }
                // Stretch injection value: only when this child's resolved
                // alignment is stretch AND its cross size is auto AND the
                // container's cross content size is definite.
                let flexStretch: CGFloat? = {
                    guard isCSSFlex, crossAuto,
                          // Wave 59 (L8 U2): an auto margin across the line wins (§8.3).
                          FlexAutoMargins.ends(FlexAutoMargins.sides(child.properties),
                                               horizontal: isColumn, flipped: false).count == 0,
                          CSSFlexMath.resolvedAlign(self: childAgg?.alignSelf,
                                                    items: parentAgg?.alignItems) == .stretch
                    else { return nil }
                    return flexLineCross.map { max(0, $0 + (wptCaptureMode ? FlexAutoMargins.bleed(child.properties, horizontal: isColumn) : 0)) }
                }()
                // Wave 60: an item whose line or row has no height known here takes what the layout proposes.
                // Wave 61: and one whose height is a share of that (LineShare).
                let lineShare: LineShare? = {
                    guard wptCaptureMode, !isCSSFlex, !isWrapFlex else { return nil }
                    if let gridStretch { return gridStretch.rows[index] == nil ? LineShare.of(child, isItem: true) : nil }
                    return LineShare.isAlone(child, in: component, style, inFlow: inFlowChildren.count) ? LineShare.of(child, isItem: false) : nil
                }()
                // The height percentages count from: the area of a grid item, else the container.
                let percentHeight: CGFloat? = wptCaptureMode && gridStretch != nil ? gridStretch?.rows[index] : childCBH
                let itemFills: Bool = {
                    if lineShare != nil { return true }
                    guard wptCaptureMode, isCSSFlex || isWrapFlex || gridStretch != nil else { return false }
                    if isCSSFlex, isColumn { return FillsLine.grows(child) }
                    let own = ItemPlacementExtractor.extract(from: child.properties)
                    let align = CSSFlexMath.resolvedAlign(self: isCSSFlex ? own.flex.alignSelf : own.grid.alignSelf,
                                                          items: parentAgg?.alignItems)
                    if isCSSFlex { return flexStretch == nil && FillsLine.can(child, align: align) }
                    // The lines of a wrapping row share out the height of their box (css-flexbox-1 §9.4 step 8).
                    if isWrapFlex {
                        let line = CSSFlexMath.resolvedAlign(self: own.flex.alignSelf, items: parentAgg?.alignItems)
                        return !isColumn && flexWrapStretch?[index] == nil && FillsLine.can(child, align: line)
                    }
                    return gridStretch != nil && gridStretch?.heights[index] == nil && FillsLine.can(child, align: align)
                }()
                // Bug 2 list-marker — when the parent's source tag is an
                // ordered/unordered list and this child is an <li>,
                // prepend a marker. SwiftUI has no ::marker pseudo, so we
                // emit it inline via an HStack with a leading Text.
                //
                // Wave 24 (lane LF, B-RC3 parts 1+2): the marker is no
                // longer hard-coded to "1." for <ol> / a bullet for <ul>.
                // The tag supplies only the UA default (HTML §15.3.7); the
                // ITEM's own list-style-* declarations — which is where the
                // live wire puts them (tools/titan/runs/wave23-final/
                // sections/css-lists/per-test-ir/wpt__css-lists__change-
                // list-style-type-001.json carries ListStyleType square /
                // none / upper-roman / decimal on each <li> and
                // ListStylePosition INSIDE on the <ul>) — override it,
                // inheritance-aware: `childInherited` is this container's
                // already-merged inheritable set (list-style-* are
                // "Inherited: yes", css-lists-3 §3.1), so a declaration
                // made on an ancestor reaches the item too. ListMarkerText
                // then owns the full css-counter-styles-3 §6 table.
                //
                // Wave 28 (lane MC): the resolved `position` now CHANGES
                // the placement instead of only being carried. An
                // `inside` marker on an item with no in-flow text paints
                // INSIDE the item's box, through an overlay that cannot
                // move or resize it — css-lists-3 §3.5 makes it the item's
                // first inline box. Everything else keeps the HStack.
                //
                // Wave 52 (lane L6, T5): an `outside` marker now HANGS in
                // the item's margin area (css-lists-3 §3.5) through
                // ListMarkerOutsideHangLayout — see markerPlacement.
                //
                // STILL DEFERRED — an `inside` marker on an item that DOES
                // have text still displaces that item's box, and the gap
                // is ListMarkerSuffixGap's stand-in (wave 55: 0 after a
                // U+3001 suffix, else ListMarkerRow.gapPt) rather than the
                // UA's per-counter-style marker padding.
                // (v2 rename: the tag hint lives at meta.sourceTag.)
                let parentTag = (component.meta?.sourceTag ?? "").lowercased()
                // Wave-52 closing gate: an `<li>` whose OWN authored
                // `display` is not list-item generates no marker
                // (css-lists-3 §3.1 — ListItemMarkerGate
                // .displayTakesMarkerAway; css-lists/
                // counter-reset-reversed-nested painted a stray `1.`).
                let isListItem = (child.meta?.sourceTag ?? "").lowercased() == "li"
                    && !ListItemMarkerGate.displayTakesMarkerAway(child.properties)
                // "" whenever no marker box exists: not a list item, not a
                // list container, or `list-style-type: none` (css-lists-3
                // §3.1 — the item then has NO marker at all, so its content
                // must start at its own content edge; the pre-wave-24 code
                // still reserved a Text + 4pt spacing for those rows).
                //
                // Wave 28 (lane MC): the config is resolved ONCE, outside
                // the string closure. It used to be computed inside it and
                // thrown away — and skipped entirely on the baked path —
                // so `list-style-position` was unreachable for exactly the
                // items that carry a baked marker, which is every item in
                // the counter-styles corpus. `rendersInsideOverlay` needs
                // it. Nil only when the parent is not a list container.
                let markerConfig = ListMarkerResolver.resolve(
                    parentTag: parentTag,
                    parentProperties: childInherited,
                    childProperties: child.properties)
                let markerText: String = {
                    // Wave 27 (lane CBAKE): a BAKED marker wins outright.
                    // `meta.markerText` is the extractor's full
                    // css-counter-styles-3 §6 resolution — the counter style
                    // AND the `<ol start>` ordinal, neither of which
                    // ListMarkerResolver can see — so re-deriving it here
                    // could only be worse. Absent ⇒ the local table below.
                    // (Deliberately NOT gated on `isListItem`: a producer
                    // may bake a marker onto an untagged child, and wave 27
                    // honours it. Unchanged.)
                    if let baked = child.meta?.markerText { return baked }
                    // Wave 60: a picture stands also where the type is `none` (css-lists-3 §3.3).
                    if wptCaptureMode, isListItem, markerConfig != nil,
                       ListMarkerPicture.plan(child, list: childInherited, position: .outside) != nil { return "\u{2022}" }
                    guard isListItem, let cfg = markerConfig else { return "" }
                    // Wave 43 (lane V4): the marker numbers from the HTML
                    // ordinal plan (`<ol start>`/`<li value>` aware), not
                    // the raw loop index — see the listOrdinals hoist.
                    return ListMarkerText.marker(
                        index: ListOrdinal.markerIndex(listOrdinals, index),
                        config: cfg)
                }()
                let isMarkerRow = !markerText.isEmpty
                // Wave 59: only a marker that stands beside its item takes width from it.
                let markerTakesWidth = isMarkerRow && ListMarkerRow.takesWidth(
                    position: markerConfig?.position, type: markerConfig?.type ?? .disc,
                    marker: markerText, item: child, listProperties: childInherited, mayStick: maySlide(child))
                // Wave 56 (L17): a column spanner is as wide as the container.
                let spansColumns = wptCaptureMode && MulticolCaptureBox.spansColumns(
                    child, columns: style.columns, properties: resolvedProperties)
                // Wave 28 (lane MC): which of the two placements this
                // marker takes. See ListMarkerRow.rendersInsideOverlay for
                // the measured column table and why both gates matter.
                // Computed ONCE — it drives both the placement choice and,
                // in the row placement, the cross-axis alignment.
                let markerExposesBaseline =
                    ListMarkerRow.itemExposesTextBaseline(child)
                // Wave 52 (lane L6, T7 native half): an EMPTY item (no text,
                // children, generated content or declared block size —
                // ListMarkerEmptyItem.isEmpty) takes the HStack, where its
                // inside marker sizes the item's one line box (css-lists-3
                // §3.5, CSS 2.1 §10.6.3); the zero-size overlay collapsed the
                // post-F-E cssom rows onto one (probed).
                let markerInsideOverlay = ListMarkerEmptyItem.rendersInsideOverlay(
                    position: markerConfig?.position, item: child)
                // Wave 52 (lane L6, T5) — the third placement: an `outside`
                // marker hangs in the margin area instead of leading the
                // HStack. Disjoint with the overlay by construction (that
                // one is `inside`-only); nil position keeps the HStack.
                let markerHangsOutside = ListMarkerRow.hangsOutside(
                    position: markerConfig?.position)
                // Wave 10 — the fragmentation contract (css-break-3 §4):
                // a multicol container's single in-flow child whose
                // block-size C exceeds the column block-size H breaks
                // into per-column fragments. The DECISION + geometry are
                // pure (ColumnsApplier.fragmentPlan: the §2 multicol
                // gate, the horizontal-tb bail, the §3 used columns via
                // the SAME childCB/childCBH/multicolFillGap inputs the
                // wave-9 fill basis reads, and the C > H overflow test).
                // Nil = every current non-overflowing multicol fixture
                // keeps the pre-wave-10 path byte-identically.
                let fragPlan = ColumnsApplier.fragmentPlan(
                    columns: style.columns,
                    // Wave 12 — read the writing mode from the MERGED,
                    // inheritance-resolved list, not the typography
                    // aggregate: `writing-mode` is Inherited: yes
                    // (css-writing-modes-4 §3.2) so it usually sits on
                    // an ANCESTOR (now flowing in via InheritedText's
                    // "WritingMode" entry), and the aggregate is nil
                    // whenever writing-mode is the only typography
                    // signal (WritingModeApplier deliberately never
                    // flips `touched` — see its file header) — both
                    // paths silently defeated the vertical-mode bail.
                    verticalWritingMode:
                        WritingModeExtractor.extract(
                            from: resolvedProperties)?.isVertical == true,
                    // Wave-21 wiring hook (lane MULTICOL): under capture
                    // the "sole child" gate counts FLOW siblings only —
                    // a 0-height spanner sibling must not veto the
                    // balanced fragment row (always-balancing-before-
                    // column-span). Dark stage keeps the raw count.
                    // Wave 57 (L7 U2): the lines of a strip are siblings too.
                    siblingCount: multicolRunStrip?.items.count ?? (wptCaptureMode
                        ? MulticolSpannerFlow.flowCount(
                            MulticolSpannerFlow.rolesFor(children: children))
                        : children.count),
                    contentWidthPx: childCB,
                    contentHeightPx: childCBH,
                    gapPx: multicolFillGap,
                    childProperties: child.properties,
                    ctx: style.spacing.context,
                    // Wave-21: unlocks the §7.1 auto-height balanced
                    // fragmentainer (B-RC5) in capture only.
                    wptCaptureMode: wptCaptureMode,
                    // Wave-46 lane Y3: the css-break-3 §5.4 clone branch
                    // engages only for a child with no content of its own
                    // (MulticolClonePlan's re-render trick) — the shared
                    // leaf predicate, computed here because the plan sees
                    // properties only.
                    childIsLeaf: MulticolSpannerFlow.isLeafBox(child),
                    // Wave 56 (L17): the height of a child that declares
                    // none, when the IR proves it (read only under
                    // `column-fill: auto` with a definite column height).
                    childProvenInkPx: wptCaptureMode
                        ? MulticolInkExtent.undeclaredInkPx(of: child)
                        : nil,
                    // Wave 47 (lane Z2): the vertical plan's band
                    // direction — vertical-rl / sideways-rl walk the
                    // child's physical bands leftward (css-writing-modes-4
                    // §6.4). Same shared decoder as the verticalWritingMode
                    // read above, so the two flags can never disagree.
                    verticalBlockRtl: {
                        let m = WritingModeExtractor.extract(
                            from: resolvedProperties)?.mode
                        return m == .verticalRl || m == .sidewaysRl
                    }())
                // Wave 58 (L3 U1): cut by an outer edge without a plan — logged.
                let _ = MulticolNestedRows.noteCutWithoutPlan(
                    cuts: multicolNestedCuts[component.id], hasPlan: fragPlan != nil)
                // The sizes the environment below hands to the child, one typed value each: inside the modifier chain
                // these choices between optionals cost the type checker 3 seconds, and a CI machine may give up.
                let gridHeight: CGFloat? = gridStretch?.heights[index]
                let gridWidth: CGFloat? = gridStretch?.widths[index]
                // Main size of a column line, cross stretch of a row line.
                let mainSize: CGFloat? = flexMainSizes.flatMap { $0[index] }
                let lineHeight: CGFloat? = isColumn ? mainSize : flexStretch
                // Cross stretch of a column line; else the main size, else the width of the grid cell.
                let lineWidth: CGFloat? = isColumn ? flexStretch : (mainSize ?? gridWidth)
                let gridArea: CGFloat? = gridCellCB ?? gridStretch?.areas[index]
                // The width percentages count from: the column, else the grid cell, else the container.
                let percentWidth: CGFloat? = spansColumns ? childCB : (multicolColumnCB ?? gridArea ?? childCB)
                Group {
                    if let plan = fragPlan {
                        // Fragment pass — F clipped+translated clones of
                        // the child, one per column (multicolFragmentRow
                        // below documents the modifier-order argument).
                        // Wave 47 (lane Z2): a VERTICAL plan's column
                        // boxes stack vertically instead — the VStack
                        // consumer (multicolVerticalFragmentColumn).
                        // Wave 58 (L3 U1): cut by an outer column edge, the
                        // columns come in rows (MulticolNestedRows).
                        if let rows = MulticolNestedRows.rows(
                            cuts: multicolNestedCuts[component.id], plan: plan, child: child,
                            columnCount: multicolBox(style: style)?.used.count) {
                            MulticolRowWindows(rows: rows, columnWidthPx: plan.columnWidthPx,
                                               gapPx: plan.gapPx) {
                                ComponentHost(component: child)
                                    .environment(\.containingBlockWidth, plan.columnWidthPx)
                            }
                        } else if plan.vertical {
                            multicolVerticalFragmentColumn(child: child, plan: plan)
                        } else {
                            multicolFragmentRow(child: child, plan: plan)
                        }
                    } else if isMarkerRow {
                        // Wave 27 (lane NMARK, B-RC5 + B-RC6) + wave 28
                        // (lane MC). The synthesized marker box must not
                        // MOVE or RESIZE the item's principal box; the two
                        // placements and the evidence for each live in
                        // ListMarkerRow.
                        markerPlacement(child: child, markerText: markerText,
                                        insidePosition: markerConfig?.position == .inside,
                                        listProperties: childInherited,
                                        // Wave 55 (lane L5, U1-ios): the
                                        // item's resolved `direction`, the
                                        // ::marker isolate's base
                                        // (css-lists-3 §3.1.1) — own, else
                                        // this container's inherited set.
                                        itemIsRTL: ListMarkerBidi.itemIsRTL(
                                            own: child.properties,
                                            inherited: childInherited),
                                        ownsFirstLine: ListMarkerLinePlacement.ownsFirstLine(
                                            position: markerConfig?.position, item: child),
                                        insideOverlay: markerInsideOverlay,
                                        hangsOutside: markerHangsOutside,
                                        exposesBaseline: markerExposesBaseline,
                                        // Wave 30 (lane 3, fix B6) — the
                                        // resolved counter style and the
                                        // marker run's font size, the two
                                        // inputs the painted disc/circle/
                                        // square needs. `.disc` for the nil
                                        // config is the initial value of
                                        // list-style-type (css-lists-3 §3.1)
                                        // and only ever reaches a baked
                                        // marker under a non-list parent,
                                        // where the string guard in
                                        // ListMarkerSymbol.shape(for:
                                        // markerText:) declines anyway.
                                        // The font size is the CONTAINER's,
                                        // which is the same honest-scope
                                        // limitation ListMarkerTextStyle
                                        // documents for the marker's font on
                                        // BOTH natives.
                                        markerType: markerConfig?.type ?? .disc,
                                        // 16 = the browser's inherited body
                                        // default, the same bottom-out
                                        // `effectiveLineHeight(fontSizePx:)`
                                        // defaults to and the Compose twin
                                        // spells ListMarkerLineBox
                                        // .DEFAULT_FONT_SIZE_SP.
                                        markerFontSizePx: style.text.fontSize ?? 16,
                                        markerLineHeightPx: Self.effectiveLineHeight(
                                            declared: style.text.lineHeight,
                                            declaredNormal: style.text.lineHeightIsNormal,
                                            fontSizePx: style.text.fontSize ?? 16,
                                            wptCaptureMode: wptCaptureMode),
                                        isCSSFlex: isCSSFlex,
                                        childAgg: childAgg, parentAgg: parentAgg)
                    } else if isCSSFlex {
                        // CSSFlexLayout parent — the flex claims ride the
                        // ItemPlacement layout value ComponentHost
                        // attaches; the legacy frame-based child modifier
                        // would fight the Layout's placement.
                        ComponentHost(component: !wptCaptureMode ? child
                            : isColumn ? child : FlexRowContent.sized(child, mainSize))
                    } else if wptCaptureMode, flexWrapMain?[index] != nil, let pa = parentAgg, let ca = childAgg {
                        ComponentHost(component: FlexRowContent.sized(child, flexWrapMain?[index]))
                            .modifier(FlexboxApplier.childModifier(for: FlexRowContent.solved(ca), parent: pa))
                    } else if let ca = childAgg, let pa = parentAgg {
                        // FlowLayout (wrap) keeps the legacy decoration.
                        ComponentHost(component: child)
                            .modifier(FlexboxApplier.childModifier(for: ca, parent: pa))
                            .modifier(VerticalColumnBaselineDrop(drop: verticalColumnBaselineDrop))
                    } else if let drop = verticalColumnBaselineDrop {
                        // Wave 57 (L15 U9): the bottom start of a vertical rtl
                        // flex column, for an item with no layout claims.
                        ComponentHost(component: child)
                            .modifier(VerticalColumnBaselineDrop(drop: drop))
                    } else {
                        // Block/grid parents — CSSGridLayout reads the
                        // host-attached grid claims; block parents leave
                        // the placement inert.
                        ComponentHost(component: lineShare == nil ? child : LineShare.automatic(child))
                            .modifier(LineShareBox(share: lineShare, child: child))
                    }
                }
                // Wave 42 (lane W5) — floats are OUT OF FLOW (CSS 2.1
                // §9.5): a clearance-plan-marked float paints at its slot
                // but contributes zero stacked height, so following
                // in-flow siblings stack as if it were not there. The
                // modifier's inactive branch is the identity — the frozen
                // corpus keeps its exact view tree (nil plan everywhere
                // outside an active §9.5.2 scope).
                .modifier(ClearanceZeroFlow(
                    active: clearancePlan?.adjustments[child.id]?.zeroFlowHeight == true,
                    shiftRight: CGFloat(clearancePlan?.adjustments[child.id]?.shiftRightPx ?? 0)))
                // Grid + flex size injection (css-align-3 §9 stretch and
                // css-flexbox-1 §9.7 flexed main sizes) — the values are
                // ALWAYS written (nil when nothing to inject) so the
                // environment resets at every tree level. Height channel:
                // grid row stretch, row-flex cross stretch, column-flex
                // MAIN size. Width channel: column-flex cross stretch,
                // row-flex MAIN size. The fold in `body` only fires when
                // the child declared no explicit size on that axis.
                .environment(\.fillsColumn, columnFills || (wptCaptureMode && isWrapFlex && isColumn && FillsLine.across(child, parentAgg)))
                .environment(\.fillsLine, itemFills)
                .layoutValue(key: FillsLineValue.self, value: itemFills)
                .layoutValue(key: LineShareValue.self, value: lineShare)
                .environment(\.gridStretchHeight,
                             gridHeight ?? lineHeight
                                // Wrap-flex §8.4 cross stretch (row
                                // direction ⇒ the block axis, so this
                                // channel). Nil for every other parent,
                                // and the plan itself is nil unless a
                                // line actually grew.
                                ?? flexWrapStretch?[index])
                .environment(\.flexStretchWidth,
                             lineWidth
                                // Wave 48 (lane W7) — wrap-flex MAIN size
                                // (row direction ⇒ the inline axis, so
                                // this channel): the statically-resolved
                                // flex-basis fold (flexWrapMainPlan). Nil
                                // for every container without a static
                                // basis claim — the whole committed
                                // corpus — so the channel is unchanged
                                // outside flex-gap-decorations-025-class
                                // containers.
                                ?? flexWrapMain?[index])
                // Wave 9 (extending Round 4): the block-fill channel is
                // still ALWAYS written (reset discipline), but a BLOCK
                // container in WPT capture now re-publishes its own
                // content-box width for its in-flow children instead of
                // hard nil — CSS 2.1 §10.3.3's width:auto fill applies
                // at EVERY block-flow level, not just the composed
                // roots (the css-break url-background boxes are child
                // blocks). Flex/grid/inline parents and marker rows
                // still publish nil (see wptChildFillWidth's guards),
                // and the flag-off product path is nil by construction.
                // Wave 56 (L17): except a spanner's, which is the whole
                // container (css-multicol-1 §6.1) — `spansColumns`.
                .environment(\.wptBlockFlowFillWidth,
                             // Wave 56 (L16 U3): that child hugs its content.
                             // Wave 58 (L5 U2): so do the words of a vertical line.
                             verticalBlockStartCorner != nil || VerticalBoxLine.plan(component) != nil
                                // Wave 60: neither do the boxes and words of a line (BoxLine).
                                || (component.meta?.runs?.isEmpty != false && BoxLine.hugs(child))
                             ? nil : Self.wptChildFillWidth(
                                parentDisplay: InlineBlockFlow.fills(component, resolvedProperties, hasWidth: style.size.width != nil)
                                    ? .block : style.layout.display,
                                wptCaptureMode: wptCaptureMode,
                                // Wave 56 (L13 U2) — a member of the body's
                                // float row is shrink-to-fit (CSS 2.1
                                // §10.3.5), never the §10.3.3 fill.
                                isMarkerRow: markerTakesWidth || RootFloatForest.isFloatRow(component),
                                // Wave 56 (L13 U4) — the gap, not the container,
                                // for an auto-width flow-root beside a float.
                                parentContentWidth: FloatAvoidAutoBfc.fillWidth(
                                    floatAvoidShape, container: component, child: child, base: childCB),
                                // Wave-9 regression fix: multicol parents
                                // publish the §3 USED column width as the
                                // fill basis (css-multicol-1 §2 — the
                                // children's containing block is the
                                // column box), never the container width.
                                parentColumns: spansColumns ? nil : style.columns,
                                columnGapPx: multicolFillGap)
                             // Wave 56: a sized inline-block's only child.
                             ?? InlineBlockFill.width(
                                properties: component.properties,
                                hasOwnText: component.text?.isEmpty == false
                                    || component.meta?.runs?.isEmpty == false,
                                inFlowCount: inFlowChildren.count,
                                isMulticol: style.columns?.count != nil || style.columns?.widthPx != nil,
                                contentWidth: childCB, wptCaptureMode: wptCaptureMode))
                // Containing block (wave 3): always written — definite
                // content width or nil — so the channel resets at every
                // tree level (no grandparent leak). Lane
                // ios-multichild-multicol: under a DISTRIBUTING multicol
                // container the children's containing block is the COLUMN
                // box (css-multicol-1 §2), so the used column width wins
                // when the distribution branch is active (nil otherwise —
                // every non-distributing container keeps childCB).
                .environment(\.containingBlockWidth,
                             percentWidth)
                .environment(\.staticRoom, nil)
                // Wave 9 — the height basis: always written (definite
                // content height or nil), same reset discipline.
                .environment(\.containingBlockHeight, percentHeight)
                // Wave 58 (L1): the block a relative child's percentages count from.
                .environment(\.relativeInsetBasis, RelativeInsetBasis.below(
                    component, width: childCB, height: childCBH, inherited: relativeInsetBasis))
                // Wave 57 (L5 U6): the same for a parent with a `max-height`.
                .environment(\.verticalWrapLimit, VerticalWrapLimit.of(style))
                // Wave 58 (L5 U1): and the nearest scroll container's (§7.3.1).
                .environment(\.verticalScrollerLimit, VerticalLineLimit.forChildren(
                    own: VerticalWrapLimit.of(style), properties: component.properties,
                    inherited: verticalScrollerLimit))
                // Margin collapse (lane IOS-COLLAPSE, §8.3.1): the used
                // vertical margins for THIS child, or nil when no plan
                // applies. ALWAYS written so a grandparent's override
                // can never leak past its own children (same reset
                // discipline as every channel above).
                // Wave 42 (lane W5): the §9.5.2 clearance override wins
                // when this child is the scope's cleared box or an
                // absorbed chain member — the collapse plan is suppressed
                // inside the scope, so exactly one emulation ever moves a
                // given margin (clearanceOverride's kdoc).
                .environment(\.marginCollapseOverride,
                             clearanceOverride(child) ?? collapsePlan?.override(at: index)
                                // Wave 56 (lane L12, U1): no plan for this
                                // child — an EMPTY block's own two margins
                                // still collapse with each other. Nil for
                                // every other child.
                                ?? EmptyBlockMargins.override(
                                    child, parent: component,
                                    parentProperties: resolvedProperties,
                                    enabled: wptCaptureMode, taken: marginCollapseOverride))
                // Text inheritance (css-cascade-4): publish this
                // element's merged inheritable declarations for the
                // child. Always written so each level's channel is
                // exactly its parent's merged set — no accumulation
                // beyond the CSS-inherited property list.
                .environment(\.inheritedTextProperties, childInherited)
                // Wave 57 (lane L3) — css-text-decor-3 §2.1.
                .modifier(HandDownDecorations(lines: childDecorations, hadLines: !propagatedDecorations.isEmpty))
                // Wave 57 (L9 U5): lists below a list have no UA margins.
                .environment(\.insideList, insideList || UABlockEdgeContext.isList(component))
                // Custom-property scope (wave 6, css-variables-1 §2):
                // publish this element's merged VariableStore — own
                // definitions shadowing the inherited chain — so every
                // child resolves var() against exactly its slot-parent
                // chain (TK_TwoLevelShadow's mid `--accent` repaint).
                .environment(\.cssVariables, mergedVariables)
                // Wave 24 (lane GAPS-I): publish this item's resolved
                // bounds so the container's gap-decoration painter can
                // group lines and place rules. A transparent modifier
                // (anchorPreference changes neither layout nor paint),
                // and only attached at all when the container declares
                // gap decorations — see gapDecorationItemFrame.
                // Wave 52 (lane L10, M2): the anchor follows the item's
                // PAINTED box — a negative-margin child is drawn shifted
                // (MarginApplier's offset), and its gap starts there. A
                // zero shift (every other child) is the wave-24 modifier.
                .gapDecorationItemFrame(
                    index: index, active: gapDecorActive,
                    paintShift: gapDecorActive
                        ? GapDecorationsPainter.paintShift(
                            ItemPlacementExtractor.extract(from: child.properties).flex)
                        : .zero)
                // Wave 63: last, for a `zIndex` under another modifier may get lost.
                .modifier(StickyLevel(level: levels?[index], of: child, copies: copies?[index] ?? [], inStack: copiesInStack ?? true))
            }
            // Wave-32 lane R: runs after the LAST referenced child. Empty for
            // every plan that ends on a child (and for every container that
            // did not interleave), so this adds no subview outside the
            // `_runs` population.
            ForEach(Array((runPlan?.trailing ?? []).enumerated()), id: \.offset) { place, runText in
                inlineRunLabel(runText, style: style, isFirst: place == 0 && beginsBlock(children[...], runPlan))
            }
        } else if Self.suppressesNamePlaceholder(component,
                                                 wptCaptureMode: wptCaptureMode) {
            // WPT capture mode, nameless-empty leaf: the only thing the
            // leaf branch below would paint is the SYNTHESIZED component
            // name — a harness debug label the Chromium browser-ref (that
            // native captures are SSIM-compared against) never renders. Drop
            // it entirely for parity. Mirrors web's ?wpt=1 empty-visible-text
            // path (ComponentRenderer.tsx PlaceholderContent). The outer
            // styled box (background/border/size) still paints via the style
            // chain in `styledContent`; only the inner name glyphs vanish.
            // Unreachable for the whole static baseline corpus (flag OFF),
            // so every committed capture keeps its placeholder untouched.
            // Real element text takes the leading-text branch above (with
            // children) or the leaf branch below (component.text present).
            EmptyView()
        } else if component.text?.isEmpty ?? true {
            // Wave 51 PR (A) — a leaf with NO real element text paints
            // NOTHING here. Its synthesized component-name label is HARNESS
            // CHROME now: the capture harness draws it as a sibling overlay
            // over the whole capture root (HarnessLabelChrome.swift, mounted
            // in apps/ios-harness CaptureCanvas.swift; normative home
            // docs/DYNAMIC_CAPTURE.md "Harness label chrome"), never inside
            // the styled element. Until (A) this branch built BlockLabel
            // with the element's USED width, so the ink rode the element's
            // blend group / opacity / filter / clip / transform and sat at
            // the content-box origin after its own layout (margin, relative
            // offset, translate) — the three platforms could not agree on
            // it, and the width channel made Android truncate at the
            // content box where web/iOS cut at the border box. The branch
            // itself STAYS so a leaf WITH real text still reaches
            // PlaceholderLabel below, and the styled box keeps its shape:
            // every contentOrPlaceholder call site sits inside a container
            // view StyleBuilder frames with minFloor (50×30), so an empty
            // content slot still takes padding / floor / background — the
            // WPT leaf above has rendered EmptyView() into every TITAN
            // capture on exactly that footing. Both the contrast pick and
            // the bg-clip:text gradient fill only ever affected this debug
            // label, so nothing product-visible changes.
            EmptyView()
        } else {
            // CSS `background-clip: text` + a `background-image`
            // gradient: render the gradient as the text fill instead
            // of as the rectangular bg. SwiftUI exposes
            // `.foregroundStyle(<ShapeStyle>)` which accepts a
            // LinearGradient directly, so we hand the gradient stops
            // to PlaceholderLabel and let it pick between gradient and
            // solid-colour foreground.
            let clipText: LinearGradient? = {
                guard let clip = style.backgroundClip, clip.layers.contains(.text) || clip.mode == .text else { return nil }
                if let first = BackgroundClipBox.textImage(style),
                   case .linear(let angle, let stops) = first, stops.count >= 2 {
                    // Wave 60: mixed in sRGB like every other gradient, and in its own direction.
                    return GradientApplier.textFill(angle: angle ?? 180, stops: stops)
                }
                // Wave 5: a SOLID background-color clips to the glyphs
                // too (css-backgrounds-4 §2.2) — the browser paints no
                // rectangular box, just bg-coloured text
                // (PW_Background_Effects_01: web shows a #3498db label
                // on the bare canvas). StyleBuilder suppresses the rect
                // paint; here the colour becomes the glyph fill via the
                // same foregroundStyle path (a two-stop constant
                // gradient keeps PlaceholderLabel's API unchanged).
                if clip.colourIsText, let bg = style.backgroundColor {
                    return LinearGradient(colors: [bg, bg],
                                          startPoint: .leading,
                                          endPoint: .trailing)
                }
                return nil
            }()
            // Bug 1 leaf-text: when the component carries `text` (the
            // v2 rename of `_text`), render it verbatim instead of the
            // underscore-stripped component name. Mirrors web
            // PlaceholderContent.text and brings iOS leaf-text rendering
            // in parity with the web fix (swarm-001/css-color__color-001).
            // Absent text no longer reaches this branch — the nameless leaf
            // branch above renders EmptyView(); its synthesized name label
            // is harness chrome (HarnessLabelChrome.swift, wave 51 PR (A)).
            //
            // Wave 9 (#37): `Color` rides the inheritance channel now, so
            // style.text.color may be an ANCESTOR's color. The web leaf
            // placeholder never paints a DOM-inherited color (its span
            // pins own-declared-or-contrast-pick — pixel-sampled on
            // IT_Family), so an inherited-only color is gated back to nil
            // here and resolvedColor falls to the luminance pick.
            // currentColor consumers (border/outline) keep reading the
            // MERGED list and DO resolve against the inherited color —
            // the exact split the browser implements. The leading-text
            // label above keeps style.text.color un-gated: web renders
            // leading `_text` through a plain inheriting <span>.
            // Wave 56 (L16 U5b): the quarter turn of a sideways vertical run;
            // nil for horizontal and upright runs and outside WPT capture.
            let rotatedRun = VerticalRotatedRun.of(
                properties: resolvedProperties, text: component.text,
                budgetPx: VerticalUprightGate.budgetPx(
                    style: style, parentLimitPx: verticalWrapLimit,
                    viewport: styleViewport, wptCaptureMode: wptCaptureMode))
            // Wave 58 (L9 U8): a folded ::before / ::after stands in the
            // element's direction, and the ranges of the text with it.
            let painted = PseudoTextBidi.painted(component, properties: resolvedProperties)
            let paintedMeta = PseudoTextBidi.meta(component, painted: painted)
            PlaceholderLabel(
                name: component.name,
                rawText: painted,
                // Wave 56 (R1) — a list item's own `inside` marker shares the line.
                leadingMarker: ownMarkerPrefix,
                // Wave-5 gate follow-up — a currentColor declaration
                // with no ancestor to resolve it bottoms out into the
                // runtime DEFAULT TEXT COLOR (web-harness stage
                // contract: body color:#eee on #1a1a2e — the value the
                // browser's currentColor chain reaches), NOT the
                // contrast pick (see currentColorBottomsOut). Mutually
                // exclusive with colorIsInheritedOnly (which requires
                // an inherited Color to exist).
                // corpus-v4.1 ink sub-boundary: in WPT capture the
                // chain ends at the ref injection's `:where(body)
                // { color:#000 }` instead, so the bottom-out routes
                // through captureTextInk — spec BLACK in WPT mode, the
                // near-white stage default verbatim everywhere else
                // (the 327 baselines depend on that side never moving).
                color: colorIsInheritedOnly ? nil
                    : style.text.color
                        ?? (currentColorBottomsOut
                                ? WPTCanvas.captureTextInk(
                                    wptCaptureMode: wptCaptureMode,
                                    defaultInk: InheritedText.defaultTextColor)
                                : nil),
                textConfig: style.text,
                backgroundColor: style.backgroundColor,
                clipTextGradient: clipText,
                // CSS `text-align: right|center` positions the line box
                // inside the element's CONTENT box. SwiftUI's
                // .multilineTextAlignment only aligns lines against each
                // other, so a single-line label in a wider explicit-width
                // box stayed flush left (background/004_TextBlock,
                // borders/015_TextBlock). Fill the proposed width only
                // when the IR declared a width — otherwise the box hugs
                // (fit-content) and alignment is a no-op anyway.
                // (Wave 56, L16 U5b: a turned line runs along the HEIGHT.)
                fillWidth: rotatedRun == nil ? style.size.width != nil || fillsColumn : style.size.height != nil,
                // Thread the parent renderer's resolved WPT flag so the
                // composed-mode line-box pin + padding-0 fire (Round 4).
                wptCaptureMode: wptCaptureMode,
                // Lane IOS-TEXT fix 1 — content-box wrap width for the
                // greedy pre-break: multi-line real text must break where
                // Chromium/Compose break (greedy), not where TextKit's
                // push-out moves the soft break (see GreedyLineBreaker).
                wrapWidth: rotatedRun == nil ? textWrapWidth(style: style) : rotatedRun?.budgetPx,
                // Wave 40 (lane T2) — the component's COMPUTED content
                // language (`meta.lang`), already resolved by the producer
                // through HTML §3.2.6.2's ladder. The ONLY consumer is the
                // `hyphens: auto` dictionary gate (AutoHyphenation).
                lang: component.meta?.lang,
                // Wave 22 (lane DECOR): the LEAF site — where a collapsed
                // inline run lands (the extractor flattens the chain to one
                // childless text component). `meta.decorations` reaches the
                // per-line overlay from here.
                decorations: DecorationWire.decorationLines(
                    from: paintedMeta?.decorations, text: painted),
                // Wave 58 — the bold / slanted words of the sentence.
                inlineSpans: PhraseStyles.spans(paintedMeta?.textStyles, text: painted,
                                                weight: style.text.fontWeightNumeric,
                                                shifted: !ownMarkerPrefix.isEmpty),
                // Wave 57 (lane L3) — the lines of the boxes around this one.
                receivedDecorations: receivedDecorations + DecorationPropagation.uaLine(component),
                fragments: style.inlineFragments,
                // Wave 52 (lane L9, F4) — the drawn-marker clamp the pre-break
                // bakes; nil for no clamp / a suppressed marker / bare max-lines.
                blockEllipsisClamp: GreedyLineBreaker.drawnClamp(
                    limit: style.text.lineClampLimit, properties: component.properties),
                // Wave 35 (lane B5) — the upright-vertical gate. Reads the
                // MERGED list because `writing-mode` / `text-orientation` are
                // inherited and normally sit on an ancestor. nil for every run
                // that is not an all-upright (CJK / kana / FULLWIDTH) run in a
                // `vertical-*` mode, i.e. for every other component in the
                // frozen corpus, which therefore renders byte-identically.
                verticalUprightStack: VerticalUprightGate.stack(
                    properties: resolvedProperties, text: component.text),
                // Wave 52 lane L8 (M-C) — css-writing-modes-4 §7.3.1: the
                // upright run's wrap budget when the label's proposal is
                // indefinite (its `.fixedSize(vertical: true)` erases it):
                // own definite height → ancestor's → the capture's ICB.
                // nil outside WPT capture (byte-identical decline there).
                verticalUprightBudgetPx: VerticalUprightGate.budgetPx(
                    style: style, parentLimitPx: verticalWrapLimit,
                    viewport: styleViewport, wptCaptureMode: wptCaptureMode),
                // Wave 56 (L16 U2): an explicit upright line's own metrics.
                verticalUprightMetrics: VerticalUprightGate.metrics(
                    properties: resolvedProperties, style: style, text: component.text,
                    wptCaptureMode: wptCaptureMode),
                // Wave 53 (lane L2, D3) — horizontal-only soft-hyphen clause:
                // hyphens-vertical-001's own VERTICAL_RL leaf is the case.
                horizontalWritingMode: WritingModeExtractor.extract(from: resolvedProperties)?.isVertical != true,
                // Wave 57 (L4 U1): `width: min-content` text sizes its own box.
                minContentWidth: MinContentText.applies(
                    width: style.size.width, properties: resolvedProperties,
                    wptCaptureMode: wptCaptureMode)
            ).indentingFirstLine().ellipsised(component.properties).answering(reportHere).besideFloats(bandHere)
            // Wave 59 (L6): the triangle of a <summary>.
            .modifier(DisclosureTriangleModifier(
                marker: ListItemMarkerGate.ownMarkerText(resolvedProperties),
                prefix: ownMarkerPrefix, fontSizePx: style.text.fontSize ?? 16,
                color: style.text.color ?? WPTCanvas.captureTextInk(
                    wptCaptureMode: wptCaptureMode, defaultInk: InheritedText.defaultTextColor)))
            // Wave 56 (L16 U5b): sideways glyphs — turn the finished label.
            .modifier(VerticalRotatedRunModifier(run: rotatedRun))
        }
    }

    // MARK: - Multicol fragmentation (wave 10, css-break-3 §4)

    /// The clip+translate draw pass for one overflowing multicol child:
    /// F clones of the child's full view, each clipped to its COLUMN
    /// rect and translated so fragment i exposes the child's continuous
    /// paint band [i·H, min((i+1)·H, C)) — box-decoration-break:slice
    /// (css-break-3 §5.4, the initial value): backgrounds paint as ONE
    /// unfragmented C-tall box, then each column shows a slice of it,
    /// so stripes/gradients continue seamlessly across columns.
    ///
    /// Modifier-order argument (inside-out):
    ///   ComponentHost                 — the FULL child (W×C layout).
    ///   .offset(y: −i·H)              — PAINT-only block shift: slides
    ///                                   band i up to the slot's top.
    ///                                   Offset does not change layout
    ///                                   size, so the frame below still
    ///                                   sees the W×C child.
    ///   .frame(W, H, .topLeading)     — the COLUMN rect: a fixed W×H
    ///                                   slot whose topLeading alignment
    ///                                   pins the child's top edge to
    ///                                   the slot's top edge (alignment
    ///                                   works on LAYOUT bounds — the
    ///                                   offset above is paint-only).
    ///   .clipped()                    — clips to the frame's bounds =
    ///                                   the column rect. Because the
    ///                                   offset sits INSIDE the clip,
    ///                                   the out-of-band paint (above /
    ///                                   below the slice) is cut; the
    ///                                   reverse nesting (.clipped()
    ///                                   before .frame, i.e. clipping
    ///                                   the child to its own W×C
    ///                                   bounds) would clip nothing and
    ///                                   let every fragment paint the
    ///                                   full child over its neighbours.
    /// The geometry's INLINE translation (+x_i = i·(W+G)) is realized
    /// STRUCTURALLY by the HStack: each slot is exactly W wide with G
    /// spacing, so slot i's origin is i·(W+G) by construction — adding
    /// .offset(x:) on top would double-shift the paint. The block
    /// translate comes straight from FragmentGeometry so the render
    /// consumes the exact S-table-pinned values.
    @ViewBuilder
    private func multicolFragmentRow(child: IRComponent,
                                     plan: ColumnsApplier.FragmentPlan) -> some View {
        // .top alignment: every fragment's block start sits at the
        // container's content-box top (column boxes share one row —
        // css-multicol-1 §2's column row).
        HStack(alignment: .top, spacing: plan.gapPx) {
            // columnIndex is unique by construction (0..<F) — a stable
            // ForEach identity for the clones.
            ForEach(plan.fragments, id: \.columnIndex) { frag in
                // Wave-46 lane Y3: under `box-decoration-break: clone`
                // the plan hands each fragment the child RE-DECLARED at
                // that fragment's block-size (css-break-3 §5.4 — every
                // fragment independently wrapped); under slice this is
                // the child itself, byte-identical to the wave-10 row.
                ComponentHost(component: plan.child(child, forFragmentAt: frag.columnIndex))
                    // css-multicol-1 §2: the child's containing block
                    // is the COLUMN box — override the container-width
                    // channel the outer ForEach publishes (the inner,
                    // leaf-closer .environment wins) so the child's
                    // percent widths resolve against W, consistent
                    // with the wave-9 wptChildFillWidth column basis.
                    .environment(\.containingBlockWidth, plan.columnWidthPx)
                    // Wave 58 (L3 U1): a multicol container further down
                    // learns where these column edges cut it.
                    .environment(\.multicolNestedCuts, MulticolNestedRows.cuts(in: child, plan: plan))
                    // Block-axis slice shift (−i·H) — see the modifier-
                    // order argument in the doc comment above.
                    .offset(y: frag.translate.height)
                    // The column rect as a fixed frame; topLeading pins
                    // the child's top-left to the slot's top-left.
                    .frame(width: frag.clipRect.width,
                           height: frag.clipRect.height,
                           alignment: .topLeading)
                    // Clip to the column rect — the pass' clip step.
                    .clipped()
            }
        }
    }

    /// Wave 47 (lane Z2) — the VERTICAL twin of multicolFragmentRow: the
    /// column boxes stack in a VStack (the multicol inline axis is
    /// vertical), each slot W wide (`plan.columnWidthPx`, the fragmentainer
    /// block size) × colH tall (`plan.columnBlockSizePx`). The child —
    /// laid out once as its continuous C-wide box — is shifted per
    /// fragment by the V-table's x-translation (VerticalFragmentGeometry:
    /// left-aligned −i·W bands for vertical-lr, right-aligned W−C+i·W for
    /// vertical-rl), then clipped to the slot; the VStack supplies the
    /// vertical slot position, mirroring how the horizontal HStack ignores
    /// translate.width.
    private func multicolVerticalFragmentColumn(child: IRComponent,
                                                plan: ColumnsApplier.FragmentPlan) -> some View {
        // .leading alignment: every column box shares the container's
        // block... left content edge; the band translation below owns any
        // right-alignment (vertical-rl partial bands).
        VStack(alignment: .leading, spacing: plan.gapPx) {
            // columnIndex is unique by construction (0..<F) — a stable
            // ForEach identity, same as the horizontal row.
            ForEach(plan.fragments, id: \.columnIndex) { frag in
                ComponentHost(component: child)
                    // css-multicol-1 §2: the child's containing block is
                    // the COLUMN box — W wide (block) × colH tall
                    // (inline). The height channel feeds the wave-47
                    // vertical inline fill (the child's stretch-fit
                    // height), the width channel its percent bases, and
                    // the scope flag unlocks that fill (the fragment
                    // column IS a modeled vertical flow — a root-level
                    // vertical multicol like css-break borders-006 has no
                    // seam ancestor to inherit it from).
                    .environment(\.containingBlockWidth, plan.columnWidthPx)
                    .environment(\.containingBlockHeight, plan.columnBlockSizePx)
                    // Wave 57 (L5 U6): and not the multicol box's own limit,
                    // which would win over the column's height.
                    .environment(\.verticalWrapLimit, nil)
                    .environment(\.verticalFlowScopeZ2, true)
                    // The band shift (−i·W / W−C+i·W) — paint-only, so the
                    // frame below still aligns the UNSHIFTED box.
                    .offset(x: frag.translate.width)
                    // The column rect as a fixed frame; topLeading pins
                    // the child's (unshifted) top-left to the slot's,
                    // making the offset the container-coordinate formula.
                    .frame(width: plan.columnWidthPx,
                           height: plan.columnBlockSizePx,
                           alignment: .topLeading)
                    // Clip to the column rect — the pass' clip step.
                    .clipped()
            }
        }
    }

    /// Wave 47 (lane Z2) — the vertical block-flow decision for THIS
    /// container: nil keeps every legacy branch; non-nil carries the
    /// blockRtl flag for VerticalBlockFlowLayout. Gates (each named in the
    /// call site's comment): WPT capture, a vertical USED writing mode
    /// (inherited via resolvedProperties), in-flow children present, no
    /// inline-level child (keyword set = the Compose
    /// INLINE_LEVEL_DISPLAY_KEYWORDS twin, plus UA inline atoms), and no
    /// leading text. Logs the one modeled gap once (no silent
    /// fallthrough): §8.3.1 margin collapse along the horizontal block
    /// axis is not built — exact anyway for single-sided margins, the
    /// css-break wall's shape.
    private func verticalBlockFlowZ2() -> Bool? {
        // Dark-stage protection: the 327 corpus never sets capture mode.
        guard wptCaptureMode else { return nil }
        // The used writing mode, through the shared decoder.
        guard let wm = WritingModeExtractor.extract(from: resolvedProperties),
              wm.isVertical else { return nil }
        // A text run's vertical flow belongs to VerticalTextFlowLayout.
        guard component.text?.isEmpty != false else { return nil }
        // Wave 58 (L5 U7): every child of such a container is a checked block.
        if VerticalTextAmongBlocks.isRewritten(component) { return wm.mode == .verticalRl || wm.mode == .sidewaysRl }
        // Nothing to stack without in-flow children (an abspos-only
        // container keeps the frozen VStack, whose static-position
        // machinery already models vertical modes — the grid
        // abspos-staticpos-vertWM family passes on it today).
        guard !inFlowChildren.isEmpty else { return nil }
        // TEXT-ONLY-LEAVES guard (wave-47 skeptic S3 D1): a container whose
        // EVERY in-flow child is a text-only leaf with no Display wire is an
        // anonymous inline formatting context (the select-appearance option
        // list) — its children flow on the INLINE axis, which under vertical
        // modes is the vertical axis the frozen VStack already models; the
        // seam would re-stack them horizontally and break the 4 passing
        // select-appearance-none-vertical cells.
        // Wave 56: list items are block-level, so they are not in it.
        let allTextOnlyLeaves = inFlowChildren.allSatisfy(VerticalInlineLeaf.isInline)
        if allTextOnlyLeaves { return nil }
        // Inline-LEVEL children flow along the INLINE axis — vertical,
        // i.e. exactly the VStack this seam would replace (the
        // position-absolute-center-002 protection).
        let inlineLevel: Set<String> = ["INLINE", "INLINE_BLOCK", "INLINE_FLEX", "INLINE_GRID"]
        for child in inFlowChildren {
            // UA widget atoms are inline-level with no Display on the wire.
            if Self.isInlineAtom(child) { return nil }
            if let d = child.properties.first(where: { $0.type == "Display" })
                .flatMap({ ValueExtractors.extractKeyword($0.data) })?
                .uppercased().replacingOccurrences(of: "-", with: "_"),
               inlineLevel.contains(d) { return nil }
            // ORTHOGONAL child guard: a child declaring its own
            // writing-mode sits at a flow boundary whose §7.3 orthogonal
            // sizing this seam does not model — and the frozen VStack
            // passes those tests today (css-contain contain-body-w-m,
            // float-in-htb-in-vrl).
            if child.properties.contains(where: { $0.type == "WritingMode" }) { return nil }
            // BAKED-LAYOUT guard: post-load-extracted wires carry the
            // browser's used physical layout on every box — that layout
            // already encodes vertical flow AND fragmentation, and the
            // frozen VStack render of it passes today (the
            // anchor-position-multicol family). Twin of the Compose
            // seam's anyBakedChild / ChildSpec.bakedPhysicalSize gates.
            // Wave 52 (lane L3, F1): read through the ONE shared
            // BakedLayoutSignature predicate (Width ∧ Height ∧ BoxSizing ∧
            // (PaddingTop ∨ BorderTopStyle)) — the two-property
            // "Width ∧ Height" heuristic it replaces also matched an
            // authored `.square{width:50px; height:50px}` and froze the
            // VStack on flexbox_align-items-stretch-writing-modes (the
            // flex items' squares stacked vertically, ios f 0.999,
            // colorFailed). Census F1 (used writing mode, as read here):
            // all 23 baked containers (9 docs) read true.
            if BakedLayoutSignature.bakedPhysicalBox(child.properties) { return nil }
        }
        // The seam owns this container — name its one modeled gap.
        PropertyTracker.logOnce(
            key: "vertical-block-flow-z2",
            message: "vertical block flow: horizontal-axis CSS2 §8.3.1 "
                + "margin collapse not modeled (single-sided block margins "
                + "render exactly)")
        // vertical-rl / sideways-rl walk right→left (§6.4).
        return wm.mode == .verticalRl || wm.mode == .sidewaysRl
    }

    /// The item's principal box as the marker branch renders it, with the
    /// legacy flexbox decoration a non-`CSSFlexLayout` parent still needs.
    /// Factored out (wave 28, lane MC) so the two placements below build
    /// the SAME item view — a second copy would be free to drift.
    @ViewBuilder
    private func markerItemView(child: IRComponent, isCSSFlex: Bool,
                                childAgg: LayoutAggregate?,
                                parentAgg: LayoutAggregate?) -> some View {
        if !isCSSFlex, let ca = childAgg, let pa = parentAgg {
            // Marker rows keep the legacy decoration; the host's placement
            // inside the row is invisible to the outer Layout (layout
            // values don't cross container boundaries) — same as the
            // pre-v2 no-spec behaviour.
            ComponentHost(component: child)
                .modifier(FlexboxApplier.childModifier(for: ca, parent: pa))
        } else {
            ComponentHost(component: child)
        }
    }

    /// One `<li>`'s marker, in whichever of the two placements
    /// `ListMarkerRow.rendersInsideOverlay` chose. Wave 28, lane MC.
    ///
    /// The marker `Text` is identical in both: `.fixedSize()` because the
    /// ::marker box is inline-level shrink-to-fit content sized by its
    /// glyphs (css-lists-3 §3.5, B-RC5) — never by whatever inline space
    /// the item's declared width leaves over. Wave 30 (lane 3, fix B6)
    /// adds `.listMarkerSymbol` to both: for `disc`/`circle`/`square` it
    /// swaps the glyph's INK for the painted Chromium symbol while keeping
    /// the box the glyph measured (see ListMarkerSymbol) — a no-op for
    /// every other counter style.
    ///
    /// Wave 52 (lane L6, T5) — a THIRD placement, `hangsOutside`: the
    /// marker hangs in the item's margin area (css-lists-3 §3.5) through
    /// `ListMarkerOutsideHangLayout`, which reports the ITEM's size and
    /// places the marker at x = −(markerWidth + gap). Staged as a device
    /// A/B (tools/titan/results/wave52-counters-and-lists/seam-2.patch).
    @ViewBuilder
    func markerPlacement(child: IRComponent, markerText: String,
                                 insidePosition: Bool, listProperties: [IRProperty],
                                 itemIsRTL: Bool = false, ownsFirstLine: Bool,
                                 insideOverlay: Bool, hangsOutside: Bool,
                                 exposesBaseline: Bool,
                                 markerType: ListMarkerType,
                                 markerFontSizePx listFontSizePx: CGFloat,
                                 markerLineHeightPx: CGFloat?,
                                 isCSSFlex: Bool,
                                 childAgg: LayoutAggregate?,
                                 parentAgg: LayoutAggregate?,
                                 // Wave 60: how far a float moves the item's first line (FloatMarker).
                                 outsideShift: CGFloat = 0) -> some View {
        // Wave 55 (lane L5, U1-ios) — what the three Texts below paint: the
        // marker bidi-isolated in the ITEM's direction when its first strong
        // character disagrees (css-writing-modes-4 §2.2; ListMarkerBidi),
        // else the raw string. `.listMarkerSymbol` keeps the RAW `markerText`
        // (its disc / circle / square string match must not see controls).
        let painted = ListMarkerBidi.painted(markerText, itemIsRTL: itemIsRTL)
        let ink = markerInk(child, listProperties)
        // Wave 60: in the letters of the item (MarkerLetters).
        let letters = MarkerLetters.of(child, inherited: listProperties, listSize: listFontSizePx, enabled: wptCaptureMode)
        let markerFontSizePx = letters.size
        let markerFace = letters.face
        if wptCaptureMode, let own = ListMarkerPicture.plan(child, list: listProperties, position: insidePosition ? .inside : .outside) {
            // Wave 60: `list-style-image` stands on the first baseline (ListMarkerPicture).
            withMarker(child, markerItemView(child: own.item, isCSSFlex: isCSSFlex, childAgg: childAgg, parentAgg: parentAgg)) {
                $0.overlay(alignment: .leadingFirstTextBaseline) {
                    Image(uiImage: own.picture)
                        .fixedSize()
                        .alignmentGuide(.leading) { _ in -own.start }
                        .alignmentGuide(.firstTextBaseline) { $0[.bottom] }
                }
            }
        } else if wptCaptureMode, let own = InsideSymbolMarker.plan(
            position: insidePosition ? .inside : .outside, type: markerType, marker: markerText, item: child,
            listProperties: listProperties, fontSize: markerFontSizePx, sticks: maySlide(child)) {
            // Wave 60: the first line starts behind an `inside` symbol (InsideSymbolMarker).
            withMarker(child, markerItemView(child: own.item, isCSSFlex: isCSSFlex, childAgg: childAgg, parentAgg: parentAgg)) {
                $0.overlay(alignment: .leadingFirstTextBaseline) {
                    Text(painted)
                        .fixedSize(horizontal: true, vertical: true)
                        .listMarkerSymbol(type: markerType, markerText: markerText, fontSizePx: markerFontSizePx,
                                          hangsOutside: false, faceName: markerFace)
                        .modifier(ink)
                        .alignmentGuide(.leading) { _ in -own.start }
                }
            }
        } else if let split = InsideMarkerFirstLine.split(
            position: insidePosition ? .inside : .outside, item: child, marker: markerText,
            listProperties: listProperties) {
            // Wave 58 (L15 U3) — text, then blocks: the marker is on the text's line only.
            markerItemView(child: split, isCSSFlex: isCSSFlex,
                           childAgg: childAgg, parentAgg: parentAgg)
        } else if let joined = InsideMarkerText.join(
            // Wave 58 (L15 U11): an `inside` counter marker is the first word of the text.
            position: insidePosition ? .inside : .outside, type: markerType, item: child,
            listProperties: listProperties, sticks: maySlide(child) || ListMarkerRow.isAlignedLine(child, listProperties)) {
            markerItemView(child: joined, isCSSFlex: isCSSFlex,
                           childAgg: childAgg, parentAgg: parentAgg)
        } else if ownsFirstLine || maySlide(child) && ListMarkerLinePlacement.startsWithBlock(
            position: insidePosition ? .inside : .outside, item: child) {
            // Wave 56 (R1) — an `inside` marker in front of a block box stands on
            // a line of its own INSIDE the item (ListMarkerLinePlacement rule 2),
            // so the item paints it, as its first line box (ownListMarker).
            markerItemView(child: child, isCSSFlex: isCSSFlex,
                           childAgg: childAgg, parentAgg: parentAgg)
                .environment(\.handedListMarker, HandedListMarker(
                    itemId: child.id, text: markerText, painted: painted, type: markerType, ink: ink))
        } else if insideOverlay {
            // `list-style-position: inside` on an item with no in-flow
            // text: the marker is the item's FIRST INLINE BOX, so it lives
            // INSIDE the principal box and must not move it. `.overlay`
            // never participates in its host's sizing, so the item keeps
            // both its origin — which is what its absolutely positioned
            // descendants anchor to, css-position-3 §2.1 — and its
            // declared height (css-sizing-3 §5.1).
            //
            // `.topLeading` = the item's border-box origin. KNOWN
            // APPROXIMATION: §3.2 wants the CONTENT-box origin, so an item
            // with its own padding/border would offset the marker by that
            // much; no `<li>` in the counter-styles corpus declares
            // either, and closing it needs the item's resolved box metrics
            // here. Twin of the Compose overlay's identical note.
            //
            // `.overlay` (above) rather than `.background` (below): in the
            // browser an inside marker paints above the item's own
            // background but below its positioned descendants, and we
            // cannot split those layers — painting above at least keeps an
            // item with an opaque background from swallowing its marker.
            withMarker(child, markerItemView(child: child, isCSSFlex: isCSSFlex,
                                             childAgg: childAgg, parentAgg: parentAgg)) {
                $0.overlay(alignment: .topLeading) {
                    // Wave 34 (lane F1) — per-script font runs. The ::marker
                    // is exactly where the non-Latin counter systems paint
                    // (css-counter-styles-3 §6 `armenian` / `arabic-indic` /
                    // `bengali` / `cambodian`), so the bundled fallback faces
                    // have to reach THIS Text and not only the item's own
                    // content. Identity outside WPT capture and for any
                    // Latin/ASCII marker ("1.", "•"). This is the
                    // `list-style-position: inside` branch — the one the
                    // arabic-indic 101/102/103 documents take.
                    Text(ScriptFallbackFonts.annotate(painted,
                                                      enabled: wptCaptureMode,
                                                      size: markerFontSizePx))
                        .listMarkerDigits()
                        .fixedSize(horizontal: true, vertical: true)
                        .listMarkerSymbol(type: markerType,
                                          markerText: markerText,
                                          fontSizePx: markerFontSizePx, faceName: markerFace)
                        .modifier(ink)
                }
            }
        } else if hangsOutside {
            // Wave 52 (lane L6, T5) — `list-style-position: outside`: the
            // item lays out as if it had no marker (its content edge does
            // not move, css-lists-3 §3.5) and the marker hangs before its
            // start edge. The baseline decision is the HStack's own per-item
            // rule (B-RC6), handed to the Layout as a Bool because a Layout
            // reads the guides itself.
            // Subview 1 — the item, exactly as the HStack hosts it.
            withMarker(child, markerItemView(child: child, isCSSFlex: isCSSFlex,
                                             childAgg: childAgg, parentAgg: parentAgg)) { item in
              ListMarkerOutsideHangLayout(
                // Wave 55 (lane L5, U2o-ios): the stand-in for the suffix's
                // trimmed space, keyed on the RAW marker string — 0 after a
                // U+3001 suffix (css-counter-styles-3 §6.1), else gapPt.
                gap: letters.gap(ListMarkerSuffixGap.points(forMarker: markerText, isString: markerType == .custom), markerType)
                    - outsideShift,
                alignsByBaseline: ListMarkerRow.rowAlignment(
                    itemExposesTextBaseline: exposesBaseline) == .firstTextBaseline,
                // An EMPTY item's one line box is the marker's (seam-4's
                // ListMarkerEmptyItem rule, outside half).
                itemIsEmpty: ListMarkerEmptyItem.isEmpty(child)) {
                // Subview 0 — the marker, the HStack's Text byte-for-byte
                // (per-script runs, shrink-to-fit, painted symbol).
                Text(ScriptFallbackFonts.annotate(painted,
                                                  enabled: wptCaptureMode,
                                                  size: markerFontSizePx))
                    .listMarkerDigits()
                    .fixedSize(horizontal: true, vertical: true)
                    .listMarkerSymbol(type: markerType,
                                      markerText: markerText,
                                      fontSizePx: markerFontSizePx,
                                      // Symbol box width: 17px hang at 16px.
                                      hangsOutside: true, faceName: markerFace)
                    .modifier(ink)
                item
              }
            }
        } else if maySlide(child), let whole = InsideMarkerFirstLine.within(
            position: insidePosition ? .inside : .outside, item: child, marker: markerText, listProperties: listProperties) {
            // Wave 63: its ground is under the whole row then.
            markerItemView(child: whole, isCSSFlex: isCSSFlex, childAgg: childAgg, parentAgg: parentAgg)
        } else {
            let endsLine = ListMarkerEmptyItem.endsLineAfterMarker(child, type: markerType, marker: markerText)
            // An `inside` item whose in-flow text the marker must push
            // along the line, or an unknown position (a baked marker under
            // a non-list parent): the leading-inline-box row. Its
            // cross-axis alignment is still chosen per item (B-RC6) —
            // SwiftUI falls back to a baseline-less view's BOTTOM edge,
            // which would hang the marker's ascent outside the item.
            withMarker(child, markerItemView(child: child, isCSSFlex: isCSSFlex,
                                             childAgg: childAgg, parentAgg: parentAgg)) { item in
              HStack(alignment: ListMarkerRow.rowAlignment(
                        itemExposesTextBaseline: exposesBaseline),
                   // Wave 55 (lane L5, U2i-ios): the same string-keyed
                   // stand-in gap as the hang (ListMarkerSuffixGap).
                   spacing: endsLine ? 0 : letters.gap(ListMarkerSuffixGap.points(
                        forMarker: markerText, isString: markerType == .custom), markerType)) {
                // Wave 34 (lane F1) — per-script font runs, same rule as the
                // inside-overlay branch above. This is the OUTSIDE marker row,
                // the branch the armenian / bengali / cambodian documents take.
                Text(ScriptFallbackFonts.annotate(endsLine ? ListMarkerEmptyItem.lineEnd(painted) : painted,
                                                  enabled: wptCaptureMode,
                                                  size: markerFontSizePx))
                    .listMarkerDigits()
                    .fixedSize(horizontal: true, vertical: true)
                    .listMarkerSymbol(type: markerType,
                                      markerText: markerText,
                                      fontSizePx: markerFontSizePx,
                                      // Symbol box width: 22px advance at 16px.
                                      hangsOutside: false, faceName: markerFace)
                    .modifier(ink)
                    // Wave 59: with no text beside it the marker IS the line.
                    .frame(height: ListMarkerEmptyItem.isEmpty(child) ? markerLineHeightPx : nil)
                item
              }
            }
        }
    }

    /// Wave 56 (R1) — the own marker a text-only list item paints on its text's
    /// line, or "" (ListMarkerLinePlacement rule 1).
    private var ownMarkerPrefix: String {
        ListMarkerLinePlacement.sameLinePrefix(
            sourceTag: component.meta?.sourceTag, text: component.text,
            hasChildren: component.children?.isEmpty == false, properties: resolvedProperties)
    }

    /// Wave 58 (L9 U5): the outside marker this box hangs by its own `display`,
    /// or the identity (OwnOutsideMarker).
    private func ownOutsideMarker(style: ComponentStyle) -> OwnOutsideMarkerOverlay {
        let fontSizePx = style.text.fontSize ?? 16
        return OwnOutsideMarkerOverlay(
            component: component, properties: resolvedProperties, fontSizePx: fontSizePx,
            lineHeightPx: ComponentRenderer.effectiveLineHeight(
                declared: style.text.lineHeight,
                declaredNormal: style.text.lineHeightIsNormal,
                fontSizePx: fontSizePx, wptCaptureMode: wptCaptureMode),
            wptCaptureMode: wptCaptureMode)
    }

    /// The `::marker` a box generates from its OWN `display: list-item`
    /// (css-lists-3 §3.1) — wave 30, lane 3 (fix B1). Twin of Compose's
    /// `ComponentRenderer.RenderOwnListMarker`.
    ///
    /// The gate, the four predicates behind it and the MEASURED reason
    /// `outside` is excluded all live in `ListItemMarkerGate`; this
    /// function is only the paint.
    ///
    /// ## Why a LEADING LINE BOX and not an HStack
    /// css-lists-3 §3.1 generates the ::marker as the item's first child and
    /// §3.5 (`list-style-position: inside`) makes it the FIRST INLINE
    /// BOX. The item's own in-flow content on all three runtimes is
    /// BLOCK-level (`PlaceholderLabel` for text, a stack of children
    /// otherwise), so the marker can never share a line with it and owns a
    /// line box of its own at the top of the item's content — which is
    /// exactly what the web runtime produces (`1.` on one line, `text` on
    /// the next; ink rows 46–65 / 76–82 of the live
    /// change-list-style-position-003 web capture). It is NOT an
    /// `.overlay`: an overlay never participates in sizing and would leave
    /// the item's block content 20px too high, which IS the current
    /// defect. It is NOT an HStack either: that would put the marker
    /// BESIDE the item's content, which neither the browser nor web does
    /// for block content.
    ///
    /// The `.frame(height:)` pins the resolved line box rather than
    /// wrapping the glyph, so an item whose marker resolves through a
    /// fallback face with a taller natural line cannot stretch its own
    /// content down. `alignment: .leading` centres the glyph vertically in
    /// that box (SwiftUI's `.leading` is horizontal-leading +
    /// vertical-centre) and, with no width in the frame, leaves the
    /// horizontal placement to the enclosing `VStack(alignment: .leading)`.
    ///
    /// Wave 56 (R1): no longer for an item that holds only text — the reference
    /// has marker and text on ONE line (`ownMarkerPrefix`). The caller now
    /// resolves the marker, because an `<li>`'s comes from its list.
    @ViewBuilder
    private func ownListMarker(style: ComponentStyle, painted: String, markerText: String,
                               type: ListMarkerType, ink: MarkerInk = MarkerInk()) -> some View {
        // The marker inherits from its originating element (css-lists-3
        // §3.2) — which HERE is the component itself, so this is the one
        // marker call site whose font really is the item's (the
        // honest-scope gap ListMarkerTextStyle documents for the row path
        // does not apply). 16 = the browser's inherited body default, the
        // same bottom-out `effectiveLineHeight(fontSizePx:)` defaults to.
        let fontSizePx = style.text.fontSize ?? 16
        // Wave 34 (lane F1) — per-script font runs, same rule as the two row
        // placements above (`display: list-item` on a non-`<li>` box).
        Text(ScriptFallbackFonts.annotate(painted,
                                          enabled: wptCaptureMode,
                                          size: fontSizePx))
            .listMarkerDigits()
            // Shrink-to-fit ::marker box (css-lists-3 §3.5) — the same
            // rule both row placements above carry.
            .fixedSize(horizontal: true, vertical: true)
            .listMarkerSymbol(
                type: type,
                markerText: markerText,
                fontSizePx: fontSizePx)
            .modifier(ink)
            .frame(height: ComponentRenderer.effectiveLineHeight(
                        declared: style.text.lineHeight,
                        declaredNormal: style.text.lineHeightIsNormal,
                        fontSizePx: fontSizePx,
                        wptCaptureMode: wptCaptureMode),
                   alignment: .leading)
    }
}

// MARK: - Placeholder

/// Mirrors the web/Android placeholder: the component's name, centered, small,
/// with smart light/dark contrast based on background luminance.
///
/// `rawText` (Bug 1, swarm-001/css-color__color-001 + swarm-002 mixed-content):
/// when non-nil/non-empty, this string is rendered verbatim instead of the
/// underscore-stripped `name`. Used for the IR's `_text` channel, which
/// carries the actual element text content (a green sentence, an
/// arabic-indic glyph, the parent's "abc def" surrounding a styled
/// child). Absent rawText → existing placeholder behaviour (component
/// name with underscores → spaces), preserving the 327-pair baseline.
struct PlaceholderLabel: View {
    /// The paragraph's own direction, for the letters that have none (LineBaseDirection).
    @Environment(\.layoutDirection) private var direction
    /// The reader's text size (ExactFontSize).
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    /// A second copy of its block does not show it (StickyGhost).
    @Environment(\.stickyGhost) private var ghost
    let name: String
    var rawText: String? = nil
    // Wave 56 (R1) — the `inside` ::marker on this text's first line, or "".
    // Never passed together with `inlineSpans`, whose ranges count from the
    // start of `rawText`.
    var leadingMarker: String = ""
    let color: Color?
    var textConfig: TextConfig
    let backgroundColor: Color?
    // Non-nil → CSS `background-clip: text` is in effect; the gradient
    // paints inside the glyph shape via `.foregroundStyle`. Wins over
    // `color` when set so the rendered output matches web's clipped
    // text only (no rectangular bg fill).
    var clipTextGradient: LinearGradient? = nil
    // Fidelity wave 1 — when true, the label expands to the full
    // proposed width so `text-align` (multilineTextAlignment + frame
    // alignment below) can position the glyph run inside a box that is
    // wider than the text. ONLY set when the IR declared an explicit
    // width: expanding unconditionally would defeat the fit-content
    // hugging every placeholder-only fixture depends on.
    var fillWidth: Bool = false

    // TITAN Round 4 (GAP 1, height half) — the WPT capture flag, threaded
    // EXPLICITLY from ComponentRenderer (which owns the @Environment) so the
    // value is unambiguous at this single call site. Default false = product
    // + every committed baseline unchanged; the composed WPT path passes
    // true. When on, the placeholder pins the ref line box (20px @16px —
    // the corpus-v4.1 REF_LINE_HEIGHT pin, see wptRefLineBoxPx) and
    // drops its 4px breathing room so a text bar is as tight as the
    // browser-ref's `<p>` (see ComponentRenderer.effectiveLineHeight + the
    // padding gate below). The 50×30 MinBoxFloor is dropped in the same mode
    // (StyleBuilder.MinBoxFloor) so this line box actually sets the height.
    var wptCaptureMode: Bool = false

    // Lane IOS-TEXT fix 1 — the CONTENT-BOX inline size this run wraps
    // at (ComponentRenderer.textWrapWidth). When set and the run can
    // wrap, the text is PRE-BROKEN greedily (GreedyLineBreaker) so line
    // breaks land where Chromium/Compose put them instead of where
    // TextKit's push-out orphan avoidance moves them. Nil = no wrap
    // geometry known → the legacy soft-wrap path, byte-identical.
    var wrapWidth: CGFloat? = nil

    // Wave 40 (lane T2) — THE LANG CHANNEL, label side: the COMPUTED
    // content language of the component this label belongs to
    // (`meta.lang`, the wave-37 wire). Threaded EXPLICITLY from the three
    // ComponentRenderer call sites rather than published through the
    // environment, matching how `rawText` and `wptCaptureMode` already
    // reach here — the value is per-component and the renderer holds it.
    //
    // Passed VERBATIM from `component.lang` and NOT defaulted to an
    // ancestor's: the producer already resolved HTML §3.2.6.2's ladder,
    // and `lang=""` (explicit unknown) deliberately stops that walk and
    // emits no key, so absent means "no language", never "ask my parent".
    //
    // Sole consumer: the `hyphens: auto` dictionary gate
    // (AutoHyphenation.engaged). nil everywhere the IR came from a CSS
    // envelope, i.e. for every committed baseline capture.
    var lang: String? = nil

    // Wave 22 (lane DECOR, B-RC4b) — the merged `meta.decorations` wire
    // for a COLLAPSED inline run: the ordered, ancestor-first list of
    // every decorating box's line and its OWN colour (css-text-decor-3
    // §2.1 propagation + §2.2 per-box colour). Wire shape
    // [{line, color?}] with `color` the AUTHORED CSS token (absent =
    // currentColor), turned into this list by
    // DecorationWire.decorationLines(from:) — see its banner for why the
    // token is resolved in the runtime and not in the converter.
    //
    // THREE STATES, all meaningful:
    //   nil   → not a collapsed run (every legacy document):
    //           `decorationRequests` synthesizes this component's own
    //           three flags exactly as before, so the dark-stage 327
    //           captures cannot move.
    //   list  → AUTHORITATIVE: it is the complete line set, the
    //           component's own flags are ignored, and the platform
    //           built-ins are fully suppressed (see `overlayOwns`).
    //   empty → ALSO authoritative, and it says "no lines": paint nothing
    //           AND still suppress the built-ins, or the merged flat bag
    //           repaints what the wire just retired.
    // The full seam is live: extractor `_decorations` → converter
    // `meta.decorations` → IRWireV2Reader → IRMeta.decorations →
    // DecorationWire → here.
    var decorations: [DecorationColorOps.DecorationLine]? = nil

    // Wave 47 (lane Z6) — the inline-fold STYLED-SPAN RING: the styled
    // members of a folded runs host, each a CHARACTER range over
    // `rawText` (the fold's merged string) plus its typed attribution
    // (InlineRunFlow.Span / InlineSpanRing.Style). Rendered here as a
    // per-segment Text CONCATENATION — `Text(a) + Text(b).underline()`
    // flows as one paragraph with per-range attributes — because the
    // label's whole modifier chain already hangs off one `Text` and
    // concatenation keeps every downstream stage (line limit, pinned
    // line boxes, decoration overlay) untouched. The ranges are mapped
    // through this label's own string surgery (case fold is bailed
    // upstream; shy strip + greedy pre-break are alignment-modeled —
    // InlineSpanRing.alignment) right before the split. nil (every
    // caller but the fold seam, and every span-less fold) keeps this
    // label byte-identical to wave 45.
    var inlineSpans: [InlineRunFlow.Span]? = nil

    // Wave 57 (lane L3) — the decoration lines of a folded host's members
    // (InlineRunFlow.Folded.lines), painted after this label's own.
    var memberDecorations: [DecorationColorOps.DecorationLine] = []
    /// Wave 59 (lane L3) — the boxes of a folded host's members (Folded.boxes).
    var memberBoxes: [MemberBox] = []
    /// Wave 60: the boxes that stand on the lines, and their views.
    var lineAtoms: [LineAtom.Item] = []
    var atomView: (LineAtom.Item) -> AnyView = { _ in AnyView(EmptyView()) }

    // Wave 57 (lane L3) — the lines ancestors draw under this text
    // (DecorationPropagation), painted before its own.
    var receivedDecorations: [DecorationColorOps.DecorationLine] = []

    // Wave 58 (L14 U5) — this inline box's own background, line by line.
    var fragments: InlineBoxFragments? = nil

    // Wave 52 (lane L9, F4) — the drawn-marker `line-clamp` this label's
    // greedy pre-break bakes (css-overflow-4 §5.1 `line-clamp: <n>` ⇒
    // `block-ellipsis: auto`; §4.2 places the UA ellipsis so it FITS the
    // last line, hiding content at soft wrap opportunities). Decided ONCE
    // at the call site by GreedyLineBreaker.drawnClamp (nil for no clamp,
    // a suppressed marker, or the bare `max-lines` longhand). nil — the
    // default, every caller that does not pass it — keeps the pre-break
    // byte-identical to wave 51, where SwiftUI's `.lineLimit` tail
    // truncation appended "…" AFTER an overlong word that had to be
    // displaced (css-overflow/line-clamp/block-ellipsis-025 ios f 0.9495).
    var blockEllipsisClamp: GreedyLineBreaker.Clamp? = nil

    // Wave 35 (lane B5) — non-nil ⇒ this run is an UPRIGHT vertical run
    // (css-writing-modes-4 §5.1) and the value is the side line 1 stacks on.
    // Decided ONCE at the call site by `VerticalUprightGate.stack`, which
    // reads the MERGED property list; nil (the default, and every call site
    // that does not pass it) keeps the frozen horizontal chain byte for byte.
    var verticalUprightStack: LineStack? = nil

    // Wave 52 lane L8 (M-C) — the css-writing-modes-4 §7.3.1 wrap budget for
    // that upright run when this label's proposal is indefinite, resolved at
    // the call site by `VerticalUprightGate.budgetPx(style:viewport:
    // wptCaptureMode:)`. nil (the default, and every non-capture caller)
    // keeps the pre-wave-52 decline to the horizontal label.
    var verticalUprightBudgetPx: CGFloat? = nil

    // Wave 56 (L16 U2) — how far one glyph of that run moves the line and how
    // wide its column is, for an explicit `text-orientation: upright`; `.none`
    // (the default) reads both off the glyphs.
    var verticalUprightMetrics: UprightLineMetrics = .none

    // Wave 53 (lane L2, F1-iOS; PLAN §9 D3) — the run's USED writing mode is
    // horizontal-tb (WritingModeExtractor over the call site's MERGED list —
    // `writing-mode` is inherited, css-writing-modes-4 §3.2). Read ONLY by
    // the pre-break precondition's soft-hyphen clause
    // (SoftHyphenPolicy.admitsPreBreak), which is horizontal-only because
    // `wrapWidth` is the PHYSICAL width — the block axis of a vertical run.
    // Deliberately no default: every call site states it, so no label can
    // admit a vertical soft-hyphen run by omission.
    var horizontalWritingMode: Bool

    // Wave 57 (L4 U1) — the box is as wide as this run's widest unbreakable
    // piece (`width: min-content`, MinContentText.applies at the leaf call
    // site): the run breaks at that width instead of at `wrapWidth`.
    var minContentWidth: Bool = false

    /// Wave 60 (UnevenLines): the part of a pixel this text starts at on the page, for lines of a broken height.
    var linePhase: CGFloat? = nil

    var body: some View {
        // A box on a line decides for itself whether the copy shows it.
        if ghost?.isCopy != true || !lineAtoms.isEmpty { rows } else { rows.opacity(0) }
    }

    private var isInCopy: Bool { ghost?.isCopy == true }

    @ViewBuilder
    private var rows: some View {
        if mayHaveUnevenLines { UnevenLines(label: self) } else { lines }
    }

    private var lines: some View {
        // Resolve the visible string: rawText wins when present (the IR
        // carried explicit element text content), otherwise fall back to
        // the legacy name-with-underscores-stripped placeholder.
        let visibleText: String = {
            if let t = rawText, !t.isEmpty { return t }
            return name.replacingOccurrences(of: "_", with: " ")
        }()
        // Lane IOS wave 5 (finding 1) — text-transform is a STRING
        // rewrite applied BEFORE the greedy break so measurement sees
        // the exact glyphs that render (css-text-3 §2.1; case folds and
        // titlecasing change advances). Previously only `capitalize`
        // was folded here while uppercase/lowercase rode the box-level
        // `.textCase` environment applied AFTER measurement — committed
        // lines overflowed once rendered and TextKit re-broke them
        // (push-out included). The `.textCase(nil)` on this label's own
        // chain below suppresses the environment transform so measure
        // and render share ONE string (mirror of Compose's
        // placeholderDisplayText, which transforms before layout).
        // The marker goes in front AFTER the transform: the UA sheet gives
        // ::marker `text-transform: none` (css-lists-3 Appendix A).
        let casedText = leadingMarker + TextTransformApplier.renderString(
            visibleText,
            textCase: textConfig.textCase,
            capitalize: textConfig.capitalizeWords)
        // Wave 37 (lane W7, rule A) — `hyphens: none` (css-text-3 §5.3):
        // delete the CONDITIONAL soft hyphens so TextKit cannot break at
        // them. Applied here, in the same "rewrite the string before it
        // is measured" lane as the case fold above, for the same reason:
        // the greedy pre-break must see the exact glyphs that render, and
        // a U+00AD that survived into the measured string is a break
        // opportunity GreedyLineBreaker does not model but TextKit takes.
        // Identity for `manual`/`auto` and for any run without a soft
        // hyphen — i.e. for every committed baseline capture.
        let transformedText = SoftHyphenPolicy.displayString(
            casedText, mode: textConfig.hyphensMode)
        // Lane IOS-TEXT fix 1 — greedy pre-break. Gated on: a known wrap
        // width, wrapping not suppressed (white-space/text-wrap nowrap,
        // css-text-4 §5.1), preserved-whitespace modes OFF (wave 5
        // finding 3 — pre-wrap/break-spaces keep space runs per
        // css-text-3 §4.1.2, and the space-split below would collapse
        // them: a glyph-content rewrite; those modes take the legacy
        // soft-wrap path), and a break opportunity existing at all.
        //
        // Wave 30 (lane LINEBOX) — the closure now also reports WHETHER it
        // ran. A pre-broken string's `\n`s ARE TextKit's line breaks (every
        // line fits `avail` by construction), so downstream the rendered line
        // COUNT is exact and the line box can be pinned; on any early-return
        // path TextKit still owns the breaking and the count is a guess. Only
        // the flag is new — every `return` value below is unchanged.
        //
        // Wave 37 (lane W7, rule B) — and WHETHER any committed line is
        // WIDER than `avail`. GreedyLineBreaker leaves an overlong word
        // alone on its line to overflow (CSS 2.1 §9.5 / css-text-3 §5.5:
        // under `overflow-wrap: normal` a word with no break opportunity
        // overflows the line box), but a Text still constrained to the
        // box width hands that line straight back to TextKit, which
        // emergency-breaks it at a character boundary — the exact defect
        // the wave-36 gate captured across css-text/hyphens (ref keeps
        // "Deoxyribon|ucleic" on ONE overflowing line; iOS rendered three
        // lines and then overflowed the pinned box height, because
        // LineBoxMetrics counted the two lines we committed). The flag
        // feeds the `.fixedSize(horizontal:)` gate below, which is the
        // same vehicle wave 21 built for whole-run unbreakables.
        //
        // Wave 40 (lane T2) — and it now carries the css-text-3 §5.3 `auto`
        // DICTIONARY. On this platform the pre-break IS the line breaker
        // (TextKit only ever sees hard newlines), so hyphenation has to
        // happen here or nowhere; `hyphenator` below is nil for every run
        // that is not `hyphens: auto` with a language tag, which leaves the
        // fold byte-identical. Two gates loosen with it:
        //   • the `contains(" ")` precondition — a SINGLE word is exactly
        //     the case a dictionary can break (`highway` → `high-way`,
        //     css-text/hyphens-span-002's seven boxes), and the old guard
        //     was written when the breaker could only split on spaces;
        //   • `hasUnbreakableOverflowingLine`'s per-line claim (see there).
        //
        // Wave 53 (lane L2, F1-iOS) — the precondition moved into
        // SoftHyphenPolicy.admitsPreBreak (its two pre-wave-53 clauses kept
        // verbatim and evaluated first) and gained ONE: a space-less run that
        // carries U+00AD in a horizontal line. css-text-3 §5.3 `manual` makes
        // the soft hyphen a break opportunity; declined, TextKit still took
        // it, but `singleLineText` below pinned the box to ONE line box
        // (hyphens-span-001 / -out-of-flow-001 ios: 26 px boxes, ref 46).
        let hyphenLocaleTag = AutoHyphenation.localeTag(textConfig.hyphensMode, lang)
        let hyphenLocale = hyphenLocaleTag.flatMap { AutoHyphenation.locale(for: $0) }
        // No-silent-fallthrough: `auto` degrades to `manual`'s explicit
        // opportunities whenever the run has no language tag, or the device
        // ships no dictionary for the one it has. Both are honest walls and
        // both are now NAMED separately from the ones we can serve.
        if SoftHyphenPolicy.wantsDictionaryHyphenation(textConfig.hyphensMode),
           hyphenLocale == nil {
            _ = PropertyTracker.logOnce(
                key: "hyphens:auto",
                message: "hyphens: auto — no hyphenation dictionary for "
                    + "\(hyphenLocaleTag ?? "<no lang>"); falls back to the "
                    + "explicit opportunities `manual` allows")
        }
        // Wave 58 — words with a face of their own (bold, a member's size) are
        // measured in it; see FaceMarks. The dictionary reads the letters without their marks
        // (wave 60); only the hyphenation limits, which write into the text, go without faces.
        let faces = hyphenLocale == nil || textConfig.hyphenationLimits == nil
            ? FaceMarks(text: transformedText, original: rawText, spans: inlineSpans) : nil
        let unmarked = { (lines: [String]) -> String in
            let text = lines.joined(separator: "\n")
            return faces == nil ? text : FaceMarks.unmark(text)
        }
        // Wave 58 (L27): the extra advance of the spaces of justified lines
        // (JustifiedLines), and of a mark that hangs before the first line.
        var justifiedGaps: [Int: CGFloat] = [:]
        var hangingLead: CGFloat = 0
        let hang = FirstLineIndent.hang(px: textConfig.textIndentPx, capture: wptCaptureMode)
        let broken: (text: String, preBroken: Bool, overlong: Bool, reWraps: Bool) = {
            // Wave 57 (L4 U1): a min-content box takes its width FROM the
            // lines, so the containing block plays no part. `overlong` keeps
            // the label at that width under MinContentWidthLayout's 1px
            // proposal. A live dictionary adds pieces MinContentText does not
            // cut; such a run stays on the older path.
            if minContentWidth, !textConfig.noWrap, !textConfig.preservesSpaces,
               horizontalWritingMode, hyphenLocale == nil,
               let own = MinContentText.lines(
                    text: faces?.text ?? transformedText,
                    hyphenChar: textConfig.hyphenateCharacter ?? AutoHyphenation.defaultHyphenCharacter,
                    measure: lineMeasurer(faces)) {
                return (unmarked(own), true, true, false)
            }
            // Wave 58 (L31) — a run that does not wrap, under a drawn clamp: its
            // lines are its newlines and the marker is placed here
            // (ClampedRunLines); `.lineLimit` draws none on such a line. In
            // capture only, like the Compose twin: the fixture baselines stay.
            if wptCaptureMode, let clamp = blockEllipsisClamp, textConfig.noWrap, horizontalWritingMode,
               let cb = wrapWidth,
               let own = ClampedRunLines.hard(
                    transformedText, clamp: clamp,
                    maxWidth: cb - (textConfig.textIndentPx ?? 0),
                    measure: GreedyLineBreaker.measurer(
                        font: measurementUIFont, letterSpacingPx: textConfig.letterSpacing,
                        wordSpacingPx: textConfig.wordSpacingPx, scriptFallback: true)) {
                return (own.joined(separator: "\n"), false, false, false)
            }
            guard let cb = wrapWidth, !textConfig.noWrap,
                  !textConfig.preservesSpaces,
                  SoftHyphenPolicy.admitsPreBreak(transformedText,
                                                  dictionary: hyphenLocale != nil,
                                                  horizontal: horizontalWritingMode,
                                                  keepAll: textConfig.keepAll,
                                                  anywhere: wptCaptureMode ? textConfig.anyBreak : AnyBreak())
            else { return (transformedText, false, false, false) }
            // Text width available inside the label: the content box
            // minus the 4px breathing inset each side (dropped in WPT
            // capture, mirroring the padding gate below) and the
            // text-indent leading pad — both shrink the line box.
            // Wave 61: a hanging indent leaves the room of the later lines as it is (FirstLineIndent).
            let avail = cb - (wptCaptureMode ? 0 : 8) - (hang > 0 ? 0 : textConfig.textIndentPx ?? 0)
            guard avail > 0 else { return (transformedText, false, false, false) }
            // Measure with the EXACT resolved render face + spacing so
            // the fit test uses the advances TextKit renders with.
            // Bound ONCE (wave 37) so the overflow probe below re-uses the
            // identical measurer instance the fit test used — two closures
            // would measure the same string through two attribute bags.
            // Wave 34 (lane F1) — with the same bundled per-script faces the
            // render installs, or the greedy pre-break would fit non-Latin
            // text against CoreText's cascade advances and break where
            // neither surface wraps.
            let measure = lineMeasurer(faces)
            // Wave 57 (L4 U6) — under `hyphenate-limit-chars` the dictionary's
            // allowed points become soft hyphens; nothing else may break.
            let limited = hyphenLocale.flatMap { loc in
                textConfig.hyphenationLimits?.marked(transformedText) {
                    AutoHyphenation.breakOffsets(in: $0, locale: loc)
                }
            }
            // Wave 58 (L11 U6) — a browser keeps widths in 1/64 px, rounded down: the
            // 433.4766 px of 45 characters fit a `45ch` box of 433.469 px.
            let layoutUnit: CGFloat = wptCaptureMode ? 1.0 / 64.0 : 0
            // One text and one width for both folds, the lines and their count per paragraph.
            let folded = limited ?? faces?.text ?? transformedText
            let fits = wptCaptureMode ? SystemUiLine.fitting(measure, face: textConfig.fontFaceName, size: textConfig.fontSize) : measure
            let lines = GreedyLineBreaker.lines(
                text: folded,
                maxWidth: avail + layoutUnit,
                measure: fits,
                // Wave 40 — the dictionary, or nil. CFStringGetHyphenation…
                // is a pure string query (no view, no layout manager), so
                // it is reachable from the ImageRenderer-safe path the
                // TextKit hyphenator is not — see AutoHyphenation's banner.
                hyphenate: limited != nil ? nil : hyphenLocale.map { loc in
                    { FaceMarks.breakOffsets(in: $0, locale: loc) }
                },
                // The UA hyphen §5.3 leaves undefined: U+2010, which is what
                // Chromium paints and therefore what the frozen refs carry.
                // Wave 54 (lane L3, U2-ios): css-text-4 §6.3 `hyphenate-
                // character` overrides it — the author's string (`""` included)
                // rides TextConfig (HyphenateCharacterApplier → StyleBuilder)
                // and enters the fold, where its width decides the breaks.
                // nil (`auto` / undeclared) keeps U+2010: byte-identical.
                hyphenChar: textConfig.hyphenateCharacter ?? AutoHyphenation.defaultHyphenCharacter,
                // Wave 52 (lane L9, F4) — the drawn-marker clamp: keep
                // lines 1…N, the marker baked onto line N after hiding
                // trailing words until it fits (alone if nothing does).
                // With exactly N hard lines left, the `.lineLimit(N)`
                // below is inert, so TextKit never adds a second "…"
                // (SwiftUI's default truncation mode is `.tail` anyway,
                // so TypographyApplier's TruncationMod needs no change).
                // nil = every pre-wave-52 run, byte-identical.
                clamp: blockEllipsisClamp,
                hanging: textConfig.hanging,
                keepAll: textConfig.keepAll,
                anywhere: wptCaptureMode ? textConfig.anyBreak : AnyBreak(),
                firstLineMore: hang)
            // The first line has its own room; what is asked below is asked of the lines that have `avail`.
            let sameRoom = hang > 0 && measure(lines[0]) <= avail + hang + layoutUnit ? Array(lines.dropFirst()) : lines
            if let justified = textConfig.justified {
                // Each paragraph on its own and unclamped, for its last line.
                let counts = folded.components(separatedBy: "\n").enumerated().map { place, paragraph in
                    GreedyLineBreaker.lines(
                        text: paragraph, maxWidth: avail + layoutUnit, measure: fits,
                        hyphenate: limited != nil ? nil : hyphenLocale.map { loc in
                            { FaceMarks.breakOffsets(in: $0, locale: loc) }
                        },
                        hyphenChar: textConfig.hyphenateCharacter ?? AutoHyphenation.defaultHyphenCharacter,
                        hanging: textConfig.hanging, keepAll: textConfig.keepAll,
                        anywhere: wptCaptureMode ? textConfig.anyBreak : AnyBreak(),
                        firstLineMore: place == 0 ? hang : 0).count
                }
                justifiedGaps = justified.gaps(lines: lines, paragraphLines: counts,
                                               maxWidth: avail, firstLineMore: hang, measure: measure)
            }
            if let hanging = textConfig.hanging {
                let mark = hanging.leading(transformedText)
                // One line only: the text moves as a whole.
                if lines.count == 1, !mark.isEmpty { hangingLead = measure(mark) }
                else if !mark.isEmpty {
                    _ = PropertyTracker.logOnce(
                        key: "hanging-punctuation:first:multi-line",
                        message: "hanging-punctuation: first — not drawn for a text of several lines")
                }
            }
            // What hangs is outside the box, and TextKit must not wrap it.
            if HangingPunctuation.hangs(sameRoom, textConfig.hanging, width: avail, measure: measure) {
                return (lines.joined(separator: "\n"), true, true, false)
            }
            // Hard newlines force TextKit to OUR break positions — its
            // push-out strategy only relocates SOFT breaks, and every
            // pre-broken line fits `avail` by construction EXCEPT the
            // overlong-word case rule B names (a single word wider than
            // the box). Probe for it with the same measurer.
            // Such a line must not be wrapped again by TextKit.
            // Wave 60: nor one that is full to a pixel. The fold has half a pixel of
            // tolerance, and a line of several styles is drawn a little wider than the
            // sum of its pieces: TextKit moved the last words to a line nobody counted.
            let fillsUnit = wptCaptureMode && sameRoom.contains {
                let w = measure($0)
                return w > avail - 1 && w <= avail + layoutUnit + 0.5
            }
            let overlong = fillsUnit || GreedyLineBreaker.hasUnbreakableOverflowingLine(
                sameRoom, maxWidth: avail,
                // Wave 54 (lane L3, U2-ios): a line overflowing only by the hyphen
                // string its own break painted has no opportunity left (css-text-3
                // §5.5, SpentHyphen) — so TextKit must not re-wrap `tial/-/`.
                spentHyphen: textConfig.hyphenateCharacter,
                keepAll: textConfig.keepAll, measure: measure)
            // Wave 56 (lane L18) — an over-wide line that is NOT taken out of
            // the constrained layout is wrapped again by TextKit, so our line
            // count is short (hyphenate-character-002 ios: `tation` in 4.5ch).
            let reWraps = !overlong && sameRoom.contains { measure($0) > avail + 0.5 }
            return (unmarked(lines), true, overlong, reWraps)
        }()
        // The rendered string — identical to the pre-wave-30 `displayText`.
        var displayText = broken.text
        // Wave 60: tabs that are kept go to their stops (TabStops).
        if textConfig.preservesSpaces, wptCaptureMode, broken.text == transformedText,
           let tabbed = TabStops.expanded(transformedText, marked: faces?.text, size: textConfig.tabSize, measure: lineMeasurer(faces)) {
            displayText = tabbed.text
            justifiedGaps = tabbed.gaps
        }
        // Wave 61: the lines after a first one that hangs out. Where TextKit breaks the lines nobody knows them.
        if hang > 0 {
            justifiedGaps.merge(FirstLineIndent.leads(displayText, hang: hang)) { $0 + $1 }
            if !broken.preBroken, !textConfig.noWrap, extents().line > Double((wrapWidth ?? .infinity) + hang) {
                PropertyTracker.logOnce(key: "text-indent:negative-moves-every-line",
                                        message: "text-indent: a negative indent moves the lines that the system breaks")
            }
        }
        // Wave 60: `text-autospace` (AutoSpace).
        for place in textConfig.autoSpace?.places(displayText) ?? [] {
            justifiedGaps[place, default: 0] += AutoSpace.share * (textConfig.fontSize ?? 16)
        }
        // Wave 60: `box-decoration-break: clone` (MemberBox.lineLeads).
        if wptCaptureMode, memberBoxes.contains(where: \.clones), textConfig.textAlign == .leading,
           let map = DecorationRanges.offsetMap(original: rawText ?? displayText, drawn: displayText) {
            justifiedGaps.merge(MemberBox.lineLeads(memberBoxes, text: displayText, mapOffset: map)) { $0 + $1 }
        }
        // Wave 60: `font-kerning: none` (NoPairKerning).
        for pair in NoPairKerning.isAsked(textConfig.features) ? NoPairKerning.gaps(displayText, font: measurementUIFont) : [] {
            justifiedGaps[pair.place, default: 0] += pair.px
        }
        // TITAN Round 4 (GAP 1, height half) — the line-height this run
        // lays out with: the IR-declared value when present (defer to it),
        // else the ref line box (20px — corpus-v4.1) in WPT capture, else nil (SwiftUI
        // natural metrics — the unchanged product path). Feeds BOTH the
        // leading split and the minHeight frame below so the bar height +
        // baselines track the browser-ref's default-font `<p>`.
        // (wave 22, lane FONT — `declaredNormal` routes an explicit
        // `line-height: normal` past the ref-line-box pin to the face's own
        // metrics; see ComponentRenderer.effectiveLineHeight.)
        // Wave 56 (L16 U2): nil when the line height is the WIDTH of an upright
        // column — the vertical leading and floor below must not add it again.
        let uprightColumnCarriesIt = verticalUprightStack != nil
            && verticalUprightBudgetPx != nil && verticalUprightMetrics.lineBoxPx != nil
        let effectiveLineHeight = uprightColumnCarriesIt ? nil : ComponentRenderer.effectiveLineHeight(
            declared: textConfig.lineHeight,
            declaredNormal: textConfig.lineHeightIsNormal,
            // Wave 23 (lane DECOR-INSET) — the CALIBRATED row scales with THIS
            // run's font-size (the ref's unitless 1.25), so a 32px `<h1>` gets
            // a 40pt line box instead of the 16px root's 20pt. 16 is the same
            // default the rest of this label uses for a size-less run.
            fontSizePx: textConfig.fontSize ?? 16,
            wptCaptureMode: wptCaptureMode)
        // TITAN Round 4 (GAP 1, height half) — single-line proxy for the
        // WPT line-box CAP below. A run with NO internal whitespace can never
        // wrap, so in composed WPT capture we can pin its box to EXACTLY one
        // ref line box (20px @16px — the corpus-v4.1 REF_LINE_HEIGHT pin;
        // the ref no longer lays `<p>`s out on font-`normal` metrics), while
        // the Inter face's own natural metrics could report a different line
        // and every bar would drift down a 10-bar test. Capping
        // the single-line box to the ref line box removes that drift. Text
        // that MAY wrap (any whitespace) is left to grow to N line boxes so
        // multi-line content (e.g. a full-sentence `<p>`) is never clipped.
        // (Reads the DISPLAY string so a greedily pre-broken run — which
        // contains \n — always counts as multi-line, same as before.)
        // Wave 58: ideographs wrap without a space; the pre-break counts their
        // lines, but preserved white space keeps it out.
        let singleLineText = !displayText.contains { $0.isWhitespace }
            && !(textConfig.preservesSpaces && IdeographBreaks.present(in: displayText, keepAll: textConfig.keepAll))
        // Wave 21 (lane TEXTDECOR, B-RC7) — unbreakable runs must NOT
        // emergency-wrap in WPT capture. CSS gives a run with no
        // soft-wrap opportunity (UAX #14 approximation:
        // DecorationOps.hasSoftWrapOpportunity — no spaces, no
        // break-after punctuation, no ideographs) ONE overflowing line
        // under `overflow-wrap: normal`; SwiftUI instead character-wraps
        // at the proposal edge. The Chromium refs for
        // text-decoration-dotted-001/002 keep 'fooשלוםbaz' / 'foobarbaz'
        // @92px on ONE line overflowing the 390px canvas — the wrap, not
        // the dots, dominated those scores. `.fixedSize(horizontal:)`
        // below (the wave-2 noWrap machinery) is the entry point; gated
        // on wptCaptureMode so the 327-pair baseline path (flag false)
        // is byte-identical. Twins: Compose gates softWrap under
        // LocalWptComposedMode, web drops its span's hardcoded
        // break-word under WPT_COMPOSED_MODE.
        //
        // Wave 40 (lane T2) — `broken.preBroken` VETOES the claim. The
        // predicate answers "does UAX #14 give this run a break?", which
        // is the complete answer only while the hyphenator is off; under
        // `hyphens: auto` §5.3 adds the dictionary's points and the
        // pre-break has ALREADY spent them, so `displayText` carries hard
        // newlines even though it has no space. Leaving the claim standing
        // there would `.fixedSize(horizontal:)` the run back onto one line
        // and undo the hyphenation (measured shape:
        // css-text/hyphens-span-002's `highway` boxes, where the ref
        // paints `high-`/`way`). A run the pre-break declined is
        // untouched, so every wave-21 capture keeps its exact flag.
        let wptUnbreakableRun = wptCaptureMode
            && !broken.preBroken
            && !DecorationOps.hasSoftWrapOpportunity(displayText, keepAll: textConfig.keepAll)
        // Wave 37 (lane W7, rule B) — the SAME contract for a run that
        // DOES have soft-wrap opportunities but still contains one word
        // wider than the box. wave 21's whole-run test misses it (a
        // single space anywhere in the run answers "breakable"), yet the
        // overlong word is just as unbreakable as a whole run with no
        // spaces at all: css-text-3 §5.5 lets it overflow, it must not be
        // emergency-broken. The greedy pre-break already put it alone on
        // its line; this flag is what stops TextKit re-breaking that line
        // at the proposal edge. Gated on `preBroken` because only then do
        // the hard newlines carry OUR break positions — without them
        // `.fixedSize(horizontal:)` would collapse the run to one line —
        // and on `wptCaptureMode` like its wave-21 sibling, so the 327
        // committed baseline captures (where the pre-break also runs, at
        // a 4px-inset `avail`) stay byte-identical.
        let wptOverlongPreBrokenRun = wptCaptureMode
            && broken.preBroken && broken.overlong
        // Wave 30 (lane LINEBOX) — the composed-WPT LINE-BOX PIN, i.e. the
        // Round-4 single-line cap above GENERALIZED to every run whose
        // rendered line count is known. See LineBoxMetrics.pinnedBoxHeight
        // for the defect it repairs (iOS drove the block advance off the
        // face's rounded natural height + the CSS leading, so a `<p>`
        // advanced 36.64px where the ref advances 36.00) and for why the
        // arm is WPT-only. The count is exact when TextKit cannot add lines
        // to what we hand it:
        //   • `singleLineText`  — no whitespace at all, the Round-4 proxy;
        //   • `textConfig.noWrap` / `wptUnbreakableRun` — wrapping is off
        //     (css-text-4 §5.1) or there is no soft-wrap opportunity;
        //   • `broken.preBroken` — the greedy pre-break rewrote every soft
        //     break as a hard one and each line fits `avail` by construction.
        // Anything else (unknown wrap width, preserved-whitespace modes)
        // stays UNPINNED — an under-counted pin would ride the next sibling
        // up, which is worse than the drift it would remove.
        // Wave 52 lane L8 (M-C): an upright vertical run that will PLAN
        // (a §7.3.1 budget rides in) stacks its glyphs DOWN the box, so the
        // horizontal line count says nothing about its block extent — the
        // N × L pin would clamp five 24 px upright line boxes to one 25 px
        // row (measured: ch-units-vrl-005's orange div 120×25, ref 120×120).
        let uprightPlans = verticalUprightStack != nil && verticalUprightBudgetPx != nil
        let lineCountIsExact = (singleLineText || textConfig.noWrap
            || wptUnbreakableRun || broken.preBroken) && !uprightPlans
        let renderedLines = LineBoxMetrics.renderedLineCount(
            displayText, clampLimit: textConfig.lineClampLimit)
        // Wave 55 (lane L1, NB-ios) — the line box this run lays out on:
        // `effectiveLineHeight` VERBATIM for every declared / calibrated run;
        // for a declared `normal` under WPT capture with an exact line count
        // in a horizontal run, Blink's ROUNDED box (CSS 2.1 §10.8.1 — see
        // NormalLineBox for the rule and its guards); else nil as before.
        // It feeds the leading split and the pin, so it is bound here, after
        // the exactness it depends on.
        let usedLineHeight = NormalLineBox.usedLineHeight(
            effective: effectiveLineHeight,
            declaredNormal: textConfig.lineHeightIsNormal,
            // An under-counted pin would pull the next sibling up a line.
            lineCountIsExact: lineCountIsExact && !broken.reWraps,
            wptCapture: wptCaptureMode,
            // css-writing-modes-4 §7: the line-count proxy is horizontal-only
            // (plan D22 — hyphens-vertical-001's run is declined).
            horizontalWritingMode: horizontalWritingMode,
            fontSizePx: textConfig.fontSize ?? 16,
            design: textConfig.fontDesign,
            faceName: textConfig.fontFaceName)
        // Wave 56 (lane L18) — raised / lowered members make their own line
        // box taller (ShiftedSpanLineGrowth; CSS 2.1 §10.8.1). [] for every
        // run without a sup / sub member, i.e. the pin below is unchanged.
        // Wave 59 (L7): in any face, and on the line of a `normal` too.
        let lineGrowth = ShiftedSpanLineGrowth.perLine(
            displayText: displayText, original: rawText, spans: inlineSpans,
            fontSizePx: textConfig.fontSize ?? 16,
            lineHeightPx: usedLineHeight,
            // A number is inherited as a factor; undeclared is the reference's
            // unitless 1.25, a length is inherited as is. `normal` comes from
            // the font size of the member as well.
            lineHeightScales: textConfig.lineHeight == nil || textConfig.lineHeightIsNumber
                || textConfig.lineHeightIsNormal,
            face: inlineSpans == nil ? .inter
                : .of(name: textConfig.fontFaceName, design: textConfig.fontDesign))
        // Fidelity wave 3 — CSS line-box leading split (CSS 2.1 §10.8):
        // `spacing` makes each line ADVANCE exactly line-height px;
        // `halfLeading` restores the band above the first / below the
        // last line that browsers paint and SwiftUI's between-lines-only
        // `.lineSpacing` dropped (IH_LineHeight band-sits-high channel).
        // Both are 0 when the used line-height is nil.
        // Wave 60: with boxes on the lines every line has its own height (LineRows).
        let lineRows = LineRows.of(spans: inlineSpans, edges: lineGrowth, lineCount: renderedLines,
                                   strut: lineStrut(usedLineHeight),
                                   phase: linePhase.flatMap { lineCountIsExact && displayText.contains("\n") ? $0 : nil },
                                   hasLowLine: LineRows.hasLowLine(displayText, original: rawText, spans: inlineSpans))
        let ruled = LineBoxMetrics.leading(lineHeightPx: usedLineHeight,
                                             fontSizePx: textConfig.fontSize ?? 16,
                                             design: textConfig.fontDesign,
                                             // wave-47 Z4: the leading splits
                                             // around the RENDERED face — the
                                             // document @font-face when one
                                             // is declared (see
                                             // LineBoxMetrics.contentHeight).
                                             faceName: textConfig.fontFaceName)
        let leading = lineRows == nil ? ruled : (spacing: 0, halfLeading: 0)
        let pinnedBoxHeight = LineBoxMetrics.pinnedBoxHeight(
            lineHeightPx: usedLineHeight,
            // `line-clamp` truncates the block to N line boxes (css-overflow-4
            // §5) — the `.lineLimit` below is what TextKit obeys, so the pin
            // must count the same lines it renders, not the pre-broken string.
            lineCount: renderedLines,
            lineCountIsExact: lineCountIsExact,
            wptCapture: wptCaptureMode)
            .map { (linePhase == nil ? lineRows?.height : nil) ?? $0 + ShiftedSpanLineGrowth.total(lineGrowth, lineCount: renderedLines) }
        // Applier campaign (sub-natural line-height placement) — the
        // signed-half-leading compensation for L < natural content
        // height (LineBoxMetrics.subNaturalOffset header for the full
        // model). Gated OFF for every PINNED box: there the frame is
        // compressed to exactly N × L and the `.center` alignment already
        // overflows the glyph band evenly above/below — i.e. the browser's
        // negative-half-leading placement — so adding the offset would
        // double-shift those calibrated captures. Every other path (the
        // whole product renderer) keeps the frame uncompressed at natural
        // height and needs the explicit translation. 0 whenever L ≥ natural.
        // (Wave 30: the gate reads the PIN instead of `wptCaptureMode &&
        // singleLineText` — the pin is a strict superset of that condition,
        // so the single-line captures keep the identical zero.)
        let subNaturalShift: CGFloat = pinnedBoxHeight != nil
            ? 0
            : LineBoxMetrics.subNaturalOffset(lineHeightPx: effectiveLineHeight,
                                              fontSizePx: textConfig.fontSize ?? 16,
                                              design: textConfig.fontDesign,
                                              // wave-47 Z4: same rendered-face
                                              // basis as `leading` above.
                                              faceName: textConfig.fontFaceName)
        // Multi-line sub-natural line boxes stay UNCOMPRESSED: SwiftUI's
        // `.lineSpacing` cannot go negative, so the per-line ADVANCE
        // remains the natural content height while a browser advances
        // exactly L — only the first-line placement is compensated.
        // Honest limitation, surfaced once per process (repo no-silent-
        // fallthrough rule; same vehicle as the soft-wrap breadcrumb).
        let _ = (subNaturalShift < 0 && displayText.contains("\n"))
            && PropertyTracker.logOnce(
                key: "line-height:sub-natural-multiline",
                message: "sub-natural line-height on multi-line text: " +
                    "placement compensated, advance stays natural " +
                    "(SwiftUI lineSpacing cannot be negative)")
        // Wave 47 (lane Z6): the styled-span split, or the plain run —
        // `styledSpanText` is `wordSpacedText` verbatim when no spans
        // ride (every pre-wave-47 caller). The outer `.font(font)` still
        // paints every un-styled segment; a styled segment's own
        // `.font(...)` wins for its range (nearest-modifier rule).
        let textView = styledSpanText(displayText, gaps: justifiedGaps, rows: lineRows)
            .font(font)
        // Wave 57 (L4 U6) — known lines closer together than the face is tall.
        // Spans, decorations and clamps address the run as one text: they stay.
        let tightLines = pinnedBoxHeight == nil || inlineSpans != nil || clipTextGradient != nil
            || !decorationRequests.isEmpty || textConfig.lineClampLimit != nil
            ? nil
            : TightLineStack.lines(
                of: displayText, exactLines: broken.preBroken && !broken.reWraps,
                lineHeight: usedLineHeight,
                naturalHeight: LineBoxMetrics.contentHeight(
                    fontSizePx: textConfig.fontSize ?? 16, design: textConfig.fontDesign,
                    faceName: textConfig.fontFaceName))
        // Wave 59 (L7) — the row of the first line in a pinned box; the other
        // placements above count their own rows.
        let baselineTarget: CGFloat? = pinnedBoxHeight == nil || !horizontalWritingMode
            || verticalUprightStack != nil || tightLines != nil
            ? nil
            : usedLineHeight.map {
                LineBaseline.target(
                    fontSizePx: textConfig.fontSize ?? 16, lineHeightPx: $0,
                    growth: lineGrowth.first,
                    face: .of(name: textConfig.fontFaceName, design: textConfig.fontDesign))
            }
        // SwiftUI's `.foregroundStyle` accepts ANY ShapeStyle including
        // LinearGradient, so when bg-clip:text is on we replace the
        // foreground colour with the gradient.
        return Group {
            // Wave 35 (lane B5) — the UPRIGHT vertical run. Glyphs stand up
            // and stack DOWN each line; lines stack across the block axis.
            // The layout plans at MEASURE time (the wrap budget is the
            // block-axis proposal) and places the `fallback` slot — the two
            // frozen branches below, verbatim — whenever it declines, so a
            // run this gate admits can never render WORSE than before.
            if let stack = verticalUprightStack {
                // Wave 52 L8 (M-C): the §7.3.1 fallback budget rides in as
                // the layout's override; a bounded proposal still wins.
                VerticalUprightTextFlow(text: displayText, stack: stack,
                                        budgetOverridePx: verticalUprightBudgetPx,
                                        metrics: verticalUprightMetrics) {
                    if let g = clipTextGradient {
                        textView.foregroundStyle(g)
                    } else {
                        textView.foregroundColor(resolvedColor)
                    }
                } glyph: { slot in
                    // One code point, styled exactly like the run it came
                    // from. `wordSpacedText` is identity on a single glyph
                    // (there is no separator to space) but is used anyway so
                    // the two paths build their `Text` the same way.
                    let g = wordSpacedText(slot).font(font)
                    if let grad = clipTextGradient {
                        g.foregroundStyle(grad)
                    } else {
                        g.foregroundColor(resolvedColor)
                    }
                }
            } else if let g = clipTextGradient {
                textView.foregroundStyle(g)
            } else if let tightLines, let height = usedLineHeight {
                TightLineStack(lines: tightLines, lineHeight: height, align: textConfig.textAlign) {
                    wordSpacedText($0).font(font).foregroundColor(resolvedColor)
                }
            } else {
                textView.foregroundColor(textConfig.glyphInk?.fill.map(GlyphInk.color) ?? resolvedColor)
            }
        }
            // Lane IOS wave 5 (finding 1) — suppress the box-level
            // `.textCase` environment for this label's own Text: the
            // transform is already folded into the STRING above (so the
            // greedy measurement saw the rendered glyphs), and letting
            // the environment re-case the run would leave nothing for
            // measure/render to disagree on only by accident. Innermost
            // environment write wins over TypographyApplier's
            // TextCaseMod; an INHERITED text-transform still reaches
            // this label through the merged property list → TextConfig,
            // so no declared transform is ever dropped.
            .textCase(nil)
            // Wave-5 gate follow-up (decoration ownership) — suppress
            // the PLATFORM built-in underline/strikethrough on this
            // label's own Text when (and only when) the owned overlay
            // below draws them: the built-ins are ~1px lines at
            // platform offsets (the device gate measured Underline
            // 0.809 / UnderOver 0.740 / Triple 0.737 against Chromium's
            // 2px bands) and double-drawing would smear both. The
            // box-level UnderlineMod/StrikethroughMod (TypographyApplier)
            // still fire from the SAME aggregate flags — the innermost
            // `.underline(false)`/`.strikethrough(false)` here wins for
            // this Text only. Non-label Text paths (list markers, an
            // ANCESTOR's propagated decoration reaching a child label
            // whose own flags are false) keep the built-ins — CSS
            // decoration propagation (css-text-decor-3 §2.1) still
            // rides the box-level modifier for them.
            // Wave 22 (B-RC4b): the gate reads the RESOLVED request list
            // (overlayOwns) instead of this component's own flags, so a
            // merged run that inherited an ancestor's underline silences
            // the built-in too. With no merged wire the predicate is
            // identical to the component's own flags.
            .modifier(OwnedDecorationSuppressor(
                underline: overlayOwns(.underline),
                strikethrough: overlayOwns(.lineThrough)))
            // Fidelity wave 2 — text-shadow paints behind the GLYPHS
            // (css-text-decor-3 §4), so the `.shadow` chain attaches
            // right here on the text, before any frame/background can
            // widen the shadow caster. One call per CSS layer; SwiftUI
            // radius is the gaussian σ ≈ CSS blur-radius / 2.
            .modifier(GlyphShadows(layers: textConfig.shadows))
            // Lane IOS wave 5 (finding 4) + wave-5 gate follow-up —
            // `text-decoration-line` (css-text-decor-3 §2.1). The owned
            // decoration pass: one DecorationLineCanvas per rendered line
            // per declared line (underline / overline / line-through):
            // width = the line's measured advance (the SAME measurer the
            // greedy fit test used), rows and thickness =
            // DecorationLineRules. Attached HERE —
            // before padding/frame modifiers — so the overlay's
            // coordinate space is the text's own bounds, and painted
            // AFTER the glyphs like the browser's decoration paint
            // order (over-position lines paint over ink).
            // Wave 58 (lane L12): the outline lies over the letters, under a
            // line-through.
            .overlay(alignment: .topLeading) {
                glyphOutline(displayText: displayText, lineSpacing: leading.spacing)
            }
            .overlay(alignment: .topLeading) {
                decorationOverlay(displayText: displayText,
                                  lineSpacing: leading.spacing,
                                  lineGrowth: lineGrowth, rows: lineRows, gaps: justifiedGaps)
            }
            .modifier(UnseenLetters(isOn: isInCopy && !lineAtoms.isEmpty))
            .overlay(alignment: .topLeading) {
                if let lineRows, !lineAtoms.isEmpty { atomLayer(displayText: displayText, rows: lineRows, gaps: justifiedGaps) }
            }
            // Wave 58 (L14 U5) — same space as the decorations, under the glyphs.
            .background(alignment: .topLeading) {
                if !isInCopy { fragments?.behind(
                    lines: tightLines ?? displayText.components(separatedBy: "\n"),
                    font: measurementUIFont, lineSpacing: leading.spacing,
                    lineHeight: tightLines == nil ? nil : usedLineHeight, align: textConfig.textAlign,
                    measure: GreedyLineBreaker.measurer(
                        font: measurementUIFont, letterSpacingPx: textConfig.letterSpacing,
                        wordSpacingPx: textConfig.wordSpacingPx, scriptFallback: wptCaptureMode)) }
            }
            .background(alignment: .topLeading) {
                if !paintedBoxes.isEmpty, !isInCopy {
                    memberBoxLayer(displayText: displayText, lineSpacing: leading.spacing, rows: lineRows, gaps: justifiedGaps)
                }
            }
            .modifier(HiddenFromBackdrop(isActive: fragments?.backdrop != nil || memberBoxes.contains { $0.backdrop != nil }))
            .multilineTextAlignment(textConfig.textAlign)
            // No hard line cap — let the text wrap to fit the available
            // width and rely on the parent box's height to clip overflow.
            // SwiftUI by default truncates at one line when the layout
            // pass can't determine a height; the `.fixedSize(vertical:)`
            // tells the layout to grow vertically as needed instead, so
            // wrapping behaves like web's natural overflow on
            // placeholder-only fixtures (Typography_TextShadow_*,
            // Typography_FontWeight_Boundary_1000 etc.).
            //
            // Fidelity wave 2 — horizontal is `noWrap` when white-space/
            // text-wrap declared nowrap (css-text-4 §5.1): the run lays
            // out on ONE line at full intrinsic width, overflowing the
            // box to the right exactly like the web reference
            // (Typography_C20/C21 previously wrapped to 2 lines).
            // Wave 19 — honor line-clamp's cap (css-overflow-4 §5) when
            // one is configured: this inner .lineLimit is the one SwiftUI
            // consults (innermost wins over TypographyApplier's outer
            // LineLimitMod, which the wave-19 skeptic proved inert here).
            // nil = no clamp = the historical unlimited wrap.
            .lineLimit(textConfig.lineClampLimit)
            // Wave 21 (B-RC7): OR in the WPT unbreakable-run gate — see
            // the wptUnbreakableRun declaration above for the contract.
            // Wave 37 (lane W7): OR in the overlong-word gate — same
            // contract, per-WORD instead of per-run.
            // Wave 58: OR a justified run, whose lines are exactly full.
            .fixedSize(horizontal: textConfig.noWrap || wptUnbreakableRun
                        || wptOverlongPreBrokenRun || !justifiedGaps.isEmpty,
                       vertical: true)
            // Fidelity wave 3 — first/last half-leading (CSS 2.1
            // §10.8.1): browsers centre each line's glyphs inside a
            // line box `line-height` tall, so half the leading paints
            // ABOVE the first line and BELOW the last. Adding it as
            // real vertical padding (a) grows an auto-height multi-line
            // box to exactly N × line-height like the web reference and
            // (b) keeps the single-line case byte-identical — content
            // + 2 × half-leading = line-height, the same box the
            // minHeight frame below already produced (glyphs were
            // already centred in it). Zero when no line-height set.
            .padding(.vertical, leading.halfLeading)
            // CSS `line-height` — total line-box height. SwiftUI's
            // `.lineSpacing` adds EXTRA between lines, which is invisible
            // for a single-line placeholder. Force the text frame to be
            // at least `lineHeight` tall so the surrounding box grows
            // to match web/Android's line-box height (e.g. font-size 14
            // + line-height 2 = 28px text box, not the bare 14px iOS
            // would otherwise allocate).
            //
            // fillWidth (fidelity wave 1): `maxWidth: .infinity` accepts
            // the parent's proposal so text-align has room to act; the
            // frame's horizontal alignment mirrors the CSS keyword
            // (right → trailing, center → center).
            //
            // Fidelity wave 2 — minHeight is nil (NOT 0) when the IR set
            // no line-height. Passing 0 made this frame ADOPT the parent
            // height proposal (FrameLayout: a constrained axis clamps
            // the proposal, not the child), so in a fixed-height box
            // shorter than the wrapped text the frame shrank to the
            // proposal and the `.center` alignment spilled glyphs ABOVE
            // the box top — impossible in CSS block flow (Typography_C04
            // /C19, Spacing_C08). The trailing `.fixedSize(vertical:)`
            // pins the frame at its ideal (text) height so overflow now
            // hangs BELOW the box like web/Android; `.center` remains
            // only for the single-line half-leading case where the
            // line box (minHeight) exceeds the glyph height.
            .frame(maxWidth: fillWidth ? .infinity : nil,
                   // Wave 30 — a PINNED box sets the floor at its own N × L
                   // (a 2-line pinned run must not floor at one line box);
                   // unpinned keeps the single-line-box floor it always had.
                   minHeight: pinnedBoxHeight ?? effectiveLineHeight,
                   // Round 4 — in composed WPT capture, CAP the box to
                   // exactly N ref line boxes (glyphs overflow like the
                   // browser's line-height:18) so forced-Inter bars stop
                   // drifting; every other path keeps the floor-only frame
                   // (maxHeight nil) so nothing is clipped. Wave 30 widened
                   // the cap from "single-line run" to "known line count" —
                   // see pinnedBoxHeight above; at N = 1 it is the identical
                   // number the Round-4 expression produced.
                   maxHeight: pinnedBoxHeight,
                   alignment: Alignment(horizontal: fillHorizontal,
                                        vertical: .center))
            .fixedSize(horizontal: false, vertical: true)
            // Fidelity wave 3 — line ADVANCE = line-height exactly.
            // The extra between-lines space is `line-height − content
            // area height` (ascent + descent of the rendered face), NOT
            // `line-height − font-size` as before: font-size undershoots
            // the content area by ~21% of an em for Inter, so every
            // advance overshot the browser's by that difference while
            // the box total still came out short (no first/last band).
            .lineSpacing(leading.spacing)
            // Applier campaign (sub-natural line-height placement) —
            // translate the glyph run (plus its owned decoration
            // overlay, attached above so it rides along) UP by the
            // signed half-leading when L < natural. `.offset` is the
            // same out-of-flow-safe vehicle BlockLabel uses: a pure
            // render translation that never re-enters layout, so the
            // line BOX stays uncompressed at natural height and only
            // the PAINT position matches the browser's negative-half-
            // leading model (web inkTop = 8 + (L − natural)/2, pixel-
            // verified). Exactly 0 for every L ≥ natural render —
            // byte-stable for the whole non-sub-natural corpus.
            .offset(x: -hangingLead, y: subNaturalShift)
            .modifier(LineBaselineModifier(target: baselineTarget))
            // CSS `text-indent` — push the text right by the indent
            // amount. SwiftUI lacks a first-line-only API, so we use
            // leading padding which inherits to wrapped lines too. For
            // the placeholder fixture set (mostly single-line) this
            // matches web/Android pixel-for-pixel; multi-line cases
            // diverge but no fixture exercises that today.
            .padding(.leading, textConfig.textIndentPx ?? 0)
            // TITAN Round 4 (GAP 1, height half) — the 4px label breathing
            // room drops to 0 in WPT capture so a text bar is exactly one
            // line box tall, matching the browser-ref's native `<p>` (which
            // has no such inset). Mirrors web's composed-mode `padding: 0`
            // on PlaceholderContent. Every non-WPT path keeps the 4px, so
            // the product renderer + 327-pair baseline are byte-identical.
            .padding(wptCaptureMode ? 0 : 4)
            // Wave 58 (L7 U8) — a table column is no wider than its text.
            .modifier(CalcHeightCells.ColumnText(advance: columnAdvance(displayText)))
            // Wave 60: `text-box-trim` (TextBoxTrim).
            .padding(.top, -(textConfig.boxTrim?.over ?? 0))
            .padding(.bottom, -(textConfig.boxTrim?.under ?? 0))
    }

    /// The exact width of `text` in a generated box of CalcHeightCells, nil anywhere else.
    private func columnAdvance(_ text: String) -> CGFloat? {
        guard wptCaptureMode, CalcHeightCells.isGenerated(name) else { return nil }
        let measure = GreedyLineBreaker.measurer(font: measurementUIFont, letterSpacingPx: textConfig.letterSpacing,
                                                 wordSpacingPx: textConfig.wordSpacingPx)
        return measure(text)
    }

    /// Horizontal frame alignment mirroring the CSS text-align keyword.
    /// Leading when not filling (identity — the frame hugs the text).
    private var fillHorizontal: HorizontalAlignment {
        guard fillWidth else { return .leading }
        switch textConfig.textAlign {
        case .center:   return .center
        case .trailing: return .trailing
        case .leading:  return .leading
        }
    }

    // Wave 47 (lane Z6) — the face build, parameterized by config so a
    // STYLED SEGMENT (a member font-size/weight/italic override) resolves
    // through the EXACT same ladder the paragraph face uses (declared
    // @font-face → §5.2 Inter face pick → system design → weight/italic
    // synthesis). `font` below keeps the historic property shape.
    private func labelFont(for textConfig: TextConfig) -> Font {
        // Build via `.system(size:design:)` so generic-family signals
        // (`font-family: serif/monospace/ui-rounded`) survive — placing
        // `.font(...)` directly on Text overrides any container-level
        // font, so the design has to be baked in here. See TextConfig
        // header for the full chain.
        //
        // Placeholder default size = 16pt to mirror the web browser's
        // inherited body default (16px). The web placeholder
        // (`PlaceholderContent` in `ComponentRenderer.tsx`) sets no
        // explicit font-size and therefore renders at the harness body's
        // size, which CapturePage doesn't override → 16px. Previously this
        // path defaulted to 11pt, leaving placeholder boxes ~30% smaller
        // than their web counterparts on every placeholder-only fixture
        // without an explicit `font-size` (Card_Complete, Input_Field,
        // Outline_Solid, Shadow_Simple, Neumorphic_Light, Tag_Chip, …).
        // Box dimensions follow text size for `width: fit-content` /
        // `wrapContentSize` containers, so the 11→16 bump propagates to
        // overall component geometry, which is what SSIM is comparing.
        // Use bundled Inter as the default placeholder face (cross-platform
        // parity with the Android InterFontFamily and the web @font-face
        // declaration). Only fall back to the system font when the CSS
        // explicitly requested a generic-family signal (.serif / .mono /
        // .rounded) — those paths legitimately want SF Pro variants.
        let size = textConfig.fontSize ?? 16
        var f: Font
        // Lane IOS-TEXT fix 5 — when the §5.2 face pick lands, the
        // weight is BAKED into the concrete face and `.weight()` must
        // not run (it would hand the pick back to CoreText's heuristic).
        var weightBaked = false
        // Wave 6 (font-style oblique) — remember the concrete Inter face
        // name so the synthetic-italic branch below can rebuild it as a
        // matrix-skewed UIFont (SwiftUI's `.italic()` can't slant a
        // family that ships no italic face — it silently no-ops).
        var interFaceName: String? = nil
        // wave-35 lane B2 — a face this DOCUMENT declared via `@font-face`
        // outranks everything below it. css-fonts-4 §5 consults the document's
        // own font database before any system or generic face, so a test
        // saying `@font-face { font-family: test; src: url(Lin.woff) }` plus
        // `font: 36px test` must shape with THAT file — the bundled-Inter
        // default under it is what made css-text/boundary-shaping's "fi"
        // ligature assertions unobservable on iOS. `fontFaceName` is the
        // PostScript name CoreText reported at registration (StyleBuilder set
        // it via DocumentFontRegistry); nil for every face-free document, so
        // the Inter/system branches below are untouched in the normal case.
        if let declaredFace = textConfig.fontFaceName {
            f = SystemUiLine.font(name: declaredFace, size: size, textSize: dynamicTypeSize,
                                  weight: textConfig.fontWeightNumeric, otherLetters: otherLettersFace(textConfig))
            // Wave 60: the system face comes in its weight.
            weightBaked = declaredFace == SystemUiLine.faceName && textConfig.fontWeightNumeric != nil
                || InstalledNamedFonts.isBoldAlready(declaredFace, for: textConfig.fontWeightNumeric)
            // Weight is NOT baked: the declared file provides one concrete
            // face, so a `font-weight` on the element still has to be applied
            // by CoreText's synthesis path below — the same treatment the
            // legacy `.custom("Inter")` branch gets. `interFaceName` stays nil
            // on purpose, which routes an italic request to `.italic()` rather
            // than the fixed Inter shear: a declared family MAY ship a real
            // italic face (a second @font-face with `font-style: italic`), and
            // shearing over a real italic would be a visible lie.
        } else if textConfig.fontDesign == .default {
            // css-fonts-4 §5.2 concrete-face selection over the installed
            // Inter faces (Regular/Medium/Bold/Black in the harness):
            // CoreText's `.weight()` nearest-face heuristic rounds DOWN
            // at 600/800 (FontWeight_800 rendered Bold-visual) while
            // Chromium and Compose select the next face UP — §5.2's
            // ">500: heavier weights first, ascending" clause.
            if let n = textConfig.fontWeightNumeric,
               let face = FontFaceMatcher.faceName(family: "Inter",
                                                   desiredWeight: n) {
                f = .css(face, size: size, textSize: dynamicTypeSize)
                weightBaked = true
                interFaceName = face
            } else {
                // No numeric weight / family not registered (unit-test
                // bundle) → the legacy Regular + `.weight()` path.
                f = .css("Inter", size: size, textSize: dynamicTypeSize)
                interFaceName = "Inter"
            }
        } else {
            f = Font.system(size: size, design: textConfig.fontDesign)
        }
        if !weightBaked, let w = textConfig.fontWeight { f = f.weight(w) }
        if textConfig.fontItalic {
            // Wave 6 (font-style oblique) — the bundled Inter family ships
            // roman faces only, so `.italic()`'s symbolic-trait lookup
            // finds nothing and silently no-ops: the wave-6 iOS captures
            // rendered plain `italic` fully upright while web and Android
            // both SYNTHESIZED a slant. Mirror their font synthesis
            // (css-fonts-4 §2.8.2, font-synthesis-style) with the same fixed
            // matrix shear both use (Skia textSkewX -0.25 ≈ 14deg).
            // Guard: only when the resolved face carries the final weight
            // (weightBaked, or no weight requested) — a UIFont-backed
            // Font can't take the `.weight()` chain applied above.
            if let name = interFaceName,
               textConfig.fontWeight == nil || weightBaked,
               let base = UIFont(name: name, size: size) {
                // CTFont-backed Font keeps the descriptor matrix alive
                // through SwiftUI's Text layout (Font.init(_: CTFont)).
                f = Font(Self.syntheticObliqueUIFont(base) as CTFont)
            } else if let slanted = SlantedFace.synthetic(textConfig, size: size) {
                // Wave 60: a declared face without an italic one, a `monospace` token in a code block.
                f = Font(slanted as CTFont)
            } else {
                // SF system designs DO carry real italic faces, and the
                // unit-test bundle (Inter unregistered) keeps the legacy
                // behavior — `.italic()` works or degrades exactly as
                // before, never worse than the pre-fix render.
                f = f.italic()
            }
        }
        // Fidelity wave 2 — `font-variant-caps: small-caps` composes on
        // the label's own font. The box-level FontMod can't reach this
        // Text (a direct `.font` wins over container fonts, Apple docs),
        // so the caps variant must be baked in here (Typography_C06).
        // Wave 60: only `all-small-caps` changes the capitals (css-fonts-4 §6.6).
        // Wave 60: with features the drawn face is the measured one.
        if !textConfig.features.isEmpty { f = Font(measurementFont(for: textConfig) as CTFont) }
        if textConfig.smallCaps { f = textConfig.smallCapitals ? f.smallCaps() : f.lowercaseSmallCaps() }
        // Wave 55 (lane L5, U3-ios) — css-fonts-4 `font-variant-numeric:
        // tabular-nums` composes here for the same reason: SwiftUI's
        // `Font.monospacedDigit()` (iOS 15+) selects fixed-width digits —
        // the font's `tnum` (FontVariantNumericApplier; TextConfig field).
        if textConfig.tabularNums { f = f.monospacedDigit() }
        return f
    }

    /// The label's own face — the parameterized build over its config.
    private var font: Font { labelFont(for: textConfig) }

    // MARK: - Lane IOS-TEXT helpers

    /// The UIKit twin of `font` above — the EXACT face the label renders
    /// with, used by the greedy pre-break's measurement lane so fit
    /// tests and rendering share one set of glyph advances (fix 1).
    /// The second face, for a text that needs one.
    private func otherLettersFace(_ config: TextConfig) -> String? {
        guard MemberBidi.hasRightToLeft(rawText ?? ""), let face = config.otherLettersFace else { return nil }
        // A bold member of a regular line has the bold face of the same family.
        guard (config.fontWeightNumeric ?? 400) >= 600, let font = UIFont(name: face, size: 16) else { return face }
        let traits = font.fontDescriptor.symbolicTraits.union(.traitBold)
        return font.fontDescriptor.withSymbolicTraits(traits).map { UIFont(descriptor: $0, size: 16).fontName } ?? face
    }

    /// Wave 60: `text-underline-position: under` counts from the lower edge of the letters.
    private var usedUnderlineOffset: CGFloat? {
        guard textConfig.underlineUnder, horizontalWritingMode else { return textConfig.underlineOffsetPx }
        return (-measurementUIFont.descender).rounded() + (textConfig.underlineOffsetPx ?? 0)
    }

    private var measurementUIFont: UIFont { measurementFont(for: textConfig) }

    /// The one-line advance of a string of this label in the paragraph's face;
    /// with `faces`, every marked stretch in its own (wave 58, FaceMarks).
    func lineMeasurer(_ faces: FaceMarks?) -> (String) -> CGFloat {
        let measure = { (font: UIFont) in
            GreedyLineBreaker.measurer(font: font, letterSpacingPx: textConfig.letterSpacing,
                                       wordSpacingPx: textConfig.wordSpacingPx,
                                       scriptFallback: wptCaptureMode)
        }
        let plain = measure(measurementUIFont)
        let spaces = textConfig.autoSpace
        let share: CGFloat = AutoSpace.share * (textConfig.fontSize ?? 16)
        let unpaired = NoPairKerning.isAsked(textConfig.features) ? measurementUIFont : nil
        let base: (String) -> CGFloat = spaces == nil && unpaired == nil ? plain : { text in
            let back: CGFloat = unpaired.map { font in NoPairKerning.gaps(text, font: font).reduce(0) { $0 + $1.px } } ?? 0
            return plain(text) + CGFloat(spaces?.places(text).count ?? 0) * share + back
        }
        guard let faces else { return base }
        return { marked in
            var total: CGFloat = 0
            for piece in faces.pieces(marked) {
                total += piece.extra
                guard let face = piece.face else { total += base(piece.text); continue }
                total += memberMeasurer(face)(piece.text)
            }
            return total
        }
    }

    /// The advances of a folded member: its face and its letter spacing (wave 60).
    private func memberMeasurer(_ style: InlineSpanRing.Style) -> (String) -> CGFloat {
        let config = segmentConfig(for: style)
        return GreedyLineBreaker.measurer(font: measurementFont(for: config), letterSpacingPx: config.letterSpacing,
                                          wordSpacingPx: config.wordSpacingPx, scriptFallback: wptCaptureMode)
    }

    /// Wave 58 (L27) — the lines this label's text has in a box `width` wide:
    /// the string rewrites and the fold of `body`, for a caller that needs them
    /// before it builds the label (MulticolTextColumns).
    func lines(at width: CGFloat, clamp: GreedyLineBreaker.Clamp?) -> [String] {
        let cased = TextTransformApplier.renderString(
            rawText ?? name, textCase: textConfig.textCase, capitalize: textConfig.capitalizeWords)
        let locale = AutoHyphenation.localeTag(textConfig.hyphensMode, lang)
            .flatMap { AutoHyphenation.locale(for: $0) }
        return GreedyLineBreaker.lines(
            text: SoftHyphenPolicy.displayString(cased, mode: textConfig.hyphensMode),
            maxWidth: width,
            measure: GreedyLineBreaker.measurer(
                font: measurementUIFont, letterSpacingPx: textConfig.letterSpacing,
                wordSpacingPx: textConfig.wordSpacingPx, scriptFallback: wptCaptureMode),
            hyphenate: locale.map { loc in { AutoHyphenation.breakOffsets(in: $0, locale: loc) } },
            hyphenChar: textConfig.hyphenateCharacter ?? AutoHyphenation.defaultHyphenCharacter,
            clamp: clamp, hanging: textConfig.hanging, keepAll: textConfig.keepAll,
            anywhere: wptCaptureMode ? textConfig.anyBreak : AnyBreak())
    }

    /// Wave 59 (L9) — the least and the one-line width of this label's text
    /// (TableCellExtents).
    /// Wave 60: `text-indent` on the first line alone (FirstLineIndent).
    func indentingFirstLine() -> PlaceholderLabel {
        guard FirstLineIndent.applies(px: textConfig.textIndentPx, capture: wptCaptureMode,
                                      line: extents().line, room: wrapWidth, isCut: rawText?.contains("\n") == true) else { return self }
        var out = self
        var config = textConfig
        config.textIndentPx = nil
        out.inlineSpans = FirstLineIndent.spans(inlineSpans, px: textConfig.textIndentPx ?? 0)
        out.textConfig = config
        return out
    }

    /// The width of one line whose tabs go to their stops.
    private func tabbedWidth(_ line: String, _ measure: (String) -> CGFloat) -> CGFloat {
        guard textConfig.preservesSpaces, let tabbed = TabStops.expanded(line, size: textConfig.tabSize, measure: measure)
        else { return measure(line) }
        return measure(tabbed.text) + tabbed.gaps.values.reduce(0, +)
    }

    func extents() -> TableFittedColumns.Want {
        let cased = TextTransformApplier.renderString(
            rawText ?? name, textCase: textConfig.textCase, capitalize: textConfig.capitalizeWords)
        let shown = SoftHyphenPolicy.displayString(cased, mode: textConfig.hyphensMode)
        let faces = FaceMarks(text: shown, original: rawText, spans: inlineSpans)
        let measure = lineMeasurer(faces)
        let marked = faces?.text ?? shown
        let widest = { (pieces: [String]) in Double(pieces.map { tabbedWidth($0, measure) }.max() ?? 0) }
        let line = widest(marked.components(separatedBy: "\n")) + Double(textConfig.textIndentPx ?? 0)
        guard !textConfig.noWrap else { return .init(least: line, line: line) }
        let hyphen = textConfig.hyphenateCharacter ?? AutoHyphenation.defaultHyphenCharacter
        // Without a model of its breaks the words between spaces are the pieces.
        let modelled = textConfig.preservesSpaces ? nil
            : MinContentText.lines(text: marked, hyphenChar: hyphen, measure: measure)
        let least = textConfig.anyBreak.leastPieces(marked) ?? modelled
            ?? marked.split(whereSeparator: \.isWhitespace).map(String.init)
        return .init(least: min(widest(least), line), line: line)
    }

    /// The same build over any config: a folded member's segment has its own
    /// size, weight or slant (wave 57, lane L3).
    private func measurementFont(for config: TextConfig) -> UIFont {
        // Wave 60: small capitals are narrower than the letters they replace.
        let plain = FaceFeatures.applied(plainMeasurementFont(for: config), config.features)
        return config.smallCaps ? MemberFace.smallCaps(plain, capitals: config.smallCapitals) : plain
    }

    private func plainMeasurementFont(for config: TextConfig) -> UIFont {
        // Same 16pt web-body default as `font`.
        let size = config.fontSize ?? 16
        // wave-47 lane Z4 (SEAM 2 of the monospace pin) — the document
        // @font-face branch, mirroring `font`'s own declaredFace-first order.
        // Without it a face-bearing document MEASURED with Inter/SF while the
        // label PAINTED the declared file: under the wave-46 Y7 pin pilot the
        // greedy pre-break and the line grid ran on SF Mono metrics (ascent
        // 1980/2048) while DejaVu (1901/2048) painted, sitting every glyph
        // run ~3px low and regressing hyphens-auto-inline-010 0.9528→0.9406.
        // UIFont(name:) resolves the PostScript name CoreText reported at
        // registration; a stale/unresolvable name falls through to the
        // legacy branches — never a measurement the render can't share.
        if let declaredFace = config.fontFaceName,
           let f = SystemUiLine.uiFont(name: declaredFace, size: size, weight: config.fontWeightNumeric,
                                       otherLetters: otherLettersFace(config)) {
            // Italic mirror of `font`'s declared-face arm: there
            // `interFaceName` stays nil so `.italic()` runs a symbolic-trait
            // lookup that no-ops when the family ships no italic — same
            // probe here, upright fallback, never the synthetic shear the
            // render doesn't paint for declared faces.
            if config.fontItalic, declaredFace == SystemUiLine.faceName, let italic = SystemUiLine.italic(f) { return italic }
            if config.fontItalic, let slanted = SlantedFace.synthetic(config, size: size) { return slanted }
            if config.fontItalic,
               let italicDesc = f.fontDescriptor.withSymbolicTraits(
                    f.fontDescriptor.symbolicTraits.union(.traitItalic)) {
                return UIFont(descriptor: italicDesc, size: size)
            }
            // Element `font-weight` on a declared face rides `.weight()`'s
            // CoreText synthesis at render time (see `font`); synthetic
            // emboldening thickens strokes without moving advances, and the
            // wall's only bold-bearing document faces are monospace (equal
            // advances by construction), so the base face is the honest
            // measuring stand-in until a real weight-matched pick is funded.
            return f
        }
        if config.fontDesign == .default {
            // §5.2 face pick first (fix 5), mirroring `font` exactly.
            if let n = config.fontWeightNumeric,
               let face = FontFaceMatcher.faceName(family: "Inter",
                                                   desiredWeight: n),
               let f = UIFont(name: face, size: size) {
                return f
            }
            // Regular Inter when registered (harness app process).
            if let f = UIFont(name: "Inter", size: size) { return f }
        }
        // System fallback: weight + generic-family design mapped onto
        // the SF descriptor — the same face `Font.system(size:design:)`
        // resolves to, so measurement still matches rendering.
        var f = UIFont.systemFont(ofSize: size,
                                  weight: Self.uiKitWeight(config.fontWeight))
        if let d = Self.uiKitDesign(config.fontDesign),
           let desc = f.fontDescriptor.withDesign(d) {
            f = UIFont(descriptor: desc, size: size)
        }
        // Wave 6 — italic composes as the SAME fixed-matrix synthetic
        // oblique the render path uses (was `.traitItalic`, which returns
        // nil for Inter and a different face for SF). A pure horizontal
        // shear leaves glyph advances untouched, so the Inter early-
        // returns above stay measurement-correct without the shear.
        if config.fontItalic {
            // Wave 60: a system design is drawn with its real italic face, whose
            // letters have other widths than the upright ones.
            f = f.fontDescriptor.withSymbolicTraits(f.fontDescriptor.symbolicTraits.union(.traitItalic))
                .map { UIFont(descriptor: $0, size: size) } ?? Self.syntheticObliqueUIFont(f)
        }
        return f
    }

    /// Struct-local alias so existing `Self.` call sites read naturally;
    /// the real (unit-tested) implementation is the file-scope
    /// `syntheticObliqueUIFont` below — PlaceholderLabel is private, so
    /// the skew math must live at module scope to be pinnable from
    /// TypographyTests via @testable import.
    private static func syntheticObliqueUIFont(_ f: UIFont) -> UIFont {
        StyleConverterRuntime.syntheticObliqueUIFont(f)
    }

    /// SwiftUI Font.Weight → UIFont.Weight (identical 9-step ladders).
    private static func uiKitWeight(_ w: Font.Weight?) -> UIFont.Weight {
        switch w {
        case .ultraLight: return .ultraLight
        case .thin:       return .thin
        case .light:      return .light
        case .medium:     return .medium
        case .semibold:   return .semibold
        case .bold:       return .bold
        case .heavy:      return .heavy
        case .black:      return .black
        default:          return .regular   // nil / .regular → regular
        }
    }

    /// SwiftUI Font.Design → UIFontDescriptor.SystemDesign (nil for
    /// `.default` — the plain SF face needs no descriptor rewrite).
    private static func uiKitDesign(_ d: Font.Design) -> UIFontDescriptor.SystemDesign? {
        switch d {
        case .serif:      return .serif
        case .monospaced: return .monospaced
        case .rounded:    return .rounded
        default:          return nil
        }
    }

    /// Lane IOS-TEXT fix 2 / wave 5 (findings 2 + 6) — the Text view for
    /// `displayText`, with CSS `word-spacing` applied as an
    /// AttributedString `.kern` on each word separator — SPACE and NBSP
    /// (css-text-3 §8.1: word-spacing ADDS to each word-separator's
    /// advance, and NBSP is a word separator; kern after a glyph is
    /// exactly that advance adjustment). When letter-spacing is ALSO
    /// declared, the box-level `.tracking()` would SUPPRESS these kerns
    /// (SwiftUI documents tracking as overriding kerning on a Text), so
    /// TypographyApplier skips the TrackingMod in that combination and
    /// the letter-spacing is baked here as `.kern` on EVERY character
    /// (separators get letter + word) — the exact attribute model
    /// `GreedyLineBreaker.measurer` fits with, so measurement and render
    /// share one spacing model. Identity `Text(String)` when no
    /// word-spacing is in effect, keeping every existing render
    /// byte-stable. The attribute construction lives in
    /// `WordSpacingApplier.kernedRun` (pure, XCTest-pinned).
    private func wordSpacedText(_ s: String) -> Text {
        // Wave 34 (lane F1) — PER-SCRIPT FONT FALLBACK. css-fonts-4 §5.2
        // matches a font stack per CHARACTER; `.custom("Inter", size:)`
        // picks ONE face for the whole Text and leaves everything Inter
        // cannot draw to CoreText's opaque default cascade (there is no
        // cascade-list hook on `Font`). That made every Armenian /
        // Arabic-Indic / Bengali / Khmer / Hebrew run resolve Apple's system
        // faces while the browser-ref resolved Chromium-on-macOS's own pick
        // — the Rule-43 typography boundary. ScriptFallbackFonts writes a
        // `.font` attribute per script run over the bundled Noto faces,
        // which is ordinary AttributedString layout. Gated on
        // `wptCaptureMode` (false on every 327-baseline path) AND on the
        // string actually carrying a target-script scalar, so both the
        // no-fallback and the not-in-WPT cases keep the exact pre-lane
        // `Text(String)` / `Text(attr)` they had.
        let scriptFallback = wptCaptureMode && ScriptRunSegmenter.needsFallback(s)
        let size = textConfig.fontSize ?? 16
        // nil = nothing for the kern lane to do (letter-spacing alone
        // stays on the legacy box-level tracking) → plain-string Text,
        // unless the script lane has spans of its own to install.
        guard let attr = WordSpacingApplier.kernedRun(
            text: s,
            letterSpacingPx: textConfig.letterSpacing,
            wordSpacingPx: textConfig.wordSpacingPx) else {
            guard scriptFallback else { return Text(s) }
            return Text(ScriptFallbackFonts.annotate(s, enabled: true, size: size))
        }
        return Text(ScriptFallbackFonts.apply(to: attr,
                                              enabled: scriptFallback,
                                              size: size))
    }

    /// Wave 47 (lane Z6) — the STYLED-SPAN split: cut the display string
    /// at the fold's (alignment-remapped) member boundaries and
    /// concatenate one `wordSpacedText` piece per segment, styled
    /// segments carrying their member attributes. `Text + Text` flows as
    /// ONE paragraph with per-range attributes (the SwiftUI expression of
    /// CSS 2.1 §9.4.2's shared inline formatting context), so every
    /// downstream stage — line limit, pinned line boxes, the decoration
    /// overlay — is untouched. Identity (`wordSpacedText(s)` verbatim)
    /// whenever no spans ride, which is every pre-wave-47 caller.
    private func styledSpanText(_ s: String, gaps: [Int: CGFloat] = [:], rows: LineRows? = nil) -> Text {
        let marks = wptCaptureMode ? LineBaseDirection.marks(s, rightToLeft: direction == .rightToLeft) : [:]
        if let rows, inlineSpans?.isEmpty != false {
            // Wave 60: lines of a height with a part of a pixel, without a member in them.
            let chars = Array(s)
            return LineRows.cut(0..<chars.count, chars).enumerated().reduce(Text(verbatim: "")) { text, line in
                text + rows.strips(line.offset, font: measurementUIFont)
                    + stretchedText(String(chars[line.element]), from: line.element.lowerBound, gaps: gaps, marks: marks)
            }
        }
        // No spans (the overwhelming common case) → the frozen build.
        guard let spans = inlineSpans, !spans.isEmpty else { return stretchedText(s, from: 0, gaps: gaps, marks: marks) }
        // The fold's coordinate space is `rawText` (the merged string);
        // map its offsets through this label's own string surgery (shy
        // strip + greedy pre-break — InlineSpanRing.alignment's op set).
        // An unalignable rewrite renders the fold UN-styled: degraded
        // style, never wrong glyphs — and never silent (breadcrumb).
        guard let original = rawText,
              let map = InlineSpanRing.alignment(original: original, transformed: s) else {
            _ = PropertyTracker.logOnce(
                key: "inline-span:align-failed",
                message: "styled-span overlay: alignment failed — rendering "
                    + "the fold un-styled (glyphs exact, member styles dropped)")
            return stretchedText(s, from: 0, gaps: gaps, marks: marks)
        }
        // The pre-break measured each word in its own face (FaceMarks) — but
        // for a paragraph under `hyphens: auto` with a dictionary, whose lines
        // are still cut at the host face's widths.
        // Cut the display string at the remapped boundaries. Spans are
        // wire-ordered and non-overlapping by construction (the fold
        // records them along one forward walk); guards keep a defect
        // degrading to un-styled pieces instead of crashing.
        let chars = Array(s)
        var pieces: [(Range<Int>, InlineSpanRing.Style?)] = []
        var cursor = 0
        for span in spans {
            // Defensive range checks (fold emits 0 ≤ start ≤ end ≤ count).
            guard span.start >= 0, span.end <= original.count, span.start <= span.end
            else { continue }
            let a = map[span.start]
            // Wave 60: a line break put between two boxes belongs to neither.
            let b = span.style.atom == nil ? map[span.end] : min(map[span.end], a + 1)
            // A range fully consumed by the surgery styles nothing.
            guard a >= cursor, b > a else { continue }
            // The unstyled gap before this member, then the member.
            if a > cursor { pieces.append((cursor..<a, nil)) }
            pieces.append((a..<b, span.style))
            cursor = b
        }
        // The unstyled tail after the last member.
        if cursor < chars.count { pieces.append((cursor..<chars.count, nil)) }
        // Concatenate: each piece rides the SAME kern/script build the
        // whole run used (wordSpacedText is per-piece exact — kerns
        // attach per character), styled pieces adding their attributes.
        var result = Text(verbatim: "")
        var row = 0
        for (whole, style) in pieces {
          // Wave 60: with LineRows a piece is cut at the line starts, where the strips of the line go.
          for range in rows == nil ? [whole] : LineRows.cut(whole, chars) {
            if let rows, range.lowerBound == 0 || chars[range.lowerBound - 1] == "\n" {
                result = result + rows.strips(row, font: measurementUIFont)
                row += 1
            }
            let piece = String(chars[range])
            var t = stretchedText(piece, from: range.lowerBound, gaps: gaps, marks: marks)
            if let strut = style?.strut { t = LineStrut.text(strut) }
            if let atom = style?.atom { t = MemberSideSpace.text(atom.width) }
            // Wave 60: TextKit leaves the tracking of a line's last glyph out when it aligns the line, so a
            // strip that ends a right or centred line needs a glyph behind it.
            let endsLine = decorationRowAlignment != .leading
                && (range.upperBound == chars.count || chars[range.upperBound] == "\n")
            if let style {
                // Wave 52 (lane L9, F2) — a GLYPH-LESS member's own band
                // (css-backgrounds-3 §2.1: the inline box's background over
                // its content area — for preserved spaces, their advance).
                // Rebuilt through the SAME kern and script-face builders
                // wordSpacedText used (wave 56, lane L19: a flat member's
                // piece can hold glyphs) with the band as a per-range
                // attribute, which keeps the `Text + Text` concatenation
                // one paragraph. On
                // block-ellipsis-032 the range collapses into the
                // pre-break's line break and the clamp's hidden tail, so
                // nothing paints there (no red, as the ref).
                if style.background != nil {
                    // Wave 61: with the strips and the widened spaces of its lines, as every other piece.
                    t = stretchedText(piece, from: range.lowerBound, gaps: gaps, marks: [:], band: style.background)
                }
                // The member's own ink (css-color-4 §3.2) — inner
                // foregroundColor wins over the label's outer one.
                if let letters = style.letters {
                    // Wave 60: `background-clip: text` (LetterGradient).
                    let face = measurementFont(for: segmentConfig(for: style))
                    t = letters.text(range, of: whole, in: chars, font: face) { stretchedText($1, from: $0, gaps: gaps, marks: marks) }
                } else if let ink = style.ink {
                    t = t.foregroundColor(Color(.sRGB, red: ink.r, green: ink.g,
                                                blue: ink.b, opacity: ink.a))
                }
                // A member face override rebuilds through the SAME
                // ladder the paragraph face used (labelFont) over a
                // config copy — em resolves against the paragraph size
                // (css-values-4 §6.1.1: the fold host is the parent).
                if style.fontSizePx != nil || style.fontSizeEm != nil
                    || style.fontWeight != nil || style.italic || style.mono
                    || style.own.changesWidth {
                    t = t.font(labelFont(for: segmentConfig(for: style)))
                }
                // Wave 60: the member's own letter spacing (MemberTextStyle).
                if let track = style.own.trackingPx(paragraph: textConfig.fontSize ?? 16) {
                    t = t.tracking(track)
                }
                // No underline here: a member's lines are drawn by the label's
                // overlay, with their colour, inset and box (wave 57, lane L3
                // — MemberDecorationLines, InlineRunFlow.Folded.lines).
                // Wave 48 (lane W4 seam) — the sup/sub UA baseline shift.
                // Blink resolves the super/sub keywords as PIXELS off the
                // PARENT's computed font-size (LayoutBoxModelObject::
                // VerticalPosition: super raises size/3+1, sub lowers
                // size/5+1 — ref-verified in InlineSpanRing.VerticalShift's
                // banner); the parent size arrives px-or-paragraph-factor
                // encoded, and Text.baselineOffset takes points directly
                // (positive raises), so the mapping is exact. Fix lane F5:
                // the px rule itself now lives in the pinned twin helper
                // InlineSpanRing.shiftPx (unit rows on BOTH platforms —
                // this seam previously inlined it with zero coverage);
                // 16 is the web-body default the whole label assumes for
                // a size-less run (segmentConfig's same fallback).
                if let shift = style.shift {
                    t = t.baselineOffset(InlineSpanRing.shiftPx(
                        shift, paragraphFontSizePx: textConfig.fontSize ?? 16))
                }
            }
            // Wave 58 (L10): the member's side strips, in line order.
            if let lead = style?.leadPx, lead > 0, range.lowerBound == whole.lowerBound { result = result + MemberSideSpace.text(lead) }
            result = result + t
            let trail = range.upperBound == whole.upperBound ? style?.trailPx ?? 0 : 0
            if trail > 0 { result = result + MemberSideSpace.text(trail) }
            if endsLine, trail > 0 || style?.atom != nil { result = result + MemberSideSpace.text(0) }
          }
        }
        return result
    }

    /// Wave 58 (L27) — `wordSpacedText`, with the spaces of justified lines
    /// widened. `gaps` counts characters of the whole display string, in which
    /// `piece` starts at `start`; without gaps this IS `wordSpacedText`.
    /// `band` is the background of the member; the strip in front of a line stands outside of it.
    private func stretchedText(_ piece: String, from start: Int, gaps: [Int: CGFloat], marks: [Int: Character],
                               band: InlineSpanRing.Ink? = nil) -> Text {
        func letters(_ s: String) -> Text { band == nil ? wordSpacedText(s) : bandedText(s, band) }
        guard !gaps.isEmpty else { return letters(LineBaseDirection.marked(piece, from: start, marks)) }
        var result = Text(verbatim: "")
        // Wave 60: room in front of a line (`text-align-last`).
        if start == 0, let lead = gaps[-1] { result = MemberSideSpace.text(lead) }
        var run = ""
        for (i, c) in piece.enumerated() {
            guard let gap = gaps[start + i] else { run.append(c); continue }
            if c == "\n" {
                result = result + letters(run + "\n") + MemberSideSpace.text(gap)
                run = ""
                continue
            }
            // On the character itself: it wins over the box-level tracking.
            let own = (textConfig.letterSpacing ?? 0) + (textConfig.wordSpacingPx ?? 0)
            let wide = band == nil ? Text(verbatim: String(c)) : Text(TypographyApplier.bandedRun(AttributedString(String(c)), band: band))
            result = result + letters(run) + wide.tracking(gap + own)
            run = ""
        }
        return result + letters(run)
    }

    /// `wordSpacedText` on the background of its member (css-backgrounds-3 §2.1).
    private func bandedText(_ s: String, _ band: InlineSpanRing.Ink?) -> Text {
        let run = WordSpacingApplier.kernedRun(
            text: s,
            letterSpacingPx: textConfig.letterSpacing,
            wordSpacingPx: textConfig.wordSpacingPx) ?? AttributedString(s)
        // Same gate as wordSpacedText; identity for white space.
        let faced = ScriptFallbackFonts.apply(
            to: run,
            enabled: wptCaptureMode && ScriptRunSegmenter.needsFallback(s),
            size: textConfig.fontSize ?? 16)
        return Text(TypographyApplier.bandedRun(faced, band: band))
    }

    /// The TextConfig copy a styled segment's face is built from: the
    /// paragraph's config with the member's font attributes folded in.
    private func segmentConfig(for style: InlineSpanRing.Style) -> TextConfig {
        var cfg = textConfig
        // Member size: absolute px, or the em/% factor against the
        // paragraph's resolved size (16 = the web-body default the whole
        // label assumes for a size-less run).
        if let px = style.fontSizePx {
            cfg.fontSize = px
        } else if let em = style.fontSizeEm {
            cfg.fontSize = (textConfig.fontSize ?? 16) * em
        }
        // Member weight: both channels, like the host extractor — the
        // numeric drives the §5.2 Inter face pick, the bucket is the
        // system-font fallback (FontWeightExtractor's exact ladder).
        if let w = style.fontWeight {
            cfg.fontWeightNumeric = w
            cfg.fontWeight = PlaceholderLabel.bucketWeight(w)
        }
        // Member italic composes onto the picked face (synthetic oblique
        // for Inter — labelFont's wave-6 branch).
        if style.italic { cfg.fontItalic = true }
        // Wave 60: the member's own family, small capitals and letter spacing.
        if let letters = style.own.smallCaps {
            cfg.smallCaps = true
            cfg.smallCapitals = letters == .all
        }
        cfg.features += style.own.features
        if let track = style.own.trackingPx(paragraph: textConfig.fontSize ?? 16) { cfg.letterSpacing = track }
        MemberFace.apply(style, to: &cfg, installed: wptCaptureMode)
        // Wave 59: a `<code>` leaves the paragraph's face for the monospaced one.
        if style.mono {
            cfg.fontDesign = .monospaced
            cfg.fontFaceName = DocumentFontRegistry.shared.resolvedName(for: "monospace")
            if cfg.fontFaceName != nil, PhraseMember.takesRegularFace(weight: cfg.fontWeightNumeric) {
                cfg.fontWeightNumeric = 400
                cfg.fontWeight = .regular
            }
        }
        return cfg
    }

    /// Numeric CSS weight → SwiftUI's 9-step ladder — the EXACT bucket
    /// boundaries of FontWeightExtractor.bucket (private there; a
    /// diverging copy would pick a different face than the host path
    /// for the same wire number).
    private static func bucketWeight(_ n: Int) -> Font.Weight {
        switch n {
        case ..<200: return .ultraLight
        case ..<300: return .thin
        case ..<400: return .light
        case ..<500: return .regular
        case ..<600: return .medium
        case ..<700: return .semibold
        case ..<800: return .bold
        case ..<900: return .heavy
        default:     return .black
        }
    }

    /// The op emitter's name for the declared `text-decoration-style`.
    private var ownedDecorationStyle: DecorationOps.LineStyle {
        switch textConfig.decorationStyle {
        case .solid:  return .solid
        case .dotted: return .dotted
        case .dashed: return .dashed
        case .double: return .double
        case .wavy:   return .wavy
        }
    }

    /// Wave 22 (lane DECOR, B-RC4b) — the ORDERED per-line decoration
    /// list this label paints, each entry carrying ITS OWN colour
    /// (css-text-decor-3 §2.2: every decorating box paints its line in
    /// its own colour, and §2.1 propagates all of them onto the one
    /// collapsed inline run). `decorations` is the merged
    /// `meta.decorations` wire; nil (every document today, and every run
    /// that was not collapsed) falls back to this component's own three
    /// flags with nil colours — literally the pre-wave-22 behaviour, so
    /// the dark-stage 327 captures cannot move.
    private var decorationRequests: [DecorationColorOps.DecorationLine] {
        let own = DecorationColorOps.resolve(wire: decorations,
                                             underline: textConfig.underline,
                                             overline: textConfig.overline,
                                             lineThrough: textConfig.strikethrough)
        // Outermost box first, as the browser paints them.
        return receivedDecorations + own + memberDecorations
    }

    /// True when the built-in for `kind` must be SUPPRESSED — i.e. when
    /// this label's decoration is owned by something other than SwiftUI's
    /// `.underline`/`.strikethrough` modifiers.
    ///
    /// A PRESENT wire owns EVERYTHING, the empty list included: it is
    /// authoritative for the whole run, so no built-in may add to it or survive
    /// it. Without a wire the overlay owns the kinds this label requests, in
    /// every style (wave 58: `double` and `wavy` too).
    private func overlayOwns(_ kind: DecorationColorOps.LineKind) -> Bool {
        // Authoritative wire ⇒ total ownership, empty list included.
        if decorations != nil { return true }
        return decorationRequests.contains { $0.kind == kind }
    }

    /// One IR colour leaf → a SwiftUI colour in the sRGB space the IR
    /// normalizes to (schema/spec/02-values.md: colours are sRGB 0..1
    /// floats), so a `text-decoration-color` round-trips without a
    /// working-space conversion. Twin of the Compose painter's
    /// `Color(red, green, blue, alpha)` construction.
    private static func decorationColor(_ c: DecorationColorOps.Rgba) -> Color {
        Color(.sRGB, red: Double(c.r), green: Double(c.g), blue: Double(c.b),
              opacity: Double(c.a))
    }

    /// Lane IOS wave 5 (finding 4) + wave-5 gate follow-up — the
    /// per-line decoration overlay, now owning ALL THREE decoration
    /// lines. EmptyView unless a decoration the overlay owns was
    /// declared, so every other render is byte-identical. Geometry:
    /// the display string's hard-broken lines (a non-pre-broken label
    /// is a single line — covered by the same measurer, per the lane
    /// prescription), each line's inked width from the SAME TextKit
    /// measurer the greedy fit test used, line top = index × (content
    /// line height + CSS inter-line spacing) — exactly the advance
    /// `.lineSpacing` makes TextKit lay out — and the per-kind y
    /// offsets from DecorationMetrics (the Chromium-capture oracle,
    /// anchored on the render face's own ascent so the geometry is
    /// font-metric-parameterized, not hardcoded to 22px). Color:
    /// text-decoration-color when declared, else the resolved text
    /// color (css-text-decor-3 §2.2 initial `currentColor`).
    @ViewBuilder
    private func decorationOverlay(displayText: String,
                                   lineSpacing: CGFloat,
                                   lineGrowth: [ShiftedSpanLineGrowth.Edge], rows: LineRows? = nil,
                                   gaps: [Int: CGFloat] = [:]) -> some View {
        // Wave 22 (B-RC4b): the gate is now the RESOLVED request list —
        // the component's own three flags whenever no merged wire arrived
        // (DecorationColorOps.resolve synthesizes exactly those flags),
        // and non-empty for a collapsed run whose lines came from
        // ancestors this component never declared itself.
        if needsRangedDecoration {
            rangedDecorationOverlay(displayText: displayText, lineSpacing: lineSpacing, lineGrowth: lineGrowth, rows: rows, gaps: gaps)
        } else if !decorationRequests.isEmpty {
            // The rendered lines this label draws (pre-broken runs carry
            // hard \n breaks; everything else is one visual line).
            let lines = displayText.components(separatedBy: "\n")
            // One un-ownable case: a multi-word run that was NOT
            // pre-broken (unknown wrap width, or a preserved-whitespace
            // mode gating the pre-break off) MAY still soft-wrap under a
            // narrower proposal, and this overlay cannot see TextKit's
            // soft breaks. Surfaced via logOnce — no silent drop — and
            // painted best-effort (the dominant case, fit-content
            // hugging, never soft-wraps).
            let softWrapUnknown = !textConfig.noWrap && lines.count == 1
                && lines[0].contains(" ")
                && (wrapWidth == nil || textConfig.preservesSpaces)
            let _ = softWrapUnknown && PropertyTracker.logOnce(
                key: "decoration-softwrap-\(name)",
                message: "text-decoration: line geometry unknown for a "
                    + "soft-wrappable un-pre-broken run — overlay assumes "
                    + "a single line")
            // Wave 21 (B-RC8) — explicit `text-decoration-thickness`
            // overrides the auto rule for BOTH the band height and the
            // underline gap below (css-text-decor-4 §2.4; the dotted
            // tests declare 10/20/30px on a 92px face).
            let explicitT = textConfig.decorationThicknessPx
            // Same face + spacing as the render → identical advances.
            let segs = DecorationMetrics.segments(
                lines: lines,
                fontSizePx: textConfig.fontSize ?? 16,
                explicitThicknessPx: explicitT,
                measure: GreedyLineBreaker.measurer(
                    font: measurementUIFont,
                    letterSpacingPx: textConfig.letterSpacing,
                    wordSpacingPx: textConfig.wordSpacingPx,
                    // Wave 34 (lane F1) — measure with the same bundled
                    // per-script faces the render installs, or the greedy
                    // pre-break would fit non-Latin text against CoreText's
                    // cascade advances and break where neither surface wraps.
                    scriptFallback: wptCaptureMode))
            // Line ADVANCE = rendered content height + the CSS leading
            // split's between-lines extra (the label's `.lineSpacing`).
            //
            // KNOWN multi-line drift (wave-21 diagnosis, B-RC8 tail,
            // documented not chased): in composed WPT capture the label
            // pins its LINE BOX via effectiveLineHeight (frame minHeight
            // + `.lineSpacing` = L − content height), but this advance
            // uses measurementUIFont.lineHeight — the resolved RENDER
            // face's content height. When font resolution diverges
            // between measurement and render (e.g. an italic synthetic
            // face) or when the first line box is capped while later
            // lines are not, line 2+ decoration rows can sit a few px
            // off the glyph rows. Single-line labels (the whole wave-21
            // css-text-decor corpus after the B-RC7 no-wrap fix) are
            // unaffected — the drift needs a device capture to pin an
            // exact correction, which this lane cannot run.
            let advance = LineBoxMetrics.drawnLineHeight(measurementUIFont, faceName: textConfig.fontFaceName) + lineSpacing
            // Baseline anchor: the RENDER face's ascent — the same
            // number TextKit lays glyphs out with, so the empirical
            // baseline-relative offsets track any font/size.
            let ascent = measurementUIFont.ascender
            // §2.2: decoration-color, initial currentColor → text color.
            // This is the CURRENTCOLOR SUBSTITUTE: a request whose own
            // colour is nil (legacy path, or a wire entry the extractor
            // left uncoloured) paints in it, exactly as before wave 22.
            let color = textConfig.decorationColor ?? decorationCurrentColor
            // The ordered per-line list — ancestor-first, each with its
            // own §2.2 colour (see decorationRequests).
            let requests = decorationRequests
            // Wave 56 (lane L18) — the declared `text-underline-offset`.
            let underlineOffset = DecorationMetrics.ownedUnderlineOffset(
                usedUnderlineOffset, requests: requests)
                ?? (textConfig.underlineUnderEmBox
                    ? DecorationLineRules.verticalUnderlineGap(fontSizePx: textConfig.fontSize ?? 16) : nil)
            let opStyle = ownedDecorationStyle
            ZStack(alignment: .topLeading) {
                ForEach(segs, id: \.index) { seg in
                    // This line box's top edge in the text's own space.
                    // Wave 56 (L18): a sup / sub member pushes its line's
                    // baseline (and every later line) down with the glyphs.
                    let even = CGFloat(seg.index) * advance
                        + ShiftedSpanLineGrowth.baselineDrop(lineGrowth, line: seg.index)
                    let lineTop = rows.map { $0.baseline(seg.index) - ascent } ?? even
                    // css-text-decor-3 §2.1 — each requested line paints
                    // independently at its own offset, and §2.2 — in its
                    // OWN colour (nil → the currentColor substitute
                    // above). Request order is ancestor-first, which is
                    // also the ZStack's bottom-to-top order, so a
                    // descendant's line paints OVER an ancestor's where
                    // both land on the same row. (Paint order: §5.1 pins
                    // the per-KIND order; ancestor-vs-descendant within
                    // one kind is the extractor's emission order, which
                    // this ForEach preserves. NOT §2.5 — that section is
                    // `text-underline-position`; the stale citation
                    // survived the wave-22 sweep.)
                    // `offset` is the id because the same KIND may legally
                    // appear twice in a merged chain (two nested boxes
                    // both underlining) — keying on kind would drop one.
                    ForEach(Array(requests.enumerated()), id: \.offset) { _, req in
                        let top = DecorationMetrics.top(
                            kind: req.kind, ascentPx: ascent, thickness: seg.thickness,
                            underlineOffsetPx: underlineOffset)
                        DecorationLineCanvas(
                            left: seg.inkLeadInset, width: seg.inkWidth,
                            gaps: req.kind == .underline ? inkGaps(lines[seg.index], seg: seg, top: top - ascent.rounded()) : [],
                            top: lineTop + top,
                            thickness: seg.thickness, style: opStyle, kind: req.kind,
                            color: req.color.map(Self.decorationColor) ?? color,
                            textWidth: seg.width, alignment: decorationRowAlignment)
                    }
                }
            }
        }
    }

    /// `currentColor` of this text's own decoration lines (GlyphInk).
    private var decorationCurrentColor: Color {
        textConfig.glyphInk?.lineColor(textColor: resolvedColor) ?? resolvedColor
    }

    /// Wave 58 (lane L12) — the outline of `-webkit-text-stroke`.
    @ViewBuilder
    private func glyphOutline(displayText: String, lineSpacing: CGFloat) -> some View {
        if let ink = textConfig.glyphInk, ink.strokePx > 0 {
            // One face and plain word spaces only: a member with its own face
            // would get the outline of other letters.
            if inlineSpans?.isEmpty == false || textConfig.wordSpacingPx != nil {
                let _ = PropertyTracker.logOnce(
                    key: "text-stroke:mixed-run",
                    message: "-webkit-text-stroke: not drawn on a text with styled members or word-spacing")
            } else {
                let font = measurementUIFont
                let measure = GreedyLineBreaker.measurer(font: font, letterSpacingPx: textConfig.letterSpacing,
                                                         wordSpacingPx: nil, scriptFallback: wptCaptureMode)
                GlyphOutlineCanvas(
                    lines: displayText.components(separatedBy: "\n").map { ($0, measure($0)) },
                    font: font, letterSpacingPx: textConfig.letterSpacing, advance: LineBoxMetrics.drawnLineHeight(font, faceName: textConfig.fontFaceName) + lineSpacing,
                    strokePx: ink.strokePx, color: ink.stroke.map(GlyphInk.color) ?? resolvedColor,
                    alignment: decorationRowAlignment)
            }
        }
    }

    /// Wave 58 (lane L12) — the gaps around the descenders of one whole line.
    private func inkGaps(_ line: String, seg: DecorationMetrics.Segment, top: CGFloat) -> [DecorationInkGaps.Edges] {
        guard textConfig.decorationSkipsInk else { return [] }
        let chars = Array(line)
        let font = measurementUIFont
        let measure = GreedyLineBreaker.measurer(font: font, letterSpacingPx: textConfig.letterSpacing,
                                                 wordSpacingPx: textConfig.wordSpacingPx,
                                                 scriptFallback: wptCaptureMode)
        return DecorationInkGaps.gaps(
            line: chars, span: (seg.inkLeadInset, seg.inkLeadInset + seg.inkWidth), top: top,
            thickness: seg.thickness, style: ownedDecorationStyle,
            font: { _ in font }, width: { measure(String(chars[$0..<$1])) })
    }

    /// Wave 57 (lane L3) — true when a line covers part of the text or brings
    /// its own inset, offset, thickness or style, and also when a folded
    /// member has its own face: the pass above measures every line with the
    /// paragraph's face alone.
    private var needsRangedDecoration: Bool {
        let requests = decorationRequests
        guard !requests.isEmpty else { return false }
        return requests.contains { $0.extent != nil }
            || (inlineSpans ?? []).contains { Self.hasOwnFace($0.style) }
            // Wave 61: only that pass knows where the lines of a hanging indent begin.
            || FirstLineIndent.hang(px: textConfig.textIndentPx, capture: wptCaptureMode) > 0
    }

    private static func hasOwnFace(_ style: InlineSpanRing.Style) -> Bool {
        style.fontSizePx != nil || style.fontSizeEm != nil || style.fontWeight != nil || style.mono
            || style.own.changesWidth
    }

    /// Wave 60: the line's strut: the paragraph's font and line height (CSS 2.1 §10.8.1).
    func lineStrut(_ lineHeight: CGFloat?) -> (up: CGFloat, down: CGFloat) {
        let size = textConfig.fontSize ?? 16
        let height = lineHeight ?? LineBoxMetrics.contentHeight(fontSizePx: size, design: textConfig.fontDesign,
                                                               faceName: textConfig.fontFaceName)
        return ShiftedSpanLineGrowth.box(size: size, lineHeight: height,
                                         face: .of(name: textConfig.fontFaceName, design: textConfig.fontDesign))
    }

    @ViewBuilder
    private func atomLayer(displayText: String, rows: LineRows, gaps: [Int: CGFloat]) -> some View {
        if let map = DecorationRanges.offsetMap(original: rawText ?? displayText, drawn: displayText) {
            // A box that a clamp took off the last line is not drawn (LineClamp, LineEllipsis).
            let drawn = Array(displayText)
            LineAtomLayer(items: lineAtoms.filter { drawn.indices.contains(map($0.at)) && drawn[map($0.at)] == LineAtom.mark }, lines: DecorationRanges.visualLines(displayText),
                          measurer: runMeasurer(displayText: displayText, mapOffset: map, gaps: gaps), mapOffset: map,
                          rows: rows, alignment: decorationRowAlignment, content: atomView)
        } else {
            let _ = PropertyTracker.logOnce(key: "line-atom:align-failed",
                                            message: "a box on a line: text rewritten — the box is not drawn")
        }
    }

    /// The overlay for those lines: this label's fonts and rows handed to
    /// DecorationRangeOverlay, which holds the placement.
    private func rangedDecorationOverlay(displayText: String, lineSpacing: CGFloat,
                                         lineGrowth: [ShiftedSpanLineGrowth.Edge], rows: LineRows? = nil,
                                   gaps: [Int: CGFloat] = [:]) -> some View {
        let base = measurementUIFont
        let size = textConfig.fontSize ?? 16
        let original = rawText ?? displayText
        // Nil = a text-transform added or removed letters: no range can be
        // placed, and every line covers the whole text (as on Compose).
        let map = DecorationRanges.offsetMap(original: original, drawn: displayText)
        let _ = map == nil && PropertyTracker.logOnce(
            key: "decoration-range:align-failed",
            message: "text-decoration: text rewritten — a partial line covers the whole text")
        // The faces below still need some offset; cut at the text's end.
        let mapOffset = map ?? { min($0, displayText.count) }
        let measurer = runMeasurer(displayText: displayText, mapOffset: mapOffset, gaps: gaps)
        // `text-decoration-skip-ink` (wave 57): the lowered words stay free.
        let lowered = textConfig.decorationSkipsInk ? DecorationInkSkip.words(
            spans: inlineSpans ?? [], original: original, drawn: displayText, fontSizePx: size) : []
        // The face a letter is drawn in, for the gaps around descenders; a
        // raised or lowered word has none (DecorationInkSkip).
        let faces = (inlineSpans ?? []).map { span in
            (range: mapOffset(span.start)..<max(mapOffset(span.start), mapOffset(span.end)),
             font: span.style.shift == nil ? measurementFont(for: segmentConfig(for: span.style)) : nil)
        }
        let skips = textConfig.decorationSkipsInk
        let inkFont = { (at: Int) -> UIFont? in
            guard skips else { return nil }
            return faces.last { $0.range.contains(at) }.map { $0.font } ?? base
        }
        // The same row pitch as the pass above: content height + leading.
        let advance = LineBoxMetrics.drawnLineHeight(base, faceName: textConfig.fontFaceName) + lineSpacing
        return DecorationRangeOverlay(
            requests: map == nil ? DecorationRanges.wholeText(decorationRequests) : decorationRequests,
            lines: DecorationRanges.visualLines(displayText),
            paragraph: DecorationRanges.Paragraph(
                fontSizePx: size, ascentPx: base.ascender, chPx: measurer.base("0"),
                style: ownedDecorationStyle,
                thicknessPx: textConfig.decorationThicknessPx,
                underlineOffsetPx: DecorationMetrics.rangedUnderlineOffset(
                    usedUnderlineOffset, requests: decorationRequests),
                members: DecorationMembers.of(original: original, drawn: displayText, spans: inlineSpans ?? [],
                                              fontSizePx: size),
                underEmBox: textConfig.underlineUnderEmBox),
            measurer: measurer,
            lowered: lowered,
            inkFont: inkFont,
            mapOffset: mapOffset,
            lineTop: { line in
                // Wave 60: with boxes on the lines each has its own baseline.
                if let rows { return rows.baseline(line) - base.ascender }
                return CGFloat(line) * advance + ShiftedSpanLineGrowth.baselineDrop(lineGrowth, line: line)
            },
            alignment: decorationRowAlignment,
            textColor: resolvedColor,
            paragraphColor: textConfig.decorationColor ?? decorationCurrentColor)
    }

    /// The advances of the drawn text, every member in its own face, with the
    /// strips beside the members.
    private func runMeasurer(displayText: String, mapOffset: (Int) -> Int,
                             gaps: [Int: CGFloat]) -> DecorationRunMeasurer {
        let measure = { (font: UIFont) in
            GreedyLineBreaker.measurer(font: font, letterSpacingPx: textConfig.letterSpacing,
                                       wordSpacingPx: textConfig.wordSpacingPx,
                                       scriptFallback: wptCaptureMode)
        }
        let spans = inlineSpans ?? []
        let pieces = spans.compactMap { span -> (range: Range<Int>, measure: (String) -> CGFloat)? in
            let a = mapOffset(span.start)
            let b = mapOffset(span.end)
            guard Self.hasOwnFace(span.style), a < b else { return nil }
            return (a..<b, memberMeasurer(span.style))
        }
        return DecorationRunMeasurer(
            drawn: displayText, pieces: pieces,
            // Wave 60: the widened spaces of a justified line move what stands behind them.
            strips: DecorationRunMeasurer.strips(of: spans, mapOffset: mapOffset)
                + gaps.map { (at: $0.key + 1, lead: 0, trail: $0.value) },
            lineLeads: FirstLineIndent.lineLeads(displayText, hang: FirstLineIndent.hang(px: textConfig.textIndentPx, capture: wptCaptureMode)),
            base: measure(measurementUIFont))
    }

    /// The members' boxes, and the marks of a whole text.
    private var paintedBoxes: [MemberBox] {
        guard wptCaptureMode, let mark = textConfig.emphasis else { return memberBoxes }
        return memberBoxes + [mark.box(count: (rawText ?? name).count)]
    }

    /// Wave 59 (lane L3) — the members' boxes, on the rows of their letters.
    @ViewBuilder
    private func memberBoxLayer(displayText: String, lineSpacing: CGFloat, rows ruled: LineRows? = nil,
                                gaps: [Int: CGFloat] = [:]) -> some View {
        if let map = DecorationRanges.offsetMap(original: rawText ?? displayText, drawn: displayText) {
            let size = textConfig.fontSize ?? 16
            let lines = DecorationRanges.visualLines(displayText)
            let rows = ruled.map { r in lines.indices.map { r.baseline($0) } }
                ?? memberRows(lines: lines, count: displayText.count, mapOffset: map, lineSpacing: lineSpacing)
            MemberBoxLayer(
                boxes: paintedBoxes, lines: lines,
                measurer: runMeasurer(displayText: displayText, mapOffset: map, gaps: gaps), mapOffset: map,
                baseline: { rows[$0] },
                font: { measurementFont(for: segmentConfig(for: $0)) },
                raise: { style in
                    guard let shift = style.shift else { return 0 }
                    return InlineSpanRing.shiftPx(shift, paragraphFontSizePx: size)
                },
                alignment: decorationRowAlignment, textColor: resolvedColor)
        } else {
            let _ = PropertyTracker.logOnce(
                key: "inline-box:align-failed",
                message: "inline box: text rewritten — the members' boxes are not drawn")
        }
    }

    /// The baselines `MemberBoxLayer` draws on (MemberLineRows).
    private func memberRows(lines: [DecorationRanges.VisualLine], count: Int,
                            mapOffset: (Int) -> Int, lineSpacing: CGFloat) -> [CGFloat] {
        let base = measurementUIFont
        // Wave 60: the lines stand as far apart as they are drawn.
        let drawn = { LineBoxMetrics.drawnLineHeight($0, faceName: textConfig.fontFaceName) }
        let runs = (inlineSpans ?? []).compactMap { span -> MemberLineRows.Run? in
            let from = mapOffset(span.start)
            let to = mapOffset(span.end)
            guard from < to else { return nil }
            // An empty inline-block stands on the baseline (LineStrut).
            if let strut = span.style.strut {
                return MemberLineRows.Run(range: from..<to, reach: .init(up: CGFloat(strut.heightPx), down: 0))
            }
            guard Self.hasOwnFace(span.style) || span.style.shift != nil else { return nil }
            let face = measurementFont(for: segmentConfig(for: span.style))
            let raise = span.style.shift.map { InlineSpanRing.shiftPx($0, paragraphFontSizePx: textConfig.fontSize ?? 16) } ?? 0
            let reach = MemberLineRows.Reach(up: face.ascender + raise, down: drawn(face) - face.ascender - raise)
            return MemberLineRows.Run(range: from..<to, reach: reach)
        }
        let letters = lines.indices.map { i -> Range<Int> in
            let end = i + 1 < lines.count ? lines[i + 1].start - 1 : count
            return lines[i].start..<max(lines[i].start, end)
        }
        return MemberLineRows.baselines(
            lines: letters, runs: runs,
            base: MemberLineRows.Reach(up: base.ascender, down: drawn(base) - base.ascender),
            spacing: lineSpacing)
    }

    /// The overlay-row alignment mirroring CSS text-align — the same
    /// keyword `.multilineTextAlignment` positions the glyph lines with,
    /// so each decoration rect tracks its own line horizontally.
    private var decorationRowAlignment: Alignment {
        switch textConfig.textAlign {
        case .center:   return .center
        case .trailing: return .trailing
        case .leading:  return .leading
        }
    }

    private var resolvedColor: Color {
        if let c = color { return c }
        // corpus-v4.1 ink sub-boundary (WPT mode only): a real WPT page's
        // default prose is the UA `color: CanvasText` BLACK, and the
        // browser-ref now injects the same spec black
        // (capture-browser-ref.mjs `:where(body) { color:#000 }`). The
        // near-white contrast fallback below vanished into the v4 white
        // canvas exactly like the ref's old white ink, so default-ink text
        // tests passed VACUOUSLY. WPT capture therefore bottoms out at
        // WPTCanvas.textInk (opaque #000), in lock-step with web
        // (index.html wpt-mode rule + PlaceholderContent WPT_MODE ink) and
        // Compose (WPT_DEFAULT_TEXT_INK). The luminance pick below is the
        // 327-pair stage contract and stays byte-identical — the flag is
        // false on every baseline path.
        if wptCaptureMode { return WPTCanvas.textInk }
        // Web default: inherit #eee @ 0.7 on dark bg; dark text on light bg.
        // Note: alpha is intentionally NOT folded into the luminance here.
        // For translucent fills like rgba(255,255,255,0.2) the raw RGB is
        // white (luminance 1.0) so we pick dark text — which is what iOS
        // renders correctly anyway because `backdrop-filter: blur(...)` is
        // implemented via `.thinMaterial`, lightening the captured surface
        // to a mid-grey. Dark-on-mid-grey is the legible pick. The earlier
        // Glass_Effect bug on Android was caused by a different mechanism
        // (Modifier.blur on the foreground destroyed the placeholder text
        // outright); see FilterApplier.applyBackdropFilters for the fix.
        if let bg = backgroundColor,
           let components = bg.rgbComponents {
            let luminance = 0.299 * components.r + 0.587 * components.g + 0.114 * components.b
            return luminance > 0.6
                ? Color(white: 0.2).opacity(0.7)
                : Color(white: 0.93).opacity(0.7)
        }
        return Color(white: 0.93).opacity(0.7)
    }
}

/// Wave-5 gate follow-up (decoration ownership) — turns OFF the
/// platform's built-in underline/strikethrough for the label's own Text
/// when the owned Rectangle overlay draws those lines instead. SwiftUI's
/// `.underline(_:)`/`.strikethrough(_:)` are text-styling writes where
/// the value CLOSEST to the Text wins (the same innermost-wins rule the
/// label already relies on for `.textCase(nil)`), so an explicit `false`
/// here beats the box-level UnderlineMod/StrikethroughMod that
/// TypographyApplier attaches from the same aggregate flags. Identity
/// when neither line is owned — an ancestor's PROPAGATED decoration
/// (css-text-decor-3 §2.1 reaches descendant Texts through the ancestor
/// box's modifier) and every non-label Text keep their built-ins.
private struct OwnedDecorationSuppressor: ViewModifier {
    /// True = the owned overlay draws the underline → kill the built-in.
    let underline: Bool
    /// True = the owned overlay draws the line-through → kill built-in.
    let strikethrough: Bool
    func body(content: Content) -> some View {
        // Conditional chain: only the OWNED lines are suppressed, so a
        // label owning just an underline keeps e.g. an ancestor's
        // propagated strikethrough built-in. AnyView keeps the two
        // independent conditions from exploding the generic signature.
        var v = AnyView(content)
        // Explicit inactive underline write — innermost wins over the
        // box-level `.underline(true, …)`.
        if underline { v = AnyView(v.underline(false)) }
        // Explicit inactive strikethrough write — same rule.
        if strikethrough { v = AnyView(v.strikethrough(false)) }
        return v
    }
}

// MARK: - Glyph shadows (fidelity wave 2)

/// Chains one `.shadow(...)` per CSS text-shadow layer directly on the
/// glyph view (css-text-decor-3 §4 — the shadow caster is the text, not
/// the element box). CSS blur-radius ≈ 2σ while SwiftUI's radius is the
/// gaussian σ, hence the ÷2. Empty layer list → identity (no modifier).
private struct GlyphShadows: ViewModifier {
    /// CSS-ordered shadow layers bridged from TypographyAggregate.
    let layers: [TextShadowLayer]
    func body(content: Content) -> some View {
        // Fold the layers left-to-right; later layers wrap the already-
        // shadowed view which visually approximates CSS's painted-behind
        // stacking for the small offsets the fixtures use.
        layers.reduce(AnyView(content)) { acc, l in
            AnyView(acc.shadow(color: l.color ?? .black.opacity(0.5),
                               radius: l.radius / 2, x: l.x, y: l.y))
        }
    }
}

// MARK: - Color luminance helper

private extension Color {
    /// Reasonable sRGB component extraction via UIKit bridge. Fails for
    /// named / pattern colors but all our IR colors go through
    /// Color(.sRGB, ...) so this works for us.
    var rgbComponents: (r: Double, g: Double, b: Double, a: Double)? {
        let ui = UIColor(self)
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        guard ui.getRed(&r, green: &g, blue: &b, alpha: &a) else { return nil }
        return (Double(r), Double(g), Double(b), Double(a))
    }
}

// MARK: - Synthetic oblique (wave 6, lane FONT-STYLE-OBLIQUE)

/// Blink/Android-parity synthetic oblique. Neither SwiftUI's `.italic()`
/// nor `.traitItalic` can slant the bundled Inter (the family ships no
/// italic face, so the symbolic-trait lookup fails and silently no-ops —
/// the wave-6 iOS captures rendered plain `italic` fully upright). Skew
/// the roman outlines with the fixed 0.25 slope both reference platforms
/// synthesize instead (Skia textSkewX -0.25 on Chromium and Android;
/// atan(0.25) ≈ 14.04deg — css-fonts-4 §2.5's default oblique angle).
/// UIKit glyph space is y-up, so a POSITIVE `c` shear maps
/// x' = x + 0.25·y and leans glyph TOPS to the RIGHT, matching the
/// wave-6 web capture's lean direction. Internal (not private) so
/// TypographyTests can pin the matrix via @testable import.
func syntheticObliqueUIFont(_ f: UIFont) -> UIFont {
    // Pure horizontal shear — glyph advances are untouched, so measurement
    // code sharing this font stays line-break-identical to the roman.
    let shear = CGAffineTransform(a: 1, b: 0, c: 0.25, d: 1, tx: 0, ty: 0)
    // Rebuild by PostScript name + matrix; UIFont(descriptor:size:)
    // reapplies the point size on top of the sheared descriptor.
    let desc = UIFontDescriptor(name: f.fontName, matrix: shear)
    return UIFont(descriptor: desc, size: f.pointSize)
}
