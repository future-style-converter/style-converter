// tools/titan/live-corpus.testlib.mjs — shared by the wave-58 pins that extract a real corpus test in the headless browser.
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { extractFixture } from './extract-fixture.mjs';
import { postLoadAugmentFixture } from './post-load-extract.mjs';

const HERE = fileURLToPath(new URL('.', import.meta.url));
const WPT = process.env.WPT_DIR ?? join(HERE, '..', 'wpt');

/** The corpus and its bucket index are gitignored: `{ skip }` for a checkout without them. */
export const skipLive = (rel) => ({
  skip: existsSync(join(WPT, rel)) && existsSync(join(HERE, 'wpt-buckets.json')) ? false : 'WPT corpus or bucket index not present',
});

/** One corpus test through the static and the post-load pass. */
export async function delivered(rel) {
  const { fixture } = await extractFixture(rel);
  const outcome = await postLoadAugmentFixture(fixture, rel);
  return { fixture, outcome, all: everyComponent(fixture.components) };
}

/** Every component of a tree, parents first. */
export function everyComponent(map) {
  return Object.values(map ?? {}).flatMap((c) => [c, ...everyComponent(c.children)]);
}
