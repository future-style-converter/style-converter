// tools/titan/phrase-pieces.mjs — bold and slanted words of a text that goes out in pieces, on a page where the phrases
// were not kept as boxes (wave 60).
//
// WHY. `<p><strong>Phone:</strong> <span dir="ltr">00-555</span></p>` holds a box, so its text is a list of pieces
// (`_runs`). phrase-boxes.mjs then keeps the <strong> as a box too, but not where a text is turned round: there
// bidi-bake.mjs may place every word by itself, and a word that is a box already would be placed twice. When that pass
// left the text alone, the words went out without their face, on all three runtimes. So the phrases of each piece are
// noted beside it, and the last step before the fixture is written makes them the elements they are on the page
// (<strong>, <em>, <code>), a shape every runtime draws. No new wire key.

import { elementRanges } from './decoration-ranges.mjs';
import { mayBeKept } from './phrase-boxes.mjs';

/** A piece of `_runs` (or its forerunner) → the markup it was read from, then → `{ of: text, ranges }`. */
const MARKUP = new WeakMap();
const PHRASES = new WeakMap();

export const noteMarkup = (piece, html) => { if (html.includes('<')) MARKUP.set(piece, html); return piece; };
/** The notes of one object on the one that takes its place. */
export function passPiece(from, to) {
  for (const notes of [MARKUP, PHRASES]) if (notes.has(from)) notes.set(to, notes.get(from));
  return to;
}

/** Work out where the phrases of each piece stand in its text. A piece whose markup does not fold to it stays plain. */
export function notePhrases(runs, preserve, decode) {
  for (const run of runs ?? []) {
    const html = run.text === undefined ? undefined : MARKUP.get(run);
    if (html === undefined) continue;
    // elementRanges trims both ends, and a piece keeps the space at a neighbour.
    const lead = preserve ? 0 : run.text.length - run.text.replace(/^ /, '').length;
    const core = preserve ? run.text : run.text.slice(lead).replace(/ $/, '');
    const found = elementRanges(html, core, preserve, decode);
    const tags = [...html.matchAll(/<([a-z]+)\b[^>]*>/gi)].map((m) => m[1].toLowerCase());
    const ranges = (found ?? []).map((r, k) => ({ start: r.start + lead, end: r.end + lead, tag: tags[k] }))
      .filter((r) => r.end > r.start && mayBeKept(r.tag));
    if (ranges.length) PHRASES.set(run, { of: run.text, ranges });
  }
  return runs;
}

/** Does any piece hold such a phrase? */
export const hasPhrases = (runs) => (runs || []).some((run) => PHRASES.has(run));

/** Make the noted phrases of `cmp` children of it; `id` is its key. Returns false when there were none. */
export function splitPhrases(id, cmp) {
  if (!Array.isArray(cmp._runs) || !hasPhrases(cmp._runs)) return false;
  // One piece is the whole text; a later pass that wrote in front of it wrote only there.
  if (cmp._runs.length === 1 && cmp._runs[0].text !== cmp._text) { delete cmp._runs; return false; }
  const runs = [];
  const spans = {};
  for (const run of cmp._runs) {
    const noted = PHRASES.get(run);
    if (!noted || noted.of !== run.text) { runs.push(run); continue; }   // a later pass wrote another text here
    let done = 0;
    const plain = (to) => { if (to > done) runs.push({ text: run.text.slice(done, to) }); };
    for (const { start, end, tag } of noted.ranges) {
      plain(start);
      const key = `${id}__phrase${Object.keys(spans).length}`;
      spans[key] = { id: key, _tag: tag, properties: {}, _text: run.text.slice(start, end), ...(cmp._lang ? { _lang: cmp._lang } : {}) };
      runs.push({ child: key });
      done = end;
    }
    plain(run.text.length);
  }
  const all = { ...cmp.children, ...spans };
  // In reading order: the native runtimes join a line only when its children stand as its pieces do.
  cmp.children = { ...Object.fromEntries(runs.filter((run) => run.child in all).map((run) => [run.child, all[run.child]])), ...all };
  cmp._runs = runs;
  cmp._text = runs.map((run) => run.text ?? '').join('');
  spaceAfter(cmp);
  return true;
}

/** Only white space left between the boxes: the wire says that with a mark on the box in front (`ws-after`), not with a
 *  text of one space, as for every other row of inline boxes (extract-fixture.mjs, stampWsAfter). */
function spaceAfter(cmp) {
  if (/[^ \t\n\r\f]/.test(cmp._text)) return;
  const spaced = cmp._runs.map((run, i) => (cmp._runs[i + 1]?.text ? cmp.children[run.child] : null)).filter(Boolean);
  if (cmp._runs[0].child === undefined || spaced.some((c) => c._role)) return;
  for (const c of spaced) c._role = 'ws-after';
  delete cmp._runs;
  delete cmp._text;
}
