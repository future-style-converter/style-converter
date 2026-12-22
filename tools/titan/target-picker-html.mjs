// target-picker-html.mjs — the target picker's page: for each printed group, its numbers in words and every test
// with four pictures side by side (reference, web, iOS, Android). Pure: it asks `pictureOf` for each link.
//
// Why it exists: a group is only a guess, and the pictures are what settles it. The page puts them next to the
// numbers and ends each group with the four questions a lane brief must answer (results/target-picker/DESIGN.md
// section 4). It is one static file: no scripts, nothing fetched from a network, pictures linked and never copied.
import { PLATFORMS } from './gate-common.mjs';
import { PASS_BAR } from './target-picker-lib.mjs';
import { COLUMNS, LEGEND, NOT_KNOWN, PLATFORM_NAMES, RULE_WORDS, clean, headerLines, nothingToPick, shareText, triedLines, unknownLines, vetoText } from './target-picker-print.mjs';

export const TODO_LINES = [
  'TO DO: open the pictures and say what is wrong.',
  'TO DO: is this one cause? Strike the tests that do not belong.',
  'TO DO: mechanism with file:line, files owned, and a picture check that can fail.',
  'TO DO: which cells should flip, and how sure. "failing" is not a prediction.',
];
const FOOTER = 'For local viewing only. The pictures are links into the run folder: this page breaks if the run is deleted or if this file is moved.';
const SIMILARITY = 'Similarity compares the converted documents of two tests: 0 = nothing rare in common, higher = more alike.';
const NEAR_BAR = 10;                                           // in units of 0.0001: a new browser alone can move such a cell

// Test names, traits and history text come from outside: none may become markup.
const ENTITIES = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };
export const escapeHtml = (text) => [...clean(text)].map((ch) => ENTITIES[ch] ?? ch).join('');
const e = escapeHtml;

// What stands under a picture: pass / FAIL and score, the rules that fail it, `blank`, `tried`, or `not scored`.
export function captionOf(cell) {
  if (!cell) return 'not scored';
  const score = cell.ssim.toFixed(4), units = Math.round(cell.ssim * 10000);
  const rule = cell.vetoes === null || cell.vetoes.length || units >= Math.round(PASS_BAR * 10000) ? ` (${vetoText(cell.vetoes)})` : '';
  const words = [cell.pass ? `pass ${score}` : cell.blank === true ? 'blank' : `FAIL ${score}${rule}`];
  if (Math.abs(units - Math.round(PASS_BAR * 10000)) <= NEAR_BAR) words.push(`within 0.001 of the pass mark ${PASS_BAR}`);
  if (!cell.pass && cell.tried.length) words.push('tried');
  return words.join(', ');
}

const STYLE = `body{font:14px/1.45 system-ui,sans-serif;margin:24px;color:#1b1b1b;background:#fff}
h2{margin:40px 0 4px;border-top:2px solid #888;padding-top:16px;font-size:18px;overflow-wrap:anywhere}
h3{margin:18px 0 4px;font-size:14px;overflow-wrap:anywhere}
.row{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:8px}
figure{margin:0;border:1px solid #ccc;padding:4px}figure.bad{border:2px solid #b3261e}
img{display:block;width:100%;height:auto;background:#eee}
.gone{padding:24px 4px;background:#eee}.hint{color:#555}td,th{text-align:left;vertical-align:top;padding:1px 12px 1px 0}`;

