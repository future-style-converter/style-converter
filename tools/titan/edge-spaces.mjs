// tools/titan/edge-spaces.mjs — the space at the end of an inline element (wave 60).
//
// WHY. `<strong>Note: </strong>text` and `see<a href> link </a>here`: the reader trims the text of every element, and the
// space that stood just inside the tag was gone: "Note:text", "seelinkhere", on all three platforms. White space
// collapses across the edges of inline elements (css-text-3 §4.1.1): of `<b>x </b> y` one space stays, of `<b>x </b>y`
// too, however deep the element at that end is. The document carries that space between the two pieces instead of inside
// the first, where the runtimes already read one: as a text of the line, or as the mark `ws-after` on the element in
// front when the line holds elements only. An underline or a background ends one space early or late.
//
// Runs before the passes that join lines (body-runs.mjs, contents-texts.mjs), which look for that mark.

import { INLINE_TAGS, displayOf } from './inline-pieces.mjs';
import { splitStyledRuns } from './phrase-runs.mjs';
import { noteTextEdges, textEdges } from './text-edges.mjs';

/** Boxes that stand on a line as one piece; what is inside them is another line (CSS 2.1 §9.2.2). */
const ATOMS = new Set(['img', 'input', 'button', 'select', 'textarea', 'svg', 'canvas', 'video', 'iframe', 'object',
  'embed', 'meter', 'progress']);
const isBreak = (c) => c?._role === 'line-break' || c?._tag === 'br';
const outOfFlow = (c) => /absolute|fixed/.test(c?.properties?.position ?? '') || (c?.properties?.float ?? 'none') !== 'none'
  || displayOf(c) === 'none';
/** An element whose content lies on the line around it, with a box of its own or without (css-display-3 §2.5). */
const inLine = (c) => !!c && !isBreak(c) && !ATOMS.has(c._tag) && !outOfFlow(c)
  && (/^(inline|contents)$/.test(displayOf(c) ?? '') || (!displayOf(c) && INLINE_TAGS.has(c._tag)));
/** Does it stand on a line at all, with what it holds or as one piece? */
const onLine = (c) => inLine(c) || (!!c && !outOfFlow(c) && (/^inline-/.test(displayOf(c) ?? '') || (!displayOf(c) && ATOMS.has(c._tag))));

/** What the element holds in reading order; null when its text and its children stand in no known order. */
function content(c) {
  if (c._runs) return c._runs.map((run) => (run.child ? c.children?.[run.child] : run.text));
  const kids = Object.values(c.children ?? {});
  return c._text && kids.length ? null : [...(c._text ? [c._text] : []), ...kids];
}

/** Holds only white space, or nothing: no letter and no box. */
const isBlank = (c) => inLine(c) && !c._text && !c._pseudo && Object.values(c.children ?? {}).every(isBlank);

/** Did the content of the inline element lose a space at this end? */
function lost(c, end) {
  if (!inLine(c) || /^(pre|break-spaces)/.test(c.properties?.['white-space'] ?? '')) return false;
  // Generated text stands between the space and the edge; one that is out of the flow stands nowhere on the line.
  const made = c._pseudo?.[end];
  if (c._tag === 'q' || (made && !outOfFlow(made))) return false;
  const held = content(c);
  if (!held) return false;
  const inFlow = held.filter((piece) => typeof piece === 'string' || !outOfFlow(piece));
  const piece = end === 'before' ? inFlow[0] : inFlow.at(-1);
  if (typeof piece === 'string') return !!textEdges(c)?.[end] && !(end === 'before' ? /^[ \t\n\r\f]/ : /[ \t\n\r\f]$/).test(piece);
  if (textEdges(c)?.[end]) return !piece || onLine(piece);        // beside a block or a <br> it is the end of a line
  return !!piece && lost(piece, end);
}

