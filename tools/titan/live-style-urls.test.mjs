// tools/titan/live-style-urls.test.mjs — wave 58: addresses a browser wrote into a style attribute.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { authorStyleUrls } from './live-style-urls.mjs';

const at = (html) => authorStyleUrls(html, '/w/css/css-a/t.html');

test('file addresses become relative and lose the HTML quotes; other text stays', () => {
  assert.equal(at('<p style="background: url(&quot;file:///w/css/css-a/x.png&quot;) 0 0">'), `<p style="background: url('x.png') 0 0">`);
  assert.equal(at('<p style="background: url(&quot;file:///w/images/a%20b.png&quot;)">'), `<p style="background: url('../../images/a b.png')">`);
  assert.equal(at('<p style="background: url(&quot;x.png&quot;)">'), `<p style="background: url('x.png')">`);
  assert.equal(at('<p title="url(&quot;x.png&quot;)" style="color: red">'), '<p title="url(&quot;x.png&quot;)" style="color: red">');
  assert.equal(at(`<p style="background: url(&quot;it's.png&quot;)">`), `<p style="background: url(&quot;it's.png&quot;)">`);
});
