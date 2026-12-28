// Tests for document-sheets.mjs: which sheets of a page count, and in which order. Run: node --test tools/titan/document-sheets.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { documentSheets, switchesSheets } from './document-sheets.mjs';
import { documentCss, buildComponents, parseCss } from './extract-fixture.mjs';

const dir = mkdtempSync(join(tmpdir(), 'sheets-'));
writeFileSync(join(dir, 'library.css'), 'p { color: red; margin: 0 }');
writeFileSync(join(dir, 'print.css'), 'p { color: gray }');
const page = (head) => `<!DOCTYPE html><head>${head}</head><body><p>x</p></body>`;
const colour = async (head) => buildComponents(page(head), parseCss(await documentCss(page(head), join(dir, 'page.html'))), 't').components.t__0.properties.color;

test('a <style> behind a linked library changes it, one in front of it does not', async () => {
  const link = '<link rel=stylesheet href=library.css>';
  assert.equal(await colour(`${link}<style>p { color: green }</style>`), 'green');      // the usual page; it was red
  assert.equal(await colour(`<style>p { color: green }</style>${link}`), 'red');
});

test('sheets for print, alternate, disabled and foreign ones do not count', async () => {
  const own = '<style>p { color: green }</style>';
  for (const other of ['<link rel="stylesheet" media="print" href="print.css">', '<link rel="alternate stylesheet" title="Grey" href="print.css">',
    '<link rel="stylesheet" disabled href="print.css">', '<style type="text/less">p { color: gray }</style>', '<style media=print>p { color: gray }</style>']) {
    assert.equal(await colour(own + other), 'green', other);
  }
  assert.equal(await colour(`${own}<link href="print.css" rel="STYLESHEET" media="screen">`), 'gray');
});

test('the first title names the set that is on', () => {
  const sheets = documentSheets('<style title="Day">a{}</style><style title="Night">b{}</style><style>c{}</style>');
  assert.deepEqual(sheets.map((s) => s.css), ['a{}', 'c{}']);
});

test('a sheet that is loaded late counts, and one that a script switches is asked of the live page', () => {
  assert.equal(documentSheets(`<link rel="stylesheet" href="a.css" media="print" onload="this.media='all'">`)[0].media, 'all');
  // css-cascade/layer-media-toggle: without this its square was lost with the print sheet it stands in.
  assert.equal(switchesSheets('<script>document.getElementById("toggle").media = "all";</script>'), true);
  assert.equal(switchesSheets('<script>if (a.media == "all") b.disabled = true;</script>'), false);
});

test('an address in a linked sheet counts from the sheet, one in a <style> from the page (wave 60)', async () => {
  const dir = mkdtempSync(join(tmpdir(), 'sheet-address-'));
  mkdirSync(join(dir, 'css'));
  writeFileSync(join(dir, 'css', 'site.css'), '.hero { background: url(../img/hero.png), url("icon.svg"), url(data:image/png;base64,AA==), url(/root.png) }');
  const css = await documentCss('<link rel="stylesheet" href="css/site.css"><style>p { background: url(img/a.png) }</style>', join(dir, 'page.html'));
  assert.deepEqual(css.match(/url\([^)]*\)/g), ['url("img/hero.png")', 'url("css/icon.svg")', 'url(data:image/png;base64,AA==)', 'url(/root.png)', 'url(img/a.png)']);
});
