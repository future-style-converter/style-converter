// Measures Chrome's layout beside floats. Writes vectors.json, raw.json and pages/*.html.
// Run: node measure.mjs   (headless only; REPO overridable)
import { writeFileSync, readFileSync, mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
const HERE = dirname(fileURLToPath(import.meta.url));
const REPO = process.env.REPO || process.cwd();
const require = createRequire(join(REPO, 'package.json'));
const puppeteer = (await import(pathToFileURL(require.resolve('puppeteer')).href)).default;
const ref = await import(pathToFileURL(join(REPO, 'tools/titan/capture-browser-ref.mjs')).href);
const AHEM = readFileSync(join(REPO, 'tools/wpt/fonts/Ahem.ttf')).toString('base64');
mkdirSync(join(HERE, 'pages'), { recursive: true });

const r2 = (v) => { const n = Math.round(v * 100) / 100; return n === 0 ? 0 : n; };
const deep = (o) => Array.isArray(o) ? o.map(deep) : o && typeof o === 'object'
  ? Object.fromEntries(Object.entries(o).map(([k, v]) => [k, deep(v)])) : typeof o === 'number' ? r2(o) : o;

// ---------- page building from a vector's own input ----------
const HEAD = `<!DOCTYPE html><meta charset="utf-8"><style>
@font-face{font-family:Ahem;src:url(data:font/ttf;base64,${AHEM}) format('truetype');font-display:block}
html,body{margin:0;padding:0}div,p{margin:0;padding:0}
body{font:10px/20px Ahem;-webkit-font-smoothing:none;text-rendering:geometricPrecision}
</style>`;
const sides = (a = [0, 0, 0, 0]) => `${a[0]}px ${a[1]}px ${a[2]}px ${a[3]}px`;
function itemHtml(it) {
  const s = [`margin:${sides(it.margins)}`];
  if (it.type === 'float') s.push(`float:${it.edge}`);
  if (it.clear) s.push(`clear:${it.clear}`);
  if (it.width != null) s.push(`width:${it.width}px`);
  if (it.height != null) s.push(`height:${it.height}px`);
  if (it.type === 'box') s.push(it.display === 'flow-root' ? 'display:flow-root' : 'overflow:hidden');
  if (it.padding) s.push(`padding:${sides(it.padding)}`);
  if (it.border) s.push(`border-style:solid;border-color:#000;border-width:${sides(it.border)}`);
  if (it.background) s.push('background:#ddd');
  if (it.fontSize) s.push(`font-size:${it.fontSize}px`);
  // unitless, as the real pages write it: Chrome snaps a number and a px length differently (see MEASURED.md)
  if (it.lineHeight) s.push(`line-height:${it.lineHeight / (it.fontSize ?? 10)}`);
  const inner = it.children ? it.children.map(itemHtml).join('') : (it.text ?? '');
  return `<div id="${it.id}" style="${s.join(';')}">${inner}</div>`;
}
function walkHtml(input) {
  const host = `<div id="host" style="width:${input.width}px;${input.topIsOpen ? '' : 'display:flow-root'}">${input.items.map(itemHtml).join('')}</div>`;
  return `${HEAD}<div id="origin" style="display:flow-root;width:${input.width}px">${host}</div>`;
}

// In-page: lines of the text nodes directly inside an element (or inside its inline descendants).
function pageLines(sel, lineHeight, offset) {
  const el = document.querySelector(sel), cs = getComputedStyle(el), b = el.getBoundingClientRect();
  const cx = b.left + parseFloat(cs.borderLeftWidth) + parseFloat(cs.paddingLeft);
  const cy = b.top + parseFloat(cs.borderTopWidth) + parseFloat(cs.paddingTop);
  const walker = document.createTreeWalker(el, NodeFilter.SHOW_TEXT);
  const chars = []; let n, at = 0, all = '';
  while ((n = walker.nextNode())) {
    for (let i = 0; i < n.data.length; i++, at++) {
      const g = document.createRange(); g.setStart(n, i); g.setEnd(n, i + 1);
      const q = g.getClientRects()[0]; all += n.data[i];
      if (q && q.width > 0) chars.push({ c: n.data[i], at, x: q.left, r: q.right, y: q.top, h: q.height });
    }
  }
  const lines = [];
  for (const c of chars) {
    let l = lines[lines.length - 1];
    if (!l || Math.abs(c.y + c.h / 2 - l.mid) > lineHeight / 2) lines.push(l = { mid: c.y + c.h / 2, chars: [] });
    l.chars.push(c);
  }
  return lines.map((l) => {
    const ink = l.chars.filter((c) => c.c.trim());
    const start = ink[0].at, end = ink[ink.length - 1].at + 1;
    return { top: ink[0].y - offset - cy, x: Math.min(...ink.map((c) => c.x)) - cx,
      right: Math.max(...ink.map((c) => c.r)) - cx, start, end, text: all.slice(start, end).replace(/\s+/g, ' ') };
  });
}

const browser = await puppeteer.launch({ headless: true, args: ref.BROWSER_LAUNCH_ARGS });
const page = await browser.newPage();
await page.setViewport({ width: 390, height: 900, deviceScaleFactor: 1 });
async function load(name, html) {
  const f = join(HERE, 'pages', `${name}.html`);
  if (html != null) writeFileSync(f, html);
  await page.goto(pathToFileURL(f).href, { waitUntil: 'load' });
  await page.evaluate(() => document.fonts.ready);
}
// Distance from a line's top to the top of its Range rect, taken from a float-free probe.
const offsets = new Map();
async function glyphOffset(style) {
  const key = JSON.stringify(style);
  if (!offsets.has(key)) {
    await page.evaluate((st) => {
      const d = document.createElement('div'); d.id = '__probe'; Object.assign(d.style, st);
      d.style.position = 'absolute'; d.style.left = '0'; d.style.top = '0'; d.textContent = 'x';
      document.body.appendChild(d);
    }, style);
    offsets.set(key, await page.evaluate(() => {
      const d = document.getElementById('__probe'), g = document.createRange(); g.selectNodeContents(d);
      const v = g.getClientRects()[0].top - d.getBoundingClientRect().top; d.remove(); return v;
    }));
  }
  return offsets.get(key);
}
// Lines with the room each had: left edge from left-aligned text, right edge from right-aligned text.
async function roomLines(sel) {
  const st = await page.$eval(sel, (e) => { const c = getComputedStyle(e);
    return { fontFamily: c.fontFamily, fontSize: c.fontSize, fontWeight: c.fontWeight, fontStyle: c.fontStyle, lineHeight: c.lineHeight }; });
  const lh = parseFloat(st.lineHeight), off = await glyphOffset(st);
  const left = await page.evaluate(pageLines, sel, lh, off);
  const inner = await page.$eval(sel, (e) => { const c = getComputedStyle(e); return e.getBoundingClientRect().width - [c.paddingLeft, c.paddingRight, c.borderLeftWidth, c.borderRightWidth].reduce((a, v) => a + parseFloat(v), 0); });
  await page.$eval(sel, (e) => { e.style.textAlign = 'right'; });
  const right = await page.evaluate(pageLines, sel, lh, off);
  await page.$eval(sel, (e) => { e.style.textAlign = ''; });
  if (left.map((l) => l.text).join('|') !== right.map((l) => l.text).join('|')) throw new Error(`${sel}: alignment changed breaks`);
  return { lineHeight: lh, lines: left.map((l, i) => ({ y: l.top, x: l.x, // a word wider than its box overflows to the right even when right-aligned: the room ends at the box
    width: Math.min(right[i].right, inner) - l.x, text: l.text, start: l.start, end: l.end })) };
}
function toPieces(lines) {
  const out = [];
  for (const l of lines) {
    const p = out[out.length - 1];
    if (p && Math.abs(p.x - l.x) < 0.02 && Math.abs(p.width - l.width) < 0.02) { p.end = l.end; p.lines.push(l.text); }
    else out.push({ start: l.start, end: l.end, x: l.x, y: l.y, width: l.width, lines: [l.text] });
  }
  return out;
}
// Border box and margin box of an element, relative to a content corner.
async function boxOf(sel, originSel = '#origin') {
  return page.evaluate((s, o) => {
    const e = document.querySelector(s), h = document.querySelector(o), c = getComputedStyle(e), hc = getComputedStyle(h);
    const b = e.getBoundingClientRect(), hb = h.getBoundingClientRect(), p = (v) => parseFloat(v) || 0;
    const x = b.left - hb.left - p(hc.borderLeftWidth) - p(hc.paddingLeft);
    const y = b.top - hb.top - p(hc.borderTopWidth) - p(hc.paddingTop);
    return { x, y, width: b.width, height: b.height, marginBox: { x: x - p(c.marginLeft), y: y - p(c.marginTop),
      width: b.width + p(c.marginLeft) + p(c.marginRight), height: b.height + p(c.marginTop) + p(c.marginBottom) },
      margins: [p(c.marginTop), p(c.marginRight), p(c.marginBottom), p(c.marginLeft)] };
  }, sel, originSel);
}

const vectors = [], raw = {};
const allItems = (items) => items.flatMap((i) => [i, ...(i.children ? allItems(i.children) : [])]);
async function walk(name, question, rule, input) {
  await load(name, walkHtml(input));
  const placed = [], texts = [];
  for (const it of allItems(input.items)) {
    const b = await boxOf(`#${it.id}`); delete b.margins;
    placed.push({ id: it.id, ...b });
    if (it.text != null && it.type !== 'float') {
      const t = await roomLines(`#${it.id}`);
      // line coordinates are moved into the origin's frame
      const cx = b.x + (it.border?.[3] ?? 0) + (it.padding?.[3] ?? 0), cy = b.y + (it.border?.[0] ?? 0) + (it.padding?.[0] ?? 0);
      texts.push({ id: it.id, lineHeight: t.lineHeight, lineCount: t.lines.length,
        pieces: toPieces(t.lines.map((l) => ({ ...l, x: l.x + cx, y: l.y + cy }))) });
    }
  }
  const height = (await boxOf('#origin')).height;
  vectors.push({ name, question, rule, kind: 'walk', input, expected: { placed, texts, height } });
}
const F = (id, edge, width, height, more = {}) => ({ id, type: 'float', edge, width, height, ...more });
const B = (id, more = {}) => ({ id, type: 'block', ...more });
const X = (id, more = {}) => ({ id, type: 'box', ...more });
async function pieces(name, question, rule, width, floats, text, more = {}) {
  const items = [...floats.map((f, i) => F(`f${i}`, f[0], f[1], f[2])), B('t', { text, ...more })];
  await load(name, walkHtml({ width, topIsOpen: false, items }));
  const rects = [];
  for (let i = 0; i < floats.length; i++) {
    const { marginBox: m } = await boxOf(`#f${i}`);
    rects.push({ edge: floats[i][0], x0: m.x, y0: m.y, x1: m.x + m.width, y1: m.y + m.height });
  }
  const t = await roomLines('#t');
  const height = (await boxOf('#t')).height;
  vectors.push({ name, question, rule, kind: 'pieces',
    input: { text, lineHeight: t.lineHeight, advancePx: more.fontSize ?? 10, band: { width, rects } },
    expected: { pieces: toPieces(t.lines), height } });
}

const LOOSE = 'Loose text that is long enough to need a second line and a third';
const TEN = 'one two three four five six seven eight nine ten';
const WORDS = 'aaaa bbbb cccc dddd eeee ffff gggg hhhh iiii jjjj kkkk llll mmmm nnnn oooo pppp qqqq rrrr ssss tttt uuuu vvvv wwww xxxx';

// ---------- section 8 small vectors ----------
await pieces('two-floats', 's8', ['R4'], 300, [['left', 60, 30], ['right', 60, 30]], LOOSE);
await pieces('edge-touches', 's8/M3', ['R4'], 200, [['right', 70, 40]], TEN);
await pieces('edge-overlaps-0.4', 's8/M3', ['R4'], 200, [['right', 70, 40.4]], TEN);
await pieces('long-first-word', 's8/M4', ['R4'], 200, [['left', 80, 50]], 'incomprehensible words follow');
await walk('does-not-fit', 's8', ['R2', 'R5'], { width: 200, topIsOpen: false, items: [
  F('a', 'left', 120, 30), F('b', 'right', 100, 30), X('c', { width: 150, height: 20 })] });
// ---------- M1 margins (first four are the section 8 table) ----------
for (const [mb, mt] of [[16, 16], [0, 16], [16, 0], [8, 20]]) {
  await walk(`margins-${mb}-${mt}`, 'M1', ['R1', 'R2', 'R3'], { width: 200, topIsOpen: false, items: [
    B('a', { height: 20, margins: [0, 0, mb, 0] }), F('f', 'left', 50, 60), B('b', { height: 20, margins: [mt, 0, 0, 0] })] });
}
// ---------- M2 float first ----------
for (const open of [true, false]) {
  const n = open ? 'open' : 'closed';
  await walk(`float-first-${n}-top`, 'M2', ['R7'], { width: 200, topIsOpen: open, items: [
    F('f', 'left', 50, 60), B('b', { height: 20, margins: [16, 0, 0, 0] })] });
  await walk(`float-first-${n}-top-text`, 'M2', ['R7'], { width: 200, topIsOpen: open, items: [
    F('f', 'left', 50, 30), B('t', { text: TEN, margins: [16, 0, 0, 0] })] });
}
// ---------- M3 overlap ----------
for (const [n, h] of [['1', 41], ['1-64', 40 + 1 / 64], ['2-64', 40 + 2 / 64], ['0.01', 40.01]]) {
  await pieces(`edge-overlaps-${n}`, 'M3', ['R4'], 200, [['right', 70, h]], TEN);
}
// ---------- M4 ----------
await pieces('long-first-word-two-floats', 'M4', ['R4'], 200, [['left', 80, 30], ['right', 60, 50]], 'incomprehensible words follow');
await pieces('long-word-in-second-line', 'M4', ['R4'], 200, [['left', 80, 70]], 'one two incomprehensible words follow');
// ---------- M5 line box vs letters ----------
await pieces('lineheight-2-box-overlaps-letters-do-not', 'M5', ['R4'], 200, [['right', 70, 24]], TEN, { lineHeight: 20, fontSize: 10 });
await pieces('lineheight-0.85-letters-overlap-box-does-not', 'M5', ['R4'], 300, [['right', 100, 16.5]], 'one two three four five six seven', { lineHeight: 17, fontSize: 20 });
await pieces('lineheight-0.85-box-overlaps-by-0.5', 'M5', ['R4'], 300, [['right', 100, 17.5]], 'one two three four five six seven', { lineHeight: 17, fontSize: 20 });
// ---------- M6 clear (first two are the section 8 rows) ----------
for (const ph of [30, 45, 40, 39]) {
  await walk(`clear-margin-20-block-ends-${ph}`, 'M6', ['R3'], { width: 200, topIsOpen: false, items: [
    F('f', 'left', 50, 60), B('a', { height: ph }), B('b', { height: 20, margins: [20, 0, 0, 0], clear: 'both' })] });
}
// ---------- M7 first letter sizes, 26.4 lines ----------
for (const [n, h, mt] of [['52.41', 48.9531, 3.456], ['53', 53, 0]]) {
  await walk(`first-letter-${n}`, 'M7', ['R2', 'R4'], { width: 318, topIsOpen: false, items: [
    F('f', 'left', 56.2031, h, { margins: [mt, 5.76, 0, 0] }), B('t', { text: WORDS, lineHeight: 26.4 })] });
}
await walk('lines-26.4-eight', 'M7', ['R4'], { width: 318, topIsOpen: false, items: [
  F('f', 'right', 159.094, 148.688), B('t', { text: WORDS + ' ' + WORDS.slice(0, 89), lineHeight: 26.4 })] });
// float bottoms within a fraction of the third line's top (2 x 26.4 = 52.8)
for (const h of [52.75, 52.79, 52.8, 52.82]) {
  await pieces(`lines-26.4-float-${h}`, 'M7', ['R4'], 318, [['left', 60, h]], WORDS, { lineHeight: 26.4 });
}
// ---------- M8 formatting contexts ----------
const fl = () => F('f', 'left', 50, 40);
for (const ml of [0, 10, 30, 70]) {
  await walk(`bfc-auto-margin-left-${ml}`, 'M8', ['R5'], { width: 200, topIsOpen: false, items: [
    fl(), X('c', { height: 20, margins: [0, 0, 0, ml] })] });
}
for (const [n, more] of [['fits', { width: 150 }], ['misses-by-1', { width: 151 }],
  ['fits-margin-left-30', { width: 150, margins: [0, 0, 0, 30] }],
  ['141-margin-left-60', { width: 141, margins: [0, 0, 0, 60] }],
  ['150-margin-left-60', { width: 150, margins: [0, 0, 0, 60] }],
  ['151-margin-left-30', { width: 151, margins: [0, 0, 0, 30] }],
  ['margin-right-10', { width: 150, margins: [0, 10, 0, 0] }]]) {
  await walk(`bfc-width-${n}`, 'M8', ['R5'], { width: 200, topIsOpen: false, items: [fl(), X('c', { height: 20, ...more })] });
}
await walk('bfc-auto-margin-right-20', 'M8', ['R5'], { width: 200, topIsOpen: false, items: [fl(), X('c', { height: 20, margins: [0, 20, 0, 0] })] });
for (const mr of [30, 70]) {
  await walk(`bfc-auto-right-float-margin-right-${mr}`, 'M8', ['R5'], { width: 200, topIsOpen: false, items: [
    F('f', 'right', 50, 40), X('c', { height: 20, margins: [0, mr, 0, 0] })] });
}
for (const w of [199, 199.5, 200]) {
  await walk(`bfc-auto-room-${200 - w}`, 'M8', ['R5'], { width: 200, topIsOpen: false, items: [F('f', 'left', w, 40), X('c', { height: 20 })] });
}
await walk('bfc-auto-room-0.5-with-text', 'M8', ['R5'], { width: 200, topIsOpen: false, items: [F('f', 'left', 199.5, 40), X('c', { text: 'one' })] });
for (const d of ['hidden', 'flow-root']) {
  await walk(`bfc-wide-word-${d}`, 'M8', ['R5'], { width: 200, topIsOpen: false, items: [
    fl(), X('c', { text: 'incomprehensible words', display: d })] });
}
await walk('bfc-float-ends-inside-box', 'M8', ['R5'], { width: 200, topIsOpen: false, items: [F('f', 'left', 50, 10), X('c', { text: TEN })] });
await walk('comment-body-21', 's8', ['R5', 'R6'], { width: 330, topIsOpen: false, items: [
  F('f', 'left', 40, 40, { margins: [0, 10, 0, 0] }), X('c', { height: 21 })] });
await walk('comment-body-120.5', 's8', ['R5', 'R6'], { width: 330, topIsOpen: false, items: [
  F('f', 'left', 40, 40, { margins: [0, 10, 0, 0] }), X('c', { height: 120.5 })] });
// ---------- M9 padded block with background ----------
for (const edge of ['left', 'right']) {
  await walk(`padded-background-${edge}-float`, 'M9', ['R8', 'R11'], { width: 300, topIsOpen: false, items: [
    F('f', edge, 60, 50), B('t', { text: LOOSE, padding: [10, 10, 10, 10], border: [2, 2, 2, 2], background: true })] });
}
await walk('nested-block-margin-left', 'M9', ['R8'], { width: 300, topIsOpen: false, items: [
  F('f', 'left', 60, 50), B('o', { margins: [0, 0, 0, 20], padding: [10, 10, 10, 10], background: true,
    children: [B('t', { text: LOOSE })] })] });
await walk('padding-wider-than-float', 'M9', ['R8'], { width: 300, topIsOpen: false, items: [
  F('f', 'left', 30, 50), B('t', { text: LOOSE, padding: [0, 0, 0, 40], background: true })] });

// ---------- examples: the real pages, framed as the reference capture frames them ----------
const frame = await ref.canvasFrameCss();
async function openPage(name) {
  await page.setViewport({ width: ref.REF_RENDER_WIDTH, height: ref.REF_RENDER_MIN_HEIGHT, deviceScaleFactor: 1 });
  await load(`example-${name}`, null);
  await page.addStyleTag({ content: frame });
  await page.evaluate(async () => { await document.fonts.ready; await Promise.all([...document.images].map((i) => i.decode().catch(() => {}))); });
  offsets.clear();
}
const mark = (map) => page.evaluate((m) => { for (const [id, [s, i]] of Object.entries(m)) document.querySelectorAll(s)[i].id = id; }, map);
async function example(name, rule, file, hostSel, items, extra = {}) {
  await openPage(file);
  await mark(Object.fromEntries(items.map((it) => [it.id, it.at])));
  await mark({ host: [hostSel, 0] });
  const input = { width: await page.$eval('#host', (e) => { const c = getComputedStyle(e); return e.getBoundingClientRect().width - [c.paddingLeft, c.paddingRight, c.borderLeftWidth, c.borderRightWidth].reduce((a, v) => a + parseFloat(v), 0); }), items: [] };
  const placed = [], texts = [];
  for (const it of items) {
    const b = await boxOf(`#${it.id}`, '#host');
    const item = { id: it.id, type: it.type, margins: b.margins };
    delete b.margins;
    if (it.edge) item.edge = it.edge;
    if (it.clear) item.clear = it.clear;
    if (it.type === 'float' || !it.text) Object.assign(item, { width: b.width, height: b.height });
    if (it.text) {
      const t = await roomLines(`#${it.id}`);
      item.lineHeight = t.lineHeight; item.lineCount = t.lines.length;
      texts.push({ id: it.id, lineHeight: t.lineHeight, lineCount: t.lines.length, height: b.height,
        pieces: toPieces(t.lines.map((l) => ({ ...l, x: l.x + b.x, y: l.y + b.y }))) });
    }
    input.items.push(item); placed.push({ id: it.id, ...b });
  }
  const hostBox = await boxOf('#host', 'body');
  vectors.push({ name, question: 's8', rule, kind: 'walk', input: { ...input, ...extra },
    expected: { placed, texts, hostPageY: hostBox.y, hostHeight: hostBox.height } });
}
await example('example-A-recipe', ['R2', 'R3', 'R4'], 'recipe-floated-photo', '.recipe-card', [
  { id: 'h1', type: 'block', at: ['.recipe-card h1', 0], text: true },
  { id: 'photo', type: 'float', edge: 'right', at: ['.recipe-photo', 0] },
  { id: 'summary', type: 'block', at: ['.summary', 0], text: true },
  { id: 'list', type: 'box', clear: 'both', at: ['.meta', 0] }]);

// Blog: the pull quote and what follows it; coordinates from the bottom of the block before (B).
await openPage('blog-pull-quote-drop-cap');
await mark({ host: ['.entry-content', 0], before: ['.entry-content p', 1], quote: ['.pullquote', 0], after: ['.entry-content p', 3], head: ['.entry-content h2', 0] });
{
  const before = await boxOf('#before', '#host'), Bb = before.y + before.height;
  const q = await boxOf('#quote', '#host'), a = await boxOf('#after', '#host'), h = await boxOf('#head', '#host');
  const t = await roomLines('#after');
  const down = (b) => { const { margins, ...rest } = b; return { ...rest, y: rest.y - Bb, marginBox: { ...rest.marginBox, y: rest.marginBox.y - Bb } }; };
  const width = await page.$eval('#host', (e) => e.getBoundingClientRect().width);
  vectors.push({ name: 'example-B-blog-pull-quote', question: 's8', rule: ['R2', 'R3', 'R4'], kind: 'walk',
    input: { width, heldMarginBefore: before.margins[2], items: [
      { id: 'quote', type: 'float', edge: 'right', margins: q.margins, width: q.width, height: q.height },
      { id: 'after', type: 'block', margins: a.margins, lineHeight: t.lineHeight, lineCount: t.lines.length },
      { id: 'head', type: 'block', margins: h.margins, height: h.height }] },
    expected: { placed: [{ id: 'quote', ...down(q) }, { id: 'after', ...down(a) }, { id: 'head', ...down(h) }],
      texts: [{ id: 'after', lineHeight: t.lineHeight, lineCount: t.lines.length, height: a.height,
        pieces: toPieces(t.lines.map((l) => ({ ...l, x: l.x + a.x, y: l.y + a.y - Bb }))) }] } });
}
// First letter: a script cannot read the pseudo-element's box, so only its lines are measured.
await openPage('blog-pull-quote-drop-cap');
await mark({ first: ['.has-drop-cap', 0] });
{
  const t = await roomLines('#first');
  const all = t.lines[0].start === 0 ? t.lines.slice(1) : t.lines; // the letter's own rect forms a row of its own
  const e = await page.$eval('#first', (n) => ({ width: n.getBoundingClientRect().width, height: n.getBoundingClientRect().height, text: n.textContent }));
  vectors.push({ name: 'example-B-blog-first-letter', question: 's8/M7', rule: ['R2', 'R4'], kind: 'pieces',
    input: { text: e.text, textStart: 1, lineHeight: t.lineHeight, lineCount: all.length, band: { width: e.width, rects: [
      // right edge = x of the short lines (measured); bottom = margin-top 3.456 + 0.85 x 57.6 (from the CSS, not measured)
      { edge: 'left', x0: 0, y0: 0, x1: all[0].x, y1: 3.456 + 0.85 * 57.6 }] } },
    expected: { pieces: toPieces(all), height: e.height } });
}
await example('example-news', ['R2', 'R3', 'R4'], 'news-article-floated-photo', '.article', [
  { id: 'byline', type: 'block', at: ['.byline', 0] },
  { id: 'figure', type: 'float', edge: 'left', at: ['.figure', 0] },
  { id: 'p1', type: 'block', at: ['.article > p', 2], text: true }]);
await example('example-comment', ['R5', 'R6'], 'comment-thread', '.comment-body', [
  { id: 'avatar', type: 'float', edge: 'left', at: ['.comment-avatar', 0] },
  { id: 'content', type: 'box', at: ['.comment-content', 0] }]);

// ---------- M10: only recorded ----------
await page.setViewport({ width: 390, height: 900, deviceScaleFactor: 1 });
offsets.clear();
const rel = (sel) => page.$$eval(sel, (els) => els.map((e) => { const r = e.getBoundingClientRect(); return { x: r.left, y: r.top, width: r.width, height: r.height }; }));
const flo = (e) => `<div style="float:${e};width:60px;height:30px;background:#999"></div>`;
await load('m10-markers', `${HEAD}<div style="width:200px;display:flow-root">${flo('left')}<ul style="margin:0;padding-left:20px"><li id="a">one two</li><li>three</li><li>four</li></ul></div>`);
raw.markers = { items: await rel('li'), lines: (await roomLines('#a')).lines };
await page.screenshot({ path: join(HERE, 'm10-markers.png'), clip: { x: 0, y: 0, width: 200, height: 80 } });
await load('m10-justify', `${HEAD}<div style="width:200px;display:flow-root">${flo('right')}<div id="j" style="text-align:justify">${TEN}</div></div>`);
raw.justify = await page.evaluate(pageLines, '#j', 20, await glyphOffset({ font: '10px/20px Ahem' }));
for (const e of ['left', 'right']) {
  await load(`m10-rtl-${e}-float`, `${HEAD}<div style="width:200px;display:flow-root" dir="rtl">${flo(e)}<div id="j">${TEN}</div></div>`);
  raw[`rtl_${e}`] = (await roomLines('#j')).lines;
}
await load('m10-table', `${HEAD}<div style="width:200px;display:flow-root">${flo('left')}<table id="a" style="border-spacing:0"><tr><td style="padding:0">one two</td></tr></table><table id="b" style="border-spacing:0;width:100%"><tr><td style="padding:0">three</td></tr></table></div>`);
raw.tables = await rel('table');
// R11: what is on top where a float overlaps the background of a later block
await load('m9-paint-order', `${HEAD}<div style="width:200px;display:flow-root">${flo('left').replace('<div', '<div id="fl"')}<div id="bg" style="background:#ddd;height:30px"></div></div>`);
raw.topAtFloat = await page.evaluate(() => document.elementFromPoint(30, 15).id);

const version = await browser.version();
await browser.close();
const note = [
  `Measured in headless ${version}, deviceScaleFactor 1, CSS px, two decimals (Chrome layout grid is 1/64 px).`,
  'Every vector: name, question (M1-M9 or s8), rule (DESIGN-float.md section 6), kind, input, expected.',
  'margins/padding/border are [top,right,bottom,left]. A missing field is zero/absent. Item type: float | block | box (formatting context: overflow hidden, or flow-root when display says so).',
  'kind "pieces": input.band.rects are float margin boxes; text is drawn with advancePx per character (Ahem: font size = advance); expected.pieces[].start/end are UTF-16 offsets, end exclusive, spaces at line ends excluded; x/width are the room the line had (measured with left- and right-aligned text), y the line top.',
  'kind "walk": coordinates are from the content corner of the host; for topIsOpen=true from the point where the host would start without the collapsed margin. placed x,y,width,height is the BORDER box; marginBox is the margin box. texts[] holds the pieces of each block with text, x,y in the same frame.',
  'Synthetic text blocks use 10px Ahem, line height 20 unless the item says fontSize/lineHeight.',
  'example-*: real pages at viewport 358 with the reference capture frame (canvasFrameCss). Their text is in system fonts, so a unit test feeds lineCount and compares piece x/y/width; the line strings are informative only.',
  'example-B-*: see input; y in example-B-blog-pull-quote is measured from the bottom of the block before (B).',
  'Line heights and fractional sizes: Chrome snaps to 1/64 px (26.4 lays out as 26.390625). Arithmetic on the unsnapped value differs by more than the tolerance; see MEASURED.md.',
  'M10 is not a vector; see MEASURED.md.',
];
writeFileSync(join(HERE, 'vectors.json'), JSON.stringify({ _note: note, tolerance: 0.01, vectors: deep(vectors) }, null, 1) + '\n');
writeFileSync(join(HERE, 'raw.json'), JSON.stringify(deep(raw), null, 1) + '\n');
console.log(vectors.length, 'vectors;', version);