/** A line of texts and elements. Returns how many spaces came back. */
function inRuns(id, host) {
  const kids = host.children ?? {};
  const out = [];
  let added = 0;
  let open = true;                                                // does the line end with a space, or begin here?
  let owed = false;                                               // did the element in front end with one it lost?
  let through = false;                                            // is an empty element all there is behind that space?
  for (const run of host._runs) {
    const kid = run.child ? kids[run.child] : null;
    const now = { ...run };
    if (kid && outOfFlow(kid)) { out.push(now); continue; }
    // `x <i class="icon"></i> y`: the second of two spaces with no letter between them.
    if (!kid && through && /^[ \t\n\r\f]/.test(run.text) && out.some((r) => r.text)) {
      now.text = run.text.replace(/^[ \t\n\r\f]+/, '');
      added += 1;
      if (!now.text) continue;
    }
    through = false;
    if (kid && isBreak(kid)) { out.push(now); open = true; owed = false; continue; }
    if (!open && (kid ? owed || lost(kid, 'before') : owed && !/^[ \t\n\r\f]/.test(run.text))) {
      const last = out.at(-1);
      if (now.text !== undefined) now.text = ` ${now.text}`;
      else if (last.text !== undefined) last.text += ' ';
      else out.push({ text: ' ' });
      added += 1;
      open = true;
      owed = false;
    }
    out.push(now);
    if (kid && isBlank(kid)) { through = open; continue; }
    if (kid && !onLine(kid)) { open = true; owed = false; continue; }   // a block: the line behind it is a new one
    open = !kid && /[ \t\n\r\f]$/.test(now.text);
    owed = !!kid && lost(kid, 'after');
  }
  if (!added) return 0;
  // The ranges of bold words count letters of `_text`: the words become elements first (phrase-runs.mjs).
  if (host._textStyles) {
    if (host._textStyles.of !== host._text || !splitStyledRuns(id, host, host._textStyles.ranges)) return 0;
    delete host._textStyles;
    return inRuns(id, host);
  }
  host._runs = out;
  host._text = out.filter((r) => r.text !== undefined).map((r) => r.text).join('');
  return added;
}

/** Elements side by side, no text of the parent's between them; in the body also its loose texts, which are components
 *  without a tag: their own note says whether a space stood at their ends (body-runs.mjs reads it). */
function inRow(list) {
  let added = 0;
  const isLoose = (c) => !c._tag && !c._role && !!c._text && !!textEdges(c);
  let spaced = true;                                              // is there a space before `a`, or does the line begin there?
  for (let n = 1; n < list.length; n += 1) {
    const [a, b] = [list[n - 1], list[n]];
    if (!isBlank(a)) spaced = false;
    // The mark of the walk says that white space stands somewhere before the next ELEMENT: in `<i>words</i>.` and a new
    // line it stands behind the full stop. The note of the loose text says whether it stood here.
    if (a._role === 'ws-after' && inLine(a) && isLoose(b) && !textEdges(b).before && !lost(a, 'after')) delete a._role;
    if (isLoose(a)) {
      if (!textEdges(a).after && lost(b, 'before')) { noteTextEdges(a, `${textEdges(a).before ? ' ' : ''}${a._text} `); added += 1; }
      continue;
    }
    if (!a._role && !spaced && onLine(a) && (onLine(b) || isLoose(b)) && (lost(a, 'after') || lost(b, 'before'))) {
      a._role = 'ws-after';
      added += 1;
    }
    if (a._role === 'ws-after') spaced = true;
  }
  return added;
}

/** Give the spaces back, in place. Returns their number, for the extraction log. */
export function keepEdgeSpaces(components, host = null, id = '') {
  const kids = Object.values(components ?? {});
  let added = Object.entries(components ?? {}).reduce((n, [key, c]) => n + (c.children ? keepEdgeSpaces(c.children, c, key) : 0), 0);
  // The items of a flex, grid or table container are no line, and kept white space was never trimmed.
  if (/^(inline-)?(flex|grid|table)$|^table-(row|column|header|footer)/.test(displayOf(host ?? {}) ?? '')
    || /^pre|break-spaces/.test(host?.properties?.['white-space'] ?? '')) return added;
  if (host?._runs) return added + inRuns(id, host);
  if (host?._text) return added;
  added += inRow(kids);
  return added;
}
