// tools/titan/live-style-urls.mjs — wave 58: addresses in the style attributes of a serialised live page.
//
// WHY. A browser writes a computed or script-set image as `url(&quot;file:///…/a.png&quot;)`: quoted for HTML, and absolute.
// The static extractor reads a style attribute as plain CSS and looks assets up beside the test file, so both spellings
// left the picture out and put a path of the build machine into the document.
import { dirname, relative, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

/** `html` with every file address in a style attribute written the way an author would: relative to the test, in single quotes. */
export function authorStyleUrls(html, testAbs) {
  return html.replace(/(\sstyle=")([^"]*)"/g, (whole, open, css) => {
    if (!css.includes('url(&quot;')) return whole;
    const out = css.replace(/url\(&quot;(.*?)&quot;\)/g, (same, address) => {
      if (/['\\]/.test(address)) return same;                              // would need CSS escapes: leave it alone
      if (!address.startsWith('file:')) return `url('${address}')`;
      const path = relative(dirname(testAbs), fileURLToPath(address.replace(/&amp;/g, '&')));
      return `url('${path.split(sep).join('/')}')`;
    });
    return `${open}${out}"`;
  });
}
