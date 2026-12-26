// tools/titan/scroll-bake-page.mjs — the in-page half of scroll-bake.mjs (see there). Serialised into the page, so the
// function below may use nothing from outside itself.

/** Do floats of one container fill more than one row? */
export function inPageFloatsWrap() {
  return [...document.body.querySelectorAll('*')].some((el) => {
    const kids = [...el.children].filter((kid) => !/^(absolute|fixed)$/.test(getComputedStyle(kid).position) && getComputedStyle(kid).display !== 'none');
    return kids.every((kid) => getComputedStyle(kid).float !== 'none')
      && kids.some((kid) => kid.getBoundingClientRect().top >= kids[0].getBoundingClientRect().bottom);
  });
}

/** A `local` background scrolls with the content and ends where the content does, at the border (css-backgrounds-3 §2.5
 *  and the references of css-backgrounds/background-attachment-local). Chromium keeps that for a picture and forgets it
 *  for a colour with `background-clip: border-box`; it is told so here, before the page is photographed. */
export function inPageClipLocal() {
  for (const el of document.body.querySelectorAll('*')) {
    const cs = getComputedStyle(el);
    if (cs.backgroundAttachment === 'local' && cs.backgroundClip === 'border-box') el.style.setProperty('background-clip', 'padding-box', 'important');
  }
}

/**
 * Rewrite the live page so that it looks the same with every scroller at offset 0. Returns `{ scrollers }`, or
 * `{ reason }` for a page this cannot express (the caller then throws the page away).
 */
