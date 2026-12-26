// tools/titan/bidi-joined-runs.mjs — wave 59 lane L6 unit U1: Arabic words that
// touch across an inline box boundary.
//
// THE DEFECT, seen in css-text/boundary-shaping-009 and -010: the bake writes
// one positioned box per text node, so the letters on both sides of a boundary
// are shaped alone and take their end-of-word forms.
//
// THE RULE (css-text-3 §1.4, "boundary shaping"): shaping goes on across an
// inline box boundary unless margin, border or padding between the two is not
// zero, or the font changes. Read from the geometry: right-to-left runs of one
// line with nothing between them, whose letters join, are ONE word and become
// one run box. Pieces of another colour are spans inside it, so the text stack
// joins the letters itself and a wider font cannot push one piece into the next.
// (Zero width joiners at the seam were tried: Chromium takes a string that
// OPENS with one out of the fallback font and draws it unjoined.)
//
// A stated departure from "Chromium is the oracle", as in bidi-used-hyphen.mjs:
// Chromium looks for the gap on the start/end side of the PARAGRAPH, so under
// `direction: ltr` it joins across a gap and breaks where there is none. Hence
// the width of every word is measured for the string that is sent, and the
// right edge of the line's first word stays put.
//
// A span in the joined text carries a colour and nothing else. An inline box with
// more than that (opacity, visibility, a border, ...) keeps its letters.
//
// `joinTouchingRuns` is pure; `measureJoinedRuns` asks the page for advances.

/** Same tolerance as the run grouper: adjacent glyph boxes abut exactly. */
const TOUCH_EPS = 0.75;
/** Below this a measured advance only repeats the 2-decimal rounding. */
const WIDTH_EPS = 0.05;

const ARABIC = /\p{Script=Arabic}/u;
/** Letters that join to the letter before them only, or to none (Unicode
 *  ArabicShaping types R and U): nothing joins after them. */
const ENDS_A_JOIN = /[\u0621-\u0625\u0627\u0629\u062f-\u0632\u0648\u0671-\u0677\u0688-\u0699\u06c0\u06c3-\u06cb\u06cd\u06cf\u06d2\u06d3\u06d5\u06ee\u06ef]/;
/** Type U: does not join on either side. */
const STANDS_ALONE = /[\u0621\u0674\u06d5]/;

/** The base letters of a string: vowel signs are transparent to joining. */
const letters = (s) => [...s].filter((c) => !/\p{M}/u.test(c));

/** Would the last letter of `a` and the first of `b` be drawn joined? */
export function lettersJoin(a, b) {
  const last = letters(a).at(-1) ?? '', first = letters(b)[0] ?? '';
  const joins = (c) => ARABIC.test(c) && /\p{L}/u.test(c);
  return joins(last) && joins(first) && !ENDS_A_JOIN.test(last) && !STANDS_ALONE.test(first);
}

const FONT_KEYS = ['fontFamily', 'fontSize', 'fontStyle', 'fontWeight', 'letterSpacing', 'wordSpacing', 'textTransform'];
const sameFont = (a, b) => FONT_KEYS.every((k) => a[k] === b[k]);
const isArabicRun = ({ run }) => run.dir === 'rtl' && ARABIC.test(run.text);
const sameLine = (a, b) => Math.abs(a.y - b.y) <= TOUCH_EPS && Math.abs(a.height - b.height) <= TOUCH_EPS;
const r2 = (n) => Math.round(n * 100) / 100;

/** The key of one measured advance: the string and all that sets its font. */
const widthKey = (text, style) => JSON.stringify([text, ...FONT_KEYS.map((k) => style[k])]);

/**
 * The text nodes of one owner, an Arabic word cut by a merged `<span>` put
 * together again: `ال<span>سل</span>ام`. It has to happen before the glyph
 * boxes are grouped, because a ligature over the seam (lam and alef here) gives
 * the second letter no box of its own, and a node that opens with such a letter
 * would lose it. `follows` is the walker's mark that nothing stands between.
 */
