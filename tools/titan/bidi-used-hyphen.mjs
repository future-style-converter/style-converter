// tools/titan/bidi-used-hyphen.mjs — wave 57 lane L2 unit U2: the hyphen the
// browser draws at a USED soft hyphen, put back into a baked run.
//
// THE DEFECT, seen in css-text/hyphens/hyphenate-character-005: the bake
// rewrites each painted line as a positioned run made of the text node's own
// characters. The mark after a word broken at U+00AD is not one of them — the
// browser generates it from `hyphenate-character` (css-text-4 §5.3) — so the
// stretch mark after the first line was missing on every platform.
//
// THE RULE: a run closed by a LINE CHANGE right after a soft hyphen used that
// soft hyphen. The soft hyphen (invisible in a one-line box) is replaced by
// the element's hyphenation string. A soft hyphen inside a line stays.
//
// THE JOINER: css-text-4 §5.3 says a hyphenation break does not interrupt
// shaping, but the two halves are separate strings now, so for a joining
// script a zero width joiner goes between the first half and its mark. This is
// a stated departure from "Chromium is the oracle": the Chromium that runs the
// bake draws the letter before the mark in its end-of-word shape, the reference
// (which spells the joiners out) does not. The advance of the rewritten string
// is therefore measured in the page, never derived from its box.
//
// The second half gets NO joiner, although the reference spells one there. With
// it, the Android picture of wave57-probe had that half's last letter on a line
// of its own; without it (wave57-open) it had not. The likely reason, inferred
// from picture and document and not measured on a device: the string that opens
// with a joiner is laid out wider than its box. Chromium draws the first letter
// the same with and without it. So that run stays what the page painted.
//
// `restoreUsedHyphens` is pure; `measureHyphens` asks the page for advances.

/** U+00AD, the invitation to break. */
const SOFT_HYPHEN = '\u00ad';
/** U+200D, keeps the letter beside it in its joined form. */
const JOINER = '\u200d';

/** Scripts whose letters take a different shape at a word's end (Unicode
 *  ArabicShaping, the ones a WPT page can hold). */
const JOINING = /[\p{Script=Arabic}\p{Script=Syriac}\p{Script=Mongolian}\p{Script=Nko}\p{Script=Adlam}]/u;

/** Did a run closed by a line change use its last kept character as a break? */
export const endsInSoftHyphen = (last) => last?.c === SOFT_HYPHEN;

/** The rewritten string of every run of one text node: `null` where nothing
 *  changes. `mark` is the hyphenation string. */
function rewrittenTexts(runs, mark) {
  return runs.map((run) => {
    if (run.hyphenated !== true) return null;
    const word = run.text.slice(0, -SOFT_HYPHEN.length);
    // The first half: its last letter joins forwards, across the mark.
    const tail = JOINING.test([...word].at(-1) ?? '') ? JOINER : '';
    return word + tail + mark;
  });
}

/**
 * Rewrite the marked runs of ONE text node. `runs` is groupCharRuns' output, a
 * run carrying `hyphenated: true` when a line break used its final soft
 * hyphen; `hyphen` is `{ mark, widths }`, one px advance per run, or null when
 * the page could not measure — every run then stays as it was, its geometry is
 * never guessed. The `hyphenated` flag is internal and never leaves here.
 */
export function restoreUsedHyphens(runs, hyphen) {
  const texts = hyphen ? rewrittenTexts(runs, hyphen.mark) : [];
  return runs.map(({ hyphenated, ...run }, i) => {
    const width = hyphen?.widths?.[i];
    if (texts[i] == null || !(width > 0)) return run;
    // A right-to-left line starts at its right edge: that edge stays put.
    const x = run.dir === 'rtl' ? Math.round((run.x + run.width - width) * 100) / 100 : run.x;
    return { ...run, text: texts[i], x, width };
  });
}

/** The hyphenation string of a computed `hyphenate-character`. `auto` is
 *  U+2010, the hyphen every font of the campaign carries; a string arrives in
 *  double quotes with `\"`, `\\` and hex escapes (CSSOM serialisation). */
export function hyphenMark(computed) {
  if (!computed || computed === 'auto') return '\u2010';
  return computed.slice(1, -1).replace(/\\(?:([0-9a-f]{1,6})\s?|(.))/gi,
    (_, hex, ch) => (hex ? String.fromCodePoint(parseInt(hex, 16)) : ch));
}

/**
 * Turn the raw style facts the walker left on a text (`{ character, font }`,
 * only where the text holds a soft hyphen) into `{ mark, widths }`. A canvas
 * measures, so the page under test is not touched. `group` is groupCharRuns.
 */
export async function measureHyphens(page, walk, group) {
  for (const t of walk.elements.flatMap((e) => e.texts)) {
    if (!t.hyphen) continue;
    const { character, font } = t.hyphen;
    const mark = hyphenMark(character);
    const texts = rewrittenTexts(group(t.chars), mark);
    // No used soft hyphen, or a font the shorthand cannot express: leave it.
    t.hyphen = null;
    if (!font || !texts.some((s) => s != null)) continue;
    const widths = await page.evaluate((strings, style) => {
      const pen = document.createElement('canvas').getContext('2d');
      pen.font = style.font;
      // Canvas text takes no spacing from the font shorthand.
      if (style.letterSpacing !== 'normal') pen.letterSpacing = style.letterSpacing;
      if (style.wordSpacing !== 'normal') pen.wordSpacing = style.wordSpacing;
      return strings.map((s) => (s == null ? null : Math.round(pen.measureText(s).width * 100) / 100));
    }, texts, { font, letterSpacing: t.style.letterSpacing, wordSpacing: t.style.wordSpacing });
    t.hyphen = { mark, widths };
  }
}