// { html, missing, missingRefs, pictures }: `missing` of the `pictures` asked for were not found, `missingRefs` of
// them reference pictures.
// pictureOf(test, platform | 'ref') -> relative link or null. note / eyeLine: the same two lines as in the table.
export function renderHtml(result, { top, pictureOf, note = null, eyeLine = null }) {
  let missing = 0, missingRefs = 0, pictures = 0;
  const figure = (test, which, cell) => {
    const link = pictureOf(test, which), name = which === 'ref' ? 'reference' : PLATFORM_NAMES[which];
    pictures++;
    if (link === null) { missing++; if (which === 'ref') missingRefs++; }
    const image = link === null ? '<div class="gone">picture not found</div>'
      : `<a href="${e(link)}"><img loading="lazy" src="${e(link)}" alt="${e(`${name}: ${test}`)}"></a>`;
    const caption = which === 'ref' ? name : `${name}: ${captionOf(cell)}`;
    return `<figure${cell && !cell.pass ? ' class="bad"' : ''}>${image}<figcaption>${e(caption)}</figcaption></figure>`;
  };
  const p = (text, cls = '') => `<p${cls && ` class="${cls}"`}>${e(text)}</p>`;
  const list = (items) => `<ul>${items.map((x) => `<li>${e(x)}</li>`).join('\n')}</ul>`;

  const testBlock = (t) => [
    `<h3>${e(t.test)}</h3>`,
    p(`counted ${t.counted}${t.similarityToGroup === null ? '' : `; average similarity to the rest of the group ${t.similarityToGroup.toFixed(2)}`}`),
    `<div class="row">${[figure(t.test, 'ref'), ...PLATFORMS.map((q) => figure(t.test, q, t.cells[q]))].join('\n')}</div>`,
  ].join('\n');

  // Every history row in full: the reason is what a planner needs to decide whether to try again.
  const reasonsOf = (g) => [...new Set(g.tests.flatMap((t) => PLATFORMS.flatMap((q) => (t.cells[q] && !t.cells[q].pass ? t.cells[q].tried : [])
    .map((h) => `${h.date}, ${h.kind} in ${h.attempt}: ${t.test} on ${PLATFORM_NAMES[q]}: ${h.reason}`))))];

  const groupBlock = (g) => {
    const hints = g.tests.filter((t) => t.tags.length || t.lossyReasons.length)
      .map((t) => `${t.test}: ${[...t.tags.map((x) => `not-applicable tag ${x}`), ...t.lossyReasons.map((x) => `conversion note ${typeof x === 'string' ? x : JSON.stringify(x)}`)].join('; ')}`);
    const risk = g.atRisk.tests.map((r) => `${r.test}: ${PLATFORMS.filter((q) => r.cells[q] !== undefined).map((q) => `${PLATFORM_NAMES[q]} ${r.cells[q].toFixed(4)}`).join(', ')}`);
    return ['<section>', `<h2>rank ${COLUMNS[0].of(g)}: ${e(g.name)}</h2>`,
      p(COLUMNS.slice(1).map((c) => `${c.name} ${c.of(g)}`).join('; ')),
      ...(g.why.unknown ? [p(`failing cells whose reason is unknown: ${g.why.unknown}`)] : []),
      p(`share: ${shareText(g)}`),
      ...triedLines(g).map((l) => p(l)), ...(reasonsOf(g).length ? [list(reasonsOf(g))] : []),
      ...g.tests.map(testBlock),
      '<h3>At risk: cells that pass now and that a fix might break</h3>', risk.length ? list(risk) : p('none found'),
      '<h3>Hints, not causes</h3>', hints.length ? list(hints) : p('none recorded'),
      '<h3>To do</h3>', list(TODO_LINES), '</section>'].join('\n');
  };

  const shown = result.groups.slice(0, top), nothing = nothingToPick(result);
  const legend = `<table>${LEGEND.map(([name, text]) => `<tr><th>${e(name)}</th><td>${e(text)}</td></tr>`).join('\n')}</table>`;
  const html = `${[
    '<!DOCTYPE html>', '<html lang="en">', '<head>', '<meta charset="utf-8">', `<title>${e(`${result.partial ? 'PARTIAL ' : ''}Target picker: ${result.run}`)}</title>`,
    `<style>${STYLE}</style>`, '</head>', '<body>',
    ...headerLines(result, { note, eyeLine }).map((l) => p(l)),
    ...(nothing ? [p(nothing)] : [p(`${shown.length} of ${result.groups.length} groups are on this page.`), legend, p(SIMILARITY), p(`Rules that can fail a cell: ${RULE_WORDS}`)]),
    ...shown.map(groupBlock),
    '<hr>', ...unknownLines(result).map((l) => p(l)), p(NOT_KNOWN), `<footer>${p(FOOTER, 'hint')}</footer>`, '</body>', '</html>',
  ].join('\n')}\n`;
  return { html, missing, missingRefs, pictures };
}