export async function inPageUnscroll() {
  // A box that follows an anchor learns of a scroll with the next frame, not with the next layout.
  const frames = () => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r)));
  const px = (v) => Number.parseFloat(v) || 0;
  const all = [...document.body.querySelectorAll('*')];
  const set = (el, css) => { for (const [k, v] of Object.entries(css)) el.style.setProperty(k, v, 'important'); };
  const isOut = (cs) => cs.position === 'absolute' || cs.position === 'fixed';

  // Floats that fill more than one row get their places too: the runtimes lay a run of floats out as one row.
  const wrapped = all.map((el) => ({ el, height: getComputedStyle(el).height, kids: [...el.children]
    .map((kid) => ({ kid, cs: getComputedStyle(kid), old: kid.getBoundingClientRect() }))
    .filter(({ cs }) => cs.display !== 'none' && !isOut(cs)) }))
    .filter(({ kids }) => kids.every(({ cs }) => cs.float !== 'none') && kids.some(({ old }) => old.top >= kids[0].old.bottom));
  for (const { el, height, kids } of wrapped) {
    set(el, { height, ...(getComputedStyle(el).position === 'static' ? { position: 'relative' } : {}) });
    for (const { kid, cs } of kids) {
      set(kid, { width: cs.width, height: cs.height, position: 'absolute', float: 'none', top: '0px', left: '0px', bottom: 'auto', right: 'auto' });
    }
  }
  // Only now: one of these boxes may have stood below the floats of another.
  for (const { kids } of wrapped) {
    for (const { kid, old } of kids) {
      const now = kid.getBoundingClientRect();
      set(kid, { top: `${old.y - now.y}px`, left: `${old.x - now.x}px` });
    }
  }
  if (wrapped.length) await frames();

  // Where every positioned box stands now: some move with a scroller, some do not, some follow an anchor that does.
  const was = new Map(all.filter((el) => isOut(getComputedStyle(el))).map((el) => [el, el.getBoundingClientRect()]));
  // Plain insets for one box. Alignment and anchors take part in the first answer, so it is corrected until it fits.
  const place = async (el, old, always) => {
    for (let pass = 0; pass < 4; pass++) {
      if (pass) await frames();
      const now = el.getBoundingClientRect();
      const [dx, dy] = [old.x - now.x, old.y - now.y];
      if ((pass || !always) && Math.abs(dx) < 0.01 && Math.abs(dy) < 0.01) return;
      const cs = getComputedStyle(el);
      set(el, { width: cs.width, height: cs.height, top: `${px(cs.top) + dy}px`, left: `${px(cs.left) + dx}px`, bottom: 'auto', right: 'auto',
        'align-self': 'auto', 'justify-self': 'auto', 'position-area': 'none', 'position-try-fallbacks': 'none' });
    }
  };
  // A box on an anchor is cut loose first, while the anchor still stands where it belongs. A chain of anchors would
  // otherwise need an unknown number of frames to follow.
  const anchored = (cs) => !/^(|none|auto|normal)$/.test(cs.getPropertyValue('position-anchor'))
    || !/^(|none)$/.test(cs.getPropertyValue('position-try-fallbacks'));
  for (const [el, old] of was) if (anchored(getComputedStyle(el))) await place(el, old, true);
  const scrollers = all.filter((el) => el.scrollTop || el.scrollLeft)
    .map((el) => ({ el, x: el.scrollLeft, y: el.scrollTop, w: el.scrollWidth, h: el.scrollHeight }));

  // `background-attachment: local` belongs to the content (css-backgrounds-3 §2.5): its area is the whole scrollable one.
  // Clipped to the padding box it always fills the scroller, so it is an ordinary background with its picture moved.
  // Clipped to the content area it needs a box of its own behind the content, cut where the scroller cuts it.
  const layGround = async (el, own, { x, y, w, h }) => {
    if (own.backgroundAttachment !== 'local') return 'several background layers';
    // An rtl scroller starts at its right end: the content reaches to the left of the box.
    const area = [(own.direction === 'rtl' ? el.clientWidth - w : 0) - x, -y];
    const pad = ['Left', 'Top', 'Right', 'Bottom'].map((side) => px(own[`padding${side}`]));
    const ground = own.backgroundClip === 'content-box' ? document.createElement('div') : null;
    const from = area.map((v, i) => (ground ? Math.max(0, v + pad[i]) : 0));
    const to = area.map((v, i) => Math.min(i ? el.clientHeight : el.clientWidth, v + (i ? h : w) - pad[i + 2]));
    // Longhands, also where nothing changes: a `background` shorthand does not reach the document (SHORTHAND_CONFLICTS).
    const look = { 'background-attachment': 'scroll', 'background-clip': 'padding-box' };
    if (own.backgroundImage !== 'none') {
      const address = own.backgroundImage.match(/^url\("(.*)"\)$/)?.[1];
      if (!address || own.backgroundSize !== 'auto') return 'a local background of another kind';
      const img = new Image();
      img.src = address;
      await img.decode();
      const inset = own.backgroundOrigin === 'content-box' ? pad : [0, 0, 0, 0];
      const at = own.backgroundPosition.split(' ').map((v, i) => area[i] + inset[i] - from[i] + (
        v.endsWith('%') ? (px(v) / 100) * ((i ? h - img.naturalHeight : w - img.naturalWidth) - inset[i] - inset[i + 2]) : px(v)));
      Object.assign(look, { 'background-origin': 'padding-box', 'background-position': `${at[0]}px ${at[1]}px` });
    }
    if (!ground) { set(el, look); return null; }
    set(ground, { ...look, 'background-image': own.backgroundImage, 'background-repeat': own.backgroundRepeat, 'background-color': own.backgroundColor,
      display: 'block', position: 'absolute', margin: '0px', padding: '0px', border: '0px none', 'box-sizing': 'border-box',
      left: `${from[0]}px`, top: `${from[1]}px`, width: `${Math.max(0, to[0] - from[0])}px`, height: `${Math.max(0, to[1] - from[1])}px` });
    set(el, { 'background-image': 'none', 'background-color': 'transparent', ...(own.position === 'static' ? { position: 'relative' } : {}) });
    el.prepend(ground);
    return null;
  };

  /** Take boxes out of the flow; they are put back where they stood below. */
  const layFree = (el, own, kids) => {
    const inside = (kid) => (kid.firstElementChild ? kid.firstElementChild.getBoundingClientRect().y - kid.getBoundingClientRect().y : 0);
    const olds = kids.map((kid) => [kid, getComputedStyle(kid).width, getComputedStyle(kid).height, kid.getBoundingClientRect(), inside(kid)]);
    set(el, { height: own.height, columns: 'auto', ...(own.position === 'static' ? { position: 'relative' } : {}) });
    for (const [kid, width, height, old, deep] of olds) {
      set(kid, { position: 'absolute', float: 'none', clear: 'none', width, height, top: '0px', left: '0px', bottom: 'auto', right: 'auto' });
      // A free box holds the margin of its first child, which came out of it before (CSS2 §8.3.1): start that much higher.
      was.set(kid, new DOMRect(old.x, old.y - (inside(kid) - deep), old.width, old.height));
    }
  };

  for (const scroller of scrollers) {
    const { el, x, y } = scroller;
    const own = getComputedStyle(el);
    const inFlow = () => [...el.children].filter((kid) => getComputedStyle(kid).display !== 'none' && !isOut(getComputedStyle(kid)));
    const floats = inFlow().some((kid) => getComputedStyle(kid).float !== 'none' || getComputedStyle(kid).clear !== 'none');
    const columns = own.columnCount !== 'auto' || own.columnWidth !== 'auto';
    // Text directly in the scroller has no box to move: give it one.
    if ([...el.childNodes].some((n) => n.nodeType === 3 && n.data.trim())) {
      if (columns || floats || !/^(block|flow-root|inline-block)$/.test(own.display)) return { reason: `text in a scrolled ${own.display} with columns or floats` };
      const box = document.createElement('div');
      box.append(...el.childNodes);
      el.append(box);
    }
    const local = own.backgroundAttachment.includes('local');
    const flow = inFlow();
    // Columns that overflow, and floats a later box clears, are laid out by the browser alone: their boxes get plain
    // places. So does content over a ground, or a runtime could draw the ground over it.
    if (columns || floats || (local && own.backgroundClip === 'content-box')) {
      if (flow.some((kid) => kid.getClientRects().length > 1)) return { reason: 'broken boxes between columns or floats' };
      layFree(el, own, flow);
    }
    const refused = local && await layGround(el, own, scroller);
    if (refused) return { reason: refused };
    for (const child of flow) {
      const cs = getComputedStyle(child);
      if (isOut(cs)) continue;                                                  // put back below
      if (cs.display === 'contents') return { reason: 'display: contents in a scroller' };
      if (cs.position === 'sticky') return { reason: 'a sticky box in a scroller' };
      const [top, left] = cs.position === 'relative' ? [px(cs.top), px(cs.left)] : [0, 0];
      set(child, { position: 'relative', top: `${top - y}px`, left: `${left - x}px`, bottom: 'auto', right: 'auto' });
    }
    set(el, { 'scroll-snap-type': 'none' });
    el.scrollTop = 0;
    el.scrollLeft = 0;
    if (el.scrollTop || el.scrollLeft) return { reason: 'scroller does not return to its start' };
  }

  // Put the positioned boxes back where they stood.
  if (was.size) await frames();
  for (const [el, old] of was) await place(el, old);
  return { scrollers: scrollers.length };
}
