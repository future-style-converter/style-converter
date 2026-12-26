// tools/titan/phrase-runs.mjs — wave 59 (lane L6): the slanted words of a text that goes out in pieces.
//
// `<p>… <em>but no further</em>.<br>(Note …)</p>` keeps its <br> as a child, so its text is a list of pieces
// (`_runs`), and a range over the whole text (`_textStyles`, phrase-styles.mjs) fits none of them: the words stayed
// upright on every runtime (css-text-decor/text-decoration-skip-spaces-001). Here each slanted part becomes the `<em>`
// child it was in the page, a shape all three runtimes draw already.
//
// Not for bold words: the native runtimes do not join a `<strong>` child into a line (InlineRunFold / InlineRunFlow),
// so the sentence would fall apart into rows. No page of the corpus has one; the caller logs it.

/** Turn `ranges` of `cmp._text` into children of `cmp`, whose key in its map is `id`. False, and nothing changed,
 *  when a word is bold or the pieces do not add up to the text the ranges were measured on. */
export function splitStyledRuns(id, cmp, ranges) {
  if (ranges.some((range) => range.fontWeight)) return false;
  if (cmp._runs.map((run) => run.text ?? '').join('') !== cmp._text) return false;
  const runs = [];
  const spans = {};
  let at = 0;
  for (const run of cmp._runs) {
    if (run.text === undefined) { runs.push(run); continue; }
    const from = at;
    at += run.text.length;
    let done = from;
    const plain = (to) => { if (to > done) runs.push({ text: cmp._text.slice(done, to) }); };
    for (const range of ranges) {
      const start = Math.max(range.start, from);
      const end = Math.min(range.end, at);
      if (start >= end) continue;                          // this range is in another piece
      plain(start);
      const key = `${id}__phrase${Object.keys(spans).length}`;
      // The browser's own sheet, and each runtime's, slants an <em>.
      spans[key] = { id: key, _tag: 'em', properties: {}, _text: cmp._text.slice(start, end) };
      runs.push({ child: key });
      done = end;
    }
    plain(at);
  }
  cmp._runs = runs;
  // The host's own text is what its pieces still say (converter: `_text` is the join of the text runs).
  cmp._text = runs.map((run) => run.text ?? '').join('');
  // In reading order: the native runtimes join a line only when its children stand as its pieces do.
  const all = { ...cmp.children, ...spans };
  const inOrder = runs.filter((run) => run.child in all).map((run) => [run.child, all[run.child]]);
  cmp.children = { ...Object.fromEntries(inOrder), ...all };
  return true;
}
