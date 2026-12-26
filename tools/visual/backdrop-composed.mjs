#!/usr/bin/env node
// tools/visual/backdrop-composed.mjs — the pictures of `backdrop-filter` in the fixture run.
//
// Both natives filter a backdrop in two passes, and only on the COMPOSED
// canvas (whole document, white page). The fixture run draws component by
// component, so there the property does nothing. This tool lets it borrow the
// composed picture for exactly the captures that need it:
//
//   split <ir.json> <dir>              one document per root with a backdrop
//                                      child in it; prints the capture names
//   patch <ir.json> <composed> <shots> copy the root's own box out of the
//                                      composed picture into its capture
//
// Between the two, the caller feeds <dir> with feed-ios/feed-android --composed.
// Outside the box the capture keeps its own stage, so it stays comparable.
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { PNG } from 'pngjs';
import { expectedPngNames, composedPngName } from '../titan/feed-lib.mjs';

/** Both canvases start the component 16 px in from the left and the top. */
const INSET = 16;

const px = (component, type) => {
  const data = component.properties.find((p) => p.type === type)?.data;
  return data?.type === 'length' && Number.isInteger(data.px) ? data.px : null;
};

/**
 * The roots to take from the composed picture: a component below them has a
 * `backdrop-filter`, and their box is known from the document (whole px sizes).
 * `skipped` names the others: they keep the per-component capture.
 */
export function backdropRoots(doc) {
  const byId = new Map(doc.components.map((c) => [c.id, c]));
  const rootOf = (c) => {
    let at = c;
    while (at.slot?.parent && byId.has(at.slot.parent)) at = byId.get(at.slot.parent);
    return at;
  };
  const names = expectedPngNames(doc);
  const roots = [], skipped = [];
  for (const root of doc.components.filter((c) => !c.slot?.parent)) {
    const members = doc.components.filter((c) => rootOf(c) === root);
    if (!members.some((c) => c !== root && c.properties.some((p) => p.type === 'BackdropFilter'))) continue;
    const width = px(root, 'Width'), height = px(root, 'Height');
    const file = names.find((n) => n.name === root.name)?.hostFile;
    if (width === null || height === null || !file) { skipped.push(root.name); continue; }
    roots.push({ name: root.name, file, width, height, doc: { ...doc, components: members } });
  }
  return { roots, skipped };
}

/** Copy the box at INSET from [from] into [to]; false when it does not lie in both pictures. */
export function copyBox(from, to, width, height) {
  for (const image of [from, to]) {
    if (image.width < INSET + width || image.height < INSET + height) return false;
  }
  PNG.bitblt(from, to, INSET, INSET, width, height, INSET, INSET);
  return true;
}

function main([verb, irFile, a, b]) {
  const { roots, skipped } = backdropRoots(JSON.parse(readFileSync(irFile, 'utf8')));
  for (const name of skipped) console.error(`backdrop-composed: ${name}: no whole px box, keeps its own capture`);
  if (verb === 'split') {
    mkdirSync(a, { recursive: true });
    for (const r of roots) {
      writeFileSync(path.join(a, r.file.replace(/\.png$/, '.json')), JSON.stringify(r.doc));
      console.log(r.file);
    }
    return 0;
  }
  if (verb !== 'patch') { console.error('usage: backdrop-composed.mjs split|patch …'); return 2; }
  let missing = 0;
  for (const r of roots) {
    const composed = path.join(a, composedPngName(r.file.replace(/\.png$/, '.json'))), shot = path.join(b, r.file);
    const both = existsSync(composed) && existsSync(shot);
    const to = both ? PNG.sync.read(readFileSync(shot)) : null;
    if (!both || !copyBox(PNG.sync.read(readFileSync(composed)), to, r.width, r.height)) {
      console.error(`backdrop-composed: ${r.file}: composed picture or capture missing or too small`);
      missing++;
      continue;
    }
    writeFileSync(shot, PNG.sync.write(to));
    console.log(`backdrop-composed: ${r.file} taken from the composed canvas`);
  }
  return missing ? 1 : 0;
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  process.exit(main(process.argv.slice(2)));
}
