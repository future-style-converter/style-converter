// tools/titan/document-sheets.mjs — the style sheets of a page, in the order of the page (wave 60).
//
// WHY. The reader took the text of all <style> elements and put the linked sheets behind it. Of two rules of equal
// strength the later one wins (css-cascade-4 §6.1, order of appearance), and the usual page links a library first and
// changes it in a <style> of its own: there the library won. A sheet for print, an alternate sheet and a disabled one
// were read as if they counted.

import { tagsOf } from './unshown-content.mjs';
import { attributesOf } from './tag-attributes.mjs';

/** Every sheet that takes part, first to last: `{ css, media }` for a <style>, `{ href, media }` for a <link>. */
export function documentSheets(html) {
  const sheets = [];
  let preferred;                                                      // the first title names the set that is on
  for (const tag of tagsOf(String(html ?? ''))) {
    if (tag.end || (tag.name !== 'style' && tag.name !== 'link')) continue;
    const attrs = attributesOf(tag.source);
    const sheet = { media: (attrs.media ?? '').trim() };
    if (tag.name === 'link') {
      const rel = (attrs.rel ?? '').toLowerCase().split(/\s+/);
      // HTML §4.6.7.17: an alternate sheet is off until somebody chooses it.
      if (!rel.includes('stylesheet') || rel.includes('alternate') || attrs.disabled !== undefined || !attrs.href) continue;
      sheet.href = attrs.href.trim();
      // `media="print" onload="this.media='all'"`: a sheet that is loaded late, and then counts.
      const late = /\bthis\.media\s*=\s*(["'])(.*?)\1/.exec(attrs.onload ?? '');
      if (late) sheet.media = late[2].trim();
    } else {
      if (!/^(?:text\/css)?$/i.test((attrs.type ?? '').trim())) continue;   // HTML §4.2.6: another type is no style sheet
      const end = html.slice(tag.after).search(/<\/style(?=[\s\/>])/i);
      if (end < 0) continue;                                          // never closed: as before, not read
      sheet.css = html.slice(tag.after, tag.after + end);
    }
    const title = (attrs.title ?? '').trim();
    if (title && title !== (preferred ??= title)) continue;           // cssom-1 §6.2: a set with another name is off
    sheets.push(sheet);
  }
  return sheets;
}

/** A script that switches a sheet on or off (css-cascade/layer-media-toggle): only the live page knows which count. */
export const switchesSheets = (html) =>
  /<script\b[\s\S]*?(?:\.media\s*=(?!=)|(?:sheet|styleSheets\s*\[[^\]]*\])\.disabled\s*=(?!=))/i.test(String(html ?? ''));
