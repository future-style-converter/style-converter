// tools/titan/tag-attributes.mjs — the attributes of one start tag, read as a browser reads them (wave 60).
//
// WHY. `<img src=support/a.png width=40>` came out without its picture: the reader ended a value without quotes at the
// first "/" ("support") and took the rest for a second attribute. HTML §13.2.5.37 ends such a value at white space or
// ">" and nowhere else. The names a framework writes (`@click="…"`, `[class]="…"`, `(input)="…"`) broke the rest of their
// tag the same way: a name is everything up to white space, "/", ">" or "=" (§13.2.5.33), and of two attributes with one
// name the first counts.

import { decodeReferences } from './decode-references.mjs';

/** Name, then optionally "=" and a value in double quotes, in single quotes or without any. */
const ATTRIBUTE = /([^\s\/>=][^\s\/>=]*)(?:\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>"'][^\s>]*)))?/g;

/** `<tag a="1" b=2 c>` as `{ a: '1', b: '2', c: '' }`, names in lower case, character references decoded. */
export function attributesOf(tagOpen) {
  const attrs = {};
  const name = /^<\s*[A-Za-z][^\s\/>]*/.exec(tagOpen);                // the tag's own name is no attribute
  for (const m of tagOpen.slice(name ? name[0].length : 0).matchAll(ATTRIBUTE)) {
    const key = m[1].toLowerCase();
    if (!Object.hasOwn(attrs, key)) attrs[key] = decodeReferences(m[2] ?? m[3] ?? m[4] ?? '', { attribute: true });
  }
  return attrs;
}
