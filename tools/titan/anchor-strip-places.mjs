// tools/titan/anchor-strip-places.mjs — wave 59: where an anchored box stands in its containing block, when the
// insets the browser reports do not say it (post-load-extract.mjs).
//
// TWO CASES, both measured in the live page:
//
// 1. The containing block is cut by a column edge (css-break-3 §3). An anchored box in it is cut as well, and its
//    place is a place in the UNCUT block: one number, from which every runtime gets the pieces. Chromium counts the
//    block-start inset of such a box from the BORDER edge of the containing block, not from its padding edge (seen
//    with a plain `top: 0` too; in a grid area it also counts what stands before the grid). It reports the inset in
//    that way, so `top: 66px` was written for a box 63px below the padding edge, and the natives drew it 3px low
//    (css-anchor-position/anchor-position-multicol-nested-001). The block-END inset is counted right. So the block-end
//    inset is written and the block-start one left out: Chromium and the CSS rules then agree about the place.
//
// 2. The box has a `position-area` (css-anchor-position-1 §3.1): the reported insets count from a cell of the
//    anchor's grid, which no native runtime has. It gets the insets from its ordinary containing block, and the
//    area goes. Only in a page with columns: elsewhere other passes (scrolling, anchor-center) own such boxes.

/** In the page: the measured place of each box in `window.__outOfFlow` (path -> element), for the two cases above. */
export function inPageStripPlaces() {
  const px = (v) => (/^-?[\d.]+px$/.test(v) ? parseFloat(v) : null);
  const out = {};
  const all = [...document.querySelectorAll('body *')];
  const cutsBoxes = (el) => {
    const s = getComputedStyle(el);
    return s.columnCount !== 'auto' || s.columnWidth !== 'auto';
  };
  if (!all.some(cutsBoxes)) return out;
  // Case 1 is for a box placed by `anchor()`; authored px insets stay as they were written. The computed style has the
  // resolved px only, so the declarations are asked.
  const anchored = [...document.styleSheets].flatMap((sheet) => {
    try { return [...sheet.cssRules]; } catch { return []; }              // a sheet of another origin
  }).filter((rule) => rule.selectorText && /anchor\(/.test(rule.style?.cssText ?? ''));
  const hangsOnAnchor = (el) => /anchor\(/.test(el.getAttribute('style') ?? '')
    || anchored.some((rule) => el.matches(rule.selectorText));
  // Where the grid area of `el` starts and how long it is, on one axis; null for anything but a plain line number.
  const area = (cs, gs, axis) => {
    const tracks = gs[`gridTemplate${axis}s`].split(' ').map(px);
    const line = Number(cs[`grid${axis}Start`]);
    if (!Number.isInteger(line) || line < 1 || line > tracks.length || tracks.includes(null)
      || cs[`grid${axis}End`] !== 'auto') return null;
    const gap = px(gs[axis === 'Row' ? 'rowGap' : 'columnGap']) ?? 0;
    return { from: tracks.slice(0, line - 1).reduce((a, b) => a + b + gap, 0), size: tracks[line - 1] };
  };
  for (const [path, el] of Object.entries(window.__outOfFlow ?? {})) {
    const cs = getComputedStyle(el);
    const cb = el.offsetParent;
    if (!cb || !el.getClientRects().length) continue;
    const ps = getComputedStyle(cb);
    if (ps.position === 'static' && ps.transform === 'none') continue;    // the body, not a containing block
    const inArea = (cs.positionArea ?? 'none') !== 'none';
    const boxes = [...cb.getClientRects()], own = [...el.getClientRects()];
    const cut = boxes.length > 1;
    if (!inArea && !(cut && hangsOnAnchor(el))) continue;
    const mode = ps.writingMode;
    const rl = mode === 'vertical-rl', vertical = mode !== 'horizontal-tb';
    if (vertical && !/^vertical-(rl|lr)$/.test(mode)) continue;
    // Each rect as block start / block size / inline start, block growing downwards.
    const flow = (r) => ({ at: rl ? -r.right : vertical ? r.left : r.top, size: vertical ? r.width : r.height,
      line: vertical ? r.top : r.left });
    const pieces = boxes.map(flow), first = flow(own[0]);
    const near = 0.5;
    const host = pieces.findLastIndex((p) => p.line <= first.line + near
      && first.at >= p.at - near && first.at <= p.at + p.size + near);
    if (host < 0) continue;                                               // outside every piece: not measured
    const sum = (list) => list.reduce((n, p) => n + p.size, 0);
    const band = (side) => parseFloat(ps[`border${side}Width`]) || 0;
    const margin = (side) => parseFloat(cs[`margin${side}`]) || 0;
    const [bs, be, is] = rl ? ['Right', 'Left', 'Top'] : vertical ? ['Left', 'Right', 'Top'] : ['Top', 'Bottom', 'Left'];
    let start = sum(pieces.slice(0, host)) + first.at - pieces[host].at - band(bs);
    let room = sum(pieces) - band(bs) - band(be);
    let line = first.line - pieces[host].line - band(is);
    if (/grid/.test(ps.display) && !inArea) {
      const block = vertical ? null : area(cs, ps, 'Row'), inline = vertical ? null : area(cs, ps, 'Column');
      if (!block || !inline) continue;
      start -= block.from; room = block.size; line -= inline.from;
    }
    const end = room - start - sum(own.map(flow)) - margin(be);
    const at = (v) => `${+v.toFixed(3)}px`;
    const place = { top: 'auto', right: 'auto', bottom: 'auto', left: 'auto' };
    // Uncut, both block insets are counted right: the usual two are written.
    if (cut && !rl) place[be.toLowerCase()] = at(end);
    else if (rl) place.left = at(end);
    else place[bs.toLowerCase()] = at(start - margin(bs));
    place[is.toLowerCase()] = at(line - margin(is));
    // A place the reported insets give already needs no word.
    const same = (side, v) => Math.abs((px(cs[side]) ?? NaN) - parseFloat(v)) <= near;
    if (!inArea && same(is.toLowerCase(), place[is.toLowerCase()]) && same(bs.toLowerCase(), at(start - margin(bs)))) continue;
    out[path] = place;
  }
  return out;
}

/** Write the measured places into the walk records, in place. Such a box keeps no declaration that would place it again
 *  (`anchorPlaced`, anchor-painted-places.mjs). @returns {number} how many boxes got one */
export function applyStripPlaces(records, places) {
  let placed = 0;
  for (const record of records) {
    const place = places?.[record.path.join('.')];
    if (!place) continue;
    record.styles = { ...record.styles, ...place };
    record.anchorPlaced = record.stripPlaced = true;
    record.place = null;                              // the insets are chosen: used-inset-side.mjs has no say
    placed += 1;
  }
  return placed;
}

/** Both halves. */
export async function placeCutAnchoredBoxes(page, records) {
  return applyStripPlaces(records, await page.evaluate(inPageStripPlaces));
}