export function joinTextNodes(texts) {
  const out = [];
  for (const t of texts) {
    const before = out.at(-1);
    const string = (x) => x.chars.map((c) => c.c).join('');
    if (t.follows && !t.hyphen && !before.hyphen && before.style.color === t.style.color
        && sameFont(before.style, t.style) && lettersJoin(string(before), string(t))) {
      out[out.length - 1] = { ...before, chars: [...before.chars, ...t.chars] };
    } else out.push(t);
  }
  return out;
}

/**
 * What an inline box does to its text beyond colour, font and place: the names
 * of the computed properties that differ from a bare `<span>` in the same spot.
 * A page function (bidi-bake.mjs passes it to its walker), so it stands alone.
 */
export function inlineExtras(el) {
  // The run restates these, or its measured box holds them already.
  const carried = /^(color|font-(family|size|style|weight)|(letter|word)-spacing|text-transform|direction|unicode-bidi|line-height|vertical-align|(margin|padding)-.*|(transform|perspective)-origin)$/;
  const style = getComputedStyle(el);
  // Read before the probe goes in: it could end a `:last-child`.
  const mine = [...style].map((name) => [name, style.getPropertyValue(name)]);
  const color = style.color;
  const probe = document.createElement('span');
  probe.style.setProperty('all', 'unset', 'important');
  el.parentElement.append(probe);
  const bare = getComputedStyle(probe);
  // `currentcolor` values follow the colour.
  const follows = (name, value) => value === color && bare.getPropertyValue(name) === bare.color;
  const extras = mine.filter(([name, value]) =>
    !carried.test(name) && value !== bare.getPropertyValue(name) && !follows(name, value)).map(([name]) => name);
  probe.remove();
  return extras;
}

/** The nearest box around a run that is not an inline box: its paragraph. */
function paragraphOf(key, displays) {
  const path = key.split('.');
  while (path.length > 1 && displays.get(path.join('.')) === 'inline') path.pop();
  return path.join('.');
}

/** The Arabic runs of each line of each paragraph, the first word (the one on
 *  the right) first. */
function linesOfRuns(runsByPath, elements) {
  const displays = new Map(elements.map((e) => [e.path.join('.'), e.display]));
  const all = [...runsByPath].flatMap(([key, list]) => list.map((e) => ({ ...e, key, entry: e, block: paragraphOf(key, displays) })))
    .filter(isArabicRun);
  const lines = [];
  for (const e of all) {
    const line = lines.find((l) => l[0].block === e.block && sameLine(l[0].run, e.run));
    if (line) line.push(e); else lines.push([e]);
  }
  return lines.map((l) => l.sort((a, b) => (b.run.x + b.run.width) - (a.run.x + a.run.width)));
}

/** Can the letters of these runs leave their boxes up to the common owner? */
function canLeaveTheirBoxes(parts, extras) {
  const owner = commonOwner(parts).split('.').length;
  return parts.every((p) => {
    const path = p.key.split('.');
    return path.slice(owner).every((_, i) => !extras.get(path.slice(0, owner + i + 1).join('.'))?.length);
  });
}

/** Does `b`, the next run to the left, belong to the same word as `a`? */
const touches = (a, b, extras) => Math.abs(a.run.x - (b.run.x + b.run.width)) <= TOUCH_EPS
  && sameFont(a.style, b.style) && lettersJoin(a.run.text, b.run.text) && canLeaveTheirBoxes([a, b], extras);

/** Every line as words, `[[{ parts, text, gap, painted }]]`: `parts` are the
 *  runs of the word in reading order, `gap` the space to the word on its right,
 *  `painted` its width on the page. */
function linesOfWords(runsByPath, elements) {
  const extras = new Map(elements.map((e) => [e.path.join('.'), e.inlineExtras]));
  return linesOfRuns(runsByPath, elements).map((line) => {
    const words = [];
    line.forEach((e, i) => {
      const before = line[i - 1];
      if (before && touches(before, e, extras)) { words.at(-1).parts.push(e); return; }
      words.push({ parts: [e], gap: before ? before.run.x - (e.run.x + e.run.width) : 0 });
    });
    for (const w of words) {
      w.text = w.parts.map((p) => p.run.text).join('');
      w.painted = w.parts[0].run.x + w.parts[0].run.width - w.parts.at(-1).run.x;
    }
    return words;
  });
}

