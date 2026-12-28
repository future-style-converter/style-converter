// tools/titan/page-comments.mjs — the comments of a page and of a style sheet, taken out where they are comments (wave 60).
//
// WHY. The reader removed `<!-- … -->` and `/* … */` everywhere. Pages of the table age wrap a whole sheet in
// `<style><!-- … --></style>`: in a style sheet the two marks mean nothing (css-syntax-3 §5.4.1, CDO and CDC tokens) and
// the rules between them count, but the page came out without any. And `/* a note */` in the text of a page about code is
// text: only a sheet, a style attribute and a script have such comments.

/** A string (left alone: `content: "/*"`), a mark without a meaning, or a comment. The mark is `-->` alone: `--!>` ends a comment in HTML only. */
const IN_CSS = /"(?:[^"\\\n]|\\[\s\S])*"|'(?:[^'\\\n]|\\[\s\S])*'|<!--|-->|\/\*[\s\S]*?\*\//g;

/** A comment separates two tokens like white space (css-syntax-3 §4.3.2), so one space stays: `hsl(120/**\/75%)`. */
export const stripCssComments = (css) => css.replace(IN_CSS, (m) => (m[0] === '"' || m[0] === "'" ? m : ' '));

const IN_PAGE = new RegExp([
  '<!--[\\s\\S]*?-->',
  '(<style\\b[^>]*>)([\\s\\S]*?)(</style\\s*>)',
  '<(textarea|title|xmp)\\b[^>]*>[\\s\\S]*?</\\4\\s*>',               // text only (HTML §13.2.5.2)
  '<script\\b[^>]*>[\\s\\S]*?</script(?=[\\s/>])[^>]*>',                 // an end tag may hold more than its name
  '<[a-z](?:"[^"]*"|\'[^\']*\'|[^\'">])*>',
].join('|'), 'gi');

/** The page without its comments. Those between two texts leave nothing: `a<!-- c -->b` is "ab". */
export function stripPageComments(html) {
  return html.replace(IN_PAGE, (m, open, css, close, textOnly) => {
    if (m.startsWith('<!--')) return '';
    if (css !== undefined) return open + stripCssComments(css) + close;
    if (textOnly) return m;
    if (/^<script\b/i.test(m)) return m.replace(/\/\*[\s\S]*?\*\//g, ' ');
    return m.includes('/*') ? m.replace(/(\sstyle\s*=\s*)("[^"]*"|'[^']*')/i, (_, name, value) => name + value.replace(/\/\*[\s\S]*?\*\//g, ' ')) : m;
  });
}
