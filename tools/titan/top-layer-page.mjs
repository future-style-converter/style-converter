// tools/titan/top-layer-page.mjs — the in-page half of top-layer-bake.mjs (see there). Serialised into the page, so the
// functions below may use nothing from outside themselves.

/** Stop every transition where it is: one of `overlay` or `display` keeps a closed box on top only while it runs. */
export function inPageHoldTopLayer() {
  for (const a of document.getAnimations()) if (a instanceof CSSTransition) a.pause();
}

/**
 * Rewrite the live page so that it looks the same with an empty top layer. Returns `{ boxes, whole }` (`whole`: a
 * backdrop covers the page, `ring`: it has the focus), or
 * `{ reason }` for a page this cannot express (the caller then throws the page away).
 */
export async function inPageLowerTopLayer() {
  const px = (v) => Number.parseFloat(v) || 0;
  const frames = () => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r)));
  const set = (el, css) => { for (const [k, v] of Object.entries(css)) el.style.setProperty(k, v, 'important'); };
  if (document.fullscreenElement) return { reason: 'fullscreen' };
  // The used `overlay` says who is on top, also a box whose closing transition still runs (css-position-4 §3.4).
  const onTop = [...document.body.querySelectorAll('*')].filter((el) => getComputedStyle(el).overlay === 'auto');
  // A closed (or not yet raised) box that its author displays but hides: the structure extraction reads used sizes and
  // borders, not these two, and it cannot match a `[popover]` rule.
  for (const el of document.body.querySelectorAll('dialog, [popover]')) {
    const { visibility, opacity } = getComputedStyle(el);
    if (onTop.includes(el)) continue;
    if (visibility !== 'visible') set(el, { visibility });
    if (opacity !== '1') set(el, { opacity });
  }
  // Document order is the order of opening for one box, and a guess for more.
  if (onTop.length > 1) return { reason: `${onTop.length} boxes in the top layer` };
  if (!onTop.length) return { boxes: 0 };

  // Read everything first: writing one box changes the next answer.
  const el = onTop[0];
  const old = el.getBoundingClientRect();
  const cs = getComputedStyle(el);
  const ground = getComputedStyle(el, '::backdrop');
  // Flow-relative twins and used values of the box itself add nothing to the physical longhands.
  const twin = /(^|-)(block|inline)(-|$)|^(overlay|perspective-origin|transform-origin|-webkit-)|^(transition|animation)/;
  const probe = document.createElement('div');
  el.before(probe);
  const plain = getComputedStyle(probe);
  const look = Object.fromEntries([...cs].filter((n) => !twin.test(n) && cs.getPropertyValue(n) !== plain.getPropertyValue(n))
    .map((n) => [n, cs.getPropertyValue(n)]));
  probe.remove();
  // A dialog focuses itself. Chromium draws the `auto` ring as two lines, a blue one on the edge and a white one around it;
  // with that style and no focus, or in a runtime, it would look different.
  const ring = look['outline-style'] === 'auto';
  if (ring) {
    Object.assign(look, { 'outline-style': 'solid', 'outline-width': '2px', 'outline-offset': '-2px' });
    if (cs.boxShadow === 'none') look['box-shadow'] = 'rgb(255, 255, 255) 0px 0px 0px 1px';
  }
  const shown = ground.display !== 'none' && ground.visibility === 'visible'
    && (ground.backgroundColor !== 'rgba(0, 0, 0, 0)' || ground.backgroundImage !== 'none');
  const veil = shown && { left: ground.left, top: ground.top, width: ground.width, height: ground.height, opacity: ground.opacity,
    'background-color': ground.backgroundColor, 'background-image': ground.backgroundImage };
  if (veil && !['left', 'top', 'width', 'height'].every((n) => /px$/.test(veil[n]))) return { reason: 'a backdrop without a used box' };

  // The box itself becomes an ordinary one at its place in the document: `<dialog>` and `popover` have rules of the
  // browser's own that depend on being open.
  const box = document.createElement('div');
  for (const a of el.attributes) if (!/^(open|popover)$/.test(a.name)) box.setAttribute(a.name, a.value);
  box.append(...el.childNodes);
  el.replaceWith(box);
  const top = '2147483647';
  set(box, { ...look, position: 'absolute', 'z-index': top, bottom: 'auto', right: 'auto', width: cs.width || look.width, height: cs.height || look.height });
  for (const n of ['width', 'height', 'top', 'left']) if (look[n]) set(box, { [n]: look[n] });
  let whole = false;
  if (veil) {
    const div = document.createElement('div');
    set(div, { ...veil, display: 'block', position: 'absolute', 'z-index': top, margin: '0px', border: '0px none', padding: '0px' });
    box.before(div);
    const at = div.getBoundingClientRect();                      // measured from its containing block, wanted from the page
    set(div, { left: `${2 * px(veil.left) - at.x}px`, top: `${2 * px(veil.top) - at.y}px` });
    // A veil over the whole page colours the frame around the page as well, and the runtimes read that colour from the
    // canvas. Under a see-through veil the page then needs a ground of the canvas colour it had.
    whole = px(veil.width) >= innerWidth && px(veil.height) >= innerHeight;
    if (whole && (px(veil.opacity) < 1 || /^rgba/.test(veil['background-color']))) {
      const inked = [document.documentElement, document.body].map((e) => getComputedStyle(e).backgroundColor).find((c) => c !== 'rgba(0, 0, 0, 0)');
      const paper = document.createElement('div');
      set(paper, { display: 'block', position: 'absolute', 'z-index': '-1', top: '0px', left: '0px', width: `${document.documentElement.clientWidth}px`,
        height: `${document.documentElement.scrollHeight}px`, 'background-color': inked ?? 'rgb(255, 255, 255)' });
      document.body.prepend(paper);
    }
  }
  for (let pass = 0; pass < 4; pass++) {
    const now = box.getBoundingClientRect();
    const [dx, dy] = [old.x - now.x, old.y - now.y];
    if (Math.abs(dx) < 0.01 && Math.abs(dy) < 0.01) break;
    const at = getComputedStyle(box);
    set(box, { top: `${px(at.top) + dy}px`, left: `${px(at.left) + dx}px`,
      'align-self': 'auto', 'justify-self': 'auto', 'position-area': 'none', 'position-try-fallbacks': 'none' });
    await frames();
  }
  return { boxes: 1, whole, ring };
}