/** The owner of a joined word: the innermost element around all its parts. */
function commonOwner(parts) {
  const [first, ...rest] = parts.map((p) => p.key.split('.'));
  let n = first.length;
  for (const k of rest) while (first.slice(0, n).join('.') !== k.slice(0, n).join('.')) n--;
  return first.slice(0, n).join('.');
}

/**
 * Rewrite the Arabic runs of `runsByPath` (owner path -> [{ run, style }]) in
 * place; `elements` are the walk's records. `widths` holds the advances
 * measureJoinedRuns read; without them (or when one of a line is missing) that
 * line stays as Chromium painted it. A word of several colours carries
 * `spans: [{ text, color }]` for the pieces behind its first one.
 */
export function joinTouchingRuns(runsByPath, elements, widths) {
  if (!widths) return;
  for (const line of linesOfWords(runsByPath, elements)) {
    const measured = line.map((w) => widths[widthKey(w.text, w.parts[0].style)]);
    if (!measured.every((w) => w > 0)) continue;
    const width = measured.map((m, i) => (Math.abs(m - line[i].painted) <= WIDTH_EPS ? line[i].painted : m));
    if (line.every((w, i) => w.parts.length === 1 && width[i] === w.painted)) continue;
    let right = line[0].parts[0].run.x + line[0].parts[0].run.width;
    line.forEach((w, i) => {
      right -= i === 0 ? 0 : w.gap;
      const [head, ...rest] = w.parts;
      const box = { ...head.run, x: r2(right - width[i]), width: r2(width[i]) };
      right -= width[i];
      const owner = commonOwner(w.parts);
      // An owner without a run of its own cannot take one here.
      if (!runsByPath.has(owner)) runsByPath.set(owner, []);
      const spans = [];
      for (const p of rest) {
        const into = spans.at(-1) ?? null;
        const sameAsBefore = p.style.color === (into?.color ?? head.style.color);
        if (sameAsBefore && into) into.text += p.run.text;
        else if (sameAsBefore) box.text += p.run.text;
        else spans.push({ text: p.run.text, color: p.style.color });
      }
      for (const p of w.parts) runsByPath.get(p.key).splice(runsByPath.get(p.key).indexOf(p.entry), 1, null);
      const joined = { run: box, style: head.style, ...(spans.length ? { spans } : {}) };
      // A word keeps the place of its first part, so the painting order stays.
      const list = runsByPath.get(owner);
      const at = owner === head.key ? list.indexOf(null) : -1;
      if (at >= 0) list.splice(at, 1, joined); else list.push(joined);
      for (const p of w.parts) runsByPath.set(p.key, runsByPath.get(p.key).filter(Boolean));
    });
  }
}

/** The advance of every word joinTouchingRuns may send, `{ key: px }`, or null
 *  without an Arabic run. */
export async function measureJoinedRuns(page, runsByPath, elements) {
  const asked = linesOfWords(runsByPath, elements).flat()
    .map((w) => ({ key: widthKey(w.text, w.parts[0].style), text: w.text, style: w.parts[0].style }));
  if (!asked.length) return null;
  return page.evaluate((list) => {
    const pen = document.createElement('canvas').getContext('2d');
    const out = {};
    for (const { key, text, style } of list) {
      // The run is a string of the source; a transform would change its width.
      if (style.textTransform && style.textTransform !== 'none') continue;
      pen.font = `${style.fontStyle} ${style.fontWeight} ${style.fontSize} ${style.fontFamily}`;
      pen.letterSpacing = style.letterSpacing === 'normal' ? '0px' : style.letterSpacing;
      pen.wordSpacing = style.wordSpacing === 'normal' ? '0px' : style.wordSpacing;
      pen.direction = 'rtl';
      out[key] = Math.round(pen.measureText(text).width * 100) / 100;
    }
    return out;
  }, asked);
}

/** Put the later pieces of a joined word into its run component, in the shape
 *  the static extractor gives `text<span>…</span>`: `_text` plus the order. */
export function nestSpans(component, spans) {
  component.children = {};
  component._runs = [{ text: component._text }];
  spans.forEach(({ text, color }, i) => {
    const id = `${component.id}__${i}`;
    component.children[id] = { id, _tag: 'span', properties: { color }, _text: text };
    component._runs.push({ child: id });
  });
}
