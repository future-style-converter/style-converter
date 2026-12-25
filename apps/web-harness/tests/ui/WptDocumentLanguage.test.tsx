// @vitest-environment jsdom
// wave-56 L7-U3 — css-text/hyphens/hyphens-auto-001: the test declares no
// language, so its wire has no meta.lang and only the document's `lang`
// decides whether `hyphens: auto` may break words. These render the real App
// on that test's wire and ask what language its text ends up with.
import { readFileSync } from 'fs';
import { resolve } from 'path';
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { createElement, act } from 'react';
import { createRoot } from 'react-dom/client';

// React 19 requires the act-environment opt-in for client-side act().
(globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;

// Component 1 of hyphens-auto-001 (text shortened), and the <q lang="en"> of
// css-pseudo/first-letter-with-quote, which DOES declare its language.
const WIRE = {
  irVersion: 2, minReaderVersion: 2,
  components: [
    { id: 'hy', name: 'wpt__css-text__hyphens__hyphens-auto-001__1', text: 'implementation initialization',
      properties: [{ type: 'Width', data: { type: 'length', original: { v: 4, u: 'CH' } } }, { type: 'Hyphens', data: 'AUTO' }] },
    { id: 'q', name: 'wpt__css-pseudo__first-letter-with-quote__0', text: 'abc', properties: [],
      meta: { sourceTag: 'q', lang: 'en' } },
  ],
};

// Importing the whole App twice takes under a second on an idle machine and more
// than vitest's default 5 s on a busy one. A case that times out also runs on
// into the next one (shared URL, fetch stub and modules), so allow plenty.
const CASE_MS = 120_000;
// How long the fetched document may take to reach the page once App is mounted.
const RENDER_MS = 30_000;

/** Mount App at [query]; report the language each component resolves to. */
async function languages(query: string) {
  // Both the App and the skin read the URL once, the skin at module load: each
  // case therefore needs its own fresh import.
  window.history.replaceState(null, '', `/${query}`);
  vi.resetModules();
  const { App } = await import('../../src/ui/App');
  const host = document.body.appendChild(document.createElement('div'));
  const root = createRoot(host);
  try {
    await act(async () => { root.render(createElement(App)); });
    const find = (id: string) => host.querySelector(`[data-component-id="${id}"]`);
    // App fetches its document after mounting; wait for the components
    // themselves instead of trusting that one act() covers fetch and render.
    await vi.waitFor(async () => {
      // An empty awaited act lets pending work run and flushes its updates.
      await act(async () => {});
      for (const id of ['hy', 'q']) expect(find(id), `${id} rendered`).not.toBeNull();
    }, { timeout: RENDER_MS });
    // The nearest `lang`, as the browser resolves it; null = never declared.
    const of = (id: string) => find(id)!.closest('[lang]')?.getAttribute('lang') ?? null;
    return { hy: of('hy'), q: of('q') };
  } finally {
    // Also on failure: a mounted App would keep its language effect applied.
    act(() => root.unmount());
    host.remove();
  }
}

beforeEach(() => {
  // Start from the language the real page ships with.
  const html = readFileSync(resolve(__dirname, '../../index.html'), 'utf8');
  document.documentElement.setAttribute('lang', /<html lang="([^"]*)"/.exec(html)![1]);
  vi.stubGlobal('fetch', async () => ({ ok: true, json: async () => structuredClone(WIRE) }));
});
afterEach(() => vi.unstubAllGlobals());

describe('document language', () => {
  it('is absent in WPT capture, except where the wire declares one', async () => {
    // null, not '': an empty attribute shapes <q> quotes differently in Chrome.
    expect(await languages('?mode=capture&wpt=1&wptComposed=1')).toEqual({ hy: null, q: 'en' });
    // Leaving WPT mode puts the gallery's own value back.
    expect(document.documentElement.getAttribute('lang')).toBe('en');
  }, CASE_MS);

  it('stays English in the ordinary capture', async () => {
    expect(await languages('?mode=capture')).toEqual({ hy: 'en', q: 'en' });
  }, CASE_MS);
});
