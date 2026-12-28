// tools/titan/chrome-page.mjs — reads a page again with Chrome's answers (wave 60; chrome-facts.mjs, container-rules.mjs).
// A file of its own because it needs the browser, which extract-fixture.mjs must not load on its static path.

import { getBrowser, runWithBrowserRecovery } from './post-load-extract.mjs';
import { frameAndSettle } from './shadow-flatten-live.mjs';
import { REF_RENDER_MIN_HEIGHT, REF_RENDER_WIDTH } from './capture-browser-ref.mjs';
import * as chrome from './chrome-facts.mjs';
import { promises as fs } from 'node:fs';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { rebaseUrls, resolveImports } from './extract-fixture.mjs';

/** Chrome keeps the rules of a sheet in a file of its own to itself (every file is an origin), and the questions read
 *  rules: such a page could not be read at all. The sheet becomes a <style> in the same place. (Also used by
 *  first-fragment-bake.mjs, for the rules of ::first-letter and ::first-line.) */
export async function openLinkedSheets(page, testAbs) {
  const links = await page.evaluate(() => [...document.querySelectorAll('link[rel~="stylesheet" i][href]')].map((l) => l.href));
  const texts = await Promise.all(links.map(async (href) => {
    if (!href.startsWith('file:')) return null;
    const file = fileURLToPath(href.replace(/[?#].*$/, ''));
    const css = await fs.readFile(file, 'utf8').then((text) => resolveImports(text, dirname(file), dirname(file)), () => null);
    return css && rebaseUrls(css.css, dirname(file), dirname(testAbs));
  }));
  if (links.length) await page.evaluate((sheets) => {
    [...document.querySelectorAll('link[rel~="stylesheet" i][href]')].forEach((link, i) => {
      if (sheets[i] === null || link.disabled || link.relList.contains('alternate')) return;
      const style = document.createElement('style');
      style.textContent = sheets[i];
      if (link.media) style.media = link.media;
      link.replaceWith(style);
    });
  }, texts);
}

/** An answer can open the next question (a block that is on after all), so it is asked a few times. */
const ROUNDS = 4;

/**
 * @param {string} testAbs the page
 * @param {Record<string, Function>} inPage what to ask the page itself, by name (inPageContainerPlaces for a page with
 *        @container blocks, inPageAnchoredBoxes for one with anchors); empty leaves the page closed
 * @param {(answers: Record<string, any>) => object} read reads the page once
 * @param {string} [rewritten] the page as another pass wrote it (a drop cap as an element): the places are counted in it
 */
export async function settleWithChrome(testAbs, inPage, read, rewritten) {
  let result;
  const outcome = await runWithBrowserRecovery(async () => {
    const page = await (await getBrowser()).newPage();
    try {
      await page.setViewport({ width: REF_RENDER_WIDTH, height: REF_RENDER_MIN_HEIGHT, deviceScaleFactor: 1 });
      await chrome.askChrome(page);
      const answers = {};
      if (Object.keys(inPage).length) {
        await page.goto(`file://${encodeURI(testAbs)}`, { waitUntil: 'load', timeout: 30_000 });
        if (rewritten) await page.setContent(rewritten, { waitUntil: 'load', timeout: 30_000 });   // the same address, so its files are found
        await openLinkedSheets(page, testAbs);
        await frameAndSettle(page);                              // the reference's own sheet decides the widths too
        for (const [name, ask] of Object.entries(inPage)) answers[name] = await page.evaluate(ask);
      }
      for (let i = 0; i < ROUNDS; i++) {
        result = read(answers);
        if (!chrome.hasOpenQuestions()) break;
        await chrome.askChrome(page);
      }
      return {};
    } finally {
      await page.close().catch(() => {});                        // a dead browser cannot close
    }
  });
  if (outcome?.status === 'bailed') console.warn(`chrome-page: ${testAbs.split('/').pop()} read without Chrome's answers — ${outcome.reason}`);
  return result ?? read({});
}
