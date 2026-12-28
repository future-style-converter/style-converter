// tools/titan/read-source.mjs — read one HTML or CSS source file the way a browser decodes it.
//
// WHY. A UTF-8 byte order mark (the bytes EF BB BF at the very start of a file) is an encoding signature, not text:
// the "UTF-8 decode" algorithm (encoding.spec.whatwg.org, section 6) removes ONE before the HTML tokenizer or the CSS
// parser sees a character. Node's `readFile(path, 'utf8')` keeps it as U+FEFF, and U+FEFF is not one of the ASCII white
// space characters our text scanners collapse, so css-lists/counter-001 shipped a first component whose whole text was
// "\uFEFF" and every capture drew one empty 20px line above the page.
//
// ONE helper for every source read, so the static extractor and its browser-backed twins (post-load, bidi, view
// transition) cannot disagree about where a document starts.
import { promises as fs } from 'node:fs';

/** Drop one leading U+FEFF. Only one: the decoder strips the signature once, a second U+FEFF is real content
 *  (a zero width no-break space). Every other string comes back unchanged. */
export function stripByteOrderMark(text) {
  return text.charCodeAt(0) === 0xFEFF ? text.slice(1) : text;
}

/** Read an HTML/CSS file as text without its byte order mark. Errors (missing file) pass through to the caller,
 *  exactly like the `fs.readFile` calls this replaces: some callers tolerate them, some must not. */
export async function readSource(path) {
  return replaced.get(path) ?? stripByteOrderMark(await fs.readFile(path, 'utf8'));
}

/** Pages written out again from the browser's tree (browser-tree.mjs): from then on every pass reads that text. */
const replaced = new Map();
export function replaceSource(path, text) { replaced.set(path, text); }
