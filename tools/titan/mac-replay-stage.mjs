#!/usr/bin/env node
// tools/titan/mac-replay-stage.mjs — the asset half of mac-replay.sh.
//
// Writes what feed-ios.mjs pushes into the app's sandbox — the documents after
// the SVG and monospace rewrites, and the fonts and images they name — into a
// folder the Mac replay reads. The rules are imported from the work tree being
// drawn, so a lane that changes one of them sees its own change.
//
//   node mac-replay-stage.mjs --tree <tree> --stage <dir> --stems <file|ALL>
//                             --run <run dir> [--ir <dir>] [--wpt-dir <dir>]
//
// Writes <stage>/{docs,fonts,images}/ and <stage>/stems.txt (what was staged).
// Exit: 0; 1 a stem has no document; 2 usage.
import { copyFileSync, existsSync, mkdirSync, readdirSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { basename, dirname, join, resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

/** argv → options; throws with the reason on a wrong call. */
export function parseArgs(argv) {
  const known = ['tree', 'stage', 'stems', 'run', 'ir', 'wpt-dir'];
  const out = {};
  for (let i = 0; i < argv.length; i += 2) {
    const key = argv[i].replace(/^--/, '');
    if (!argv[i].startsWith('--') || !known.includes(key)) throw new Error(`unknown argument ${argv[i]}`);
    if (argv[i + 1] === undefined) throw new Error(`${argv[i]} needs a value`);
    out[key] = argv[i + 1];
  }
  for (const need of ['tree', 'stage', 'stems', 'run']) if (!out[need]) throw new Error(`--${need} is required`);
  return out;
}

/** Every per-test document below a folder: stem → path. Works on a run, one section or a flat folder. */
export function indexDocuments(dir) {
  const found = new Map();
  const walk = (d) => {
    for (const e of readdirSync(d, { withFileTypes: true })) {
      if (e.isDirectory()) walk(join(d, e.name));
      else if (e.name.startsWith('wpt__') && e.name.endsWith('.json')) found.set(basename(e.name, '.json'), join(d, e.name));
    }
  };
  walk(dir);
  return found;
}

/** The recorded run's documents: only sections/<section>/per-test-ir is read, runs hold much else. */
export function indexRun(run) {
  const found = new Map();
  for (const section of readdirSync(join(run, 'sections'))) {
    const dir = join(run, 'sections', section, 'per-test-ir');
    if (existsSync(dir)) for (const [stem, path] of indexDocuments(dir)) found.set(stem, path);
  }
  return found;
}

/** A stems file: one per line, blank lines, # comments and doubles dropped. */
export function readStems(text) {
  return [...new Set(text.split('\n').map((l) => l.replace(/#.*/, '').trim()).filter(Boolean))];
}

async function main() {
  let a;
  try { a = parseArgs(process.argv.slice(2)); } catch (e) { console.error(`mac-replay-stage: ${e.message}`); process.exit(2); }
  const tree = resolve(a.tree); const stage = resolve(a.stage);
  const wptDir = resolve(a['wpt-dir'] ?? join(tree, 'tools', 'wpt'));
  const rules = (f) => import(pathToFileURL(join(tree, 'tools', 'titan', f)).href);
  const { documentFontSrcs, resolveFontFile, documentReplacedSrcs, resolveReplacedImageFile } = await rules('feed-lib.mjs');
  const { prerasterizeFixtures, applyPrerasterRewrite } = await rules('svg-preraster.mjs');
  const { monoPinFontFiles, monoPinDocument, MONO_PIN_SANDBOX_DIR } = await rules('mono-pin.mjs');

  const docs = indexRun(resolve(a.run));
  if (a.ir) for (const [stem, path] of indexDocuments(resolve(a.ir))) docs.set(stem, path); // the newer one wins
  const stems = a.stems === 'ALL' ? [...docs.keys()].sort() : readStems(readFileSync(a.stems, 'utf8'));
  const known = stems.filter((s) => docs.has(s));
  for (const s of stems) if (!docs.has(s)) console.error(`mac-replay: ${s}: NO DOCUMENT`);

  rmSync(stage, { recursive: true, force: true });
  for (const d of ['docs', 'fonts', 'images']) mkdirSync(join(stage, d), { recursive: true });
  const rasters = await prerasterizeFixtures(known.map((s) => docs.get(s)), {
    wptDir, log: (m) => console.error(`mac-replay: ${m}`), srcsOf: documentReplacedSrcs,
  });
  const io = { resolve, existsSync, statSync };
  const put = (abs, dest) => { mkdirSync(dirname(dest), { recursive: true }); copyFileSync(abs, dest); };
  for (const face of monoPinFontFiles(process.env, { existsSync }).present) put(face.abs, join(stage, 'fonts', MONO_PIN_SANDBOX_DIR, face.file));
  const place = (stem, kind, src, abs) => {
    if (abs) put(abs, join(stage, kind, src));
    else console.error(`mac-replay: ${stem}: ASSET MISSING (${kind}): ${src}`);
  };
  for (const stem of known) {
    const doc = JSON.parse(readFileSync(docs.get(stem), 'utf8'));
    for (const src of documentFontSrcs(doc)) place(stem, 'fonts', src, resolveFontFile(wptDir, src, io));
    applyPrerasterRewrite(doc, rasters); // before the images are listed: it renames some of them
    for (const src of documentReplacedSrcs(doc)) place(stem, 'images', src, resolveReplacedImageFile(wptDir, src, io));
    writeFileSync(join(stage, 'docs', `${stem}.json`), JSON.stringify(monoPinDocument(doc)));
  }
  writeFileSync(join(stage, 'stems.txt'), known.map((s) => `${s}\n`).join(''));
  console.log(`mac-replay: ${known.length} document(s) staged`);
  process.exit(known.length === stems.length ? 0 : 1);
}
if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) await main();
