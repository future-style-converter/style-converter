// tools/visual/backdrop-composed.test.mjs — which captures borrow the composed picture, and what is copied.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { PNG } from 'pngjs';
import { backdropRoots, copyBox } from './backdrop-composed.mjs';

const length = (type, px) => ({ type, data: { type: 'length', px } });
const component = (id, properties, parent) => ({ id, name: id, properties, ...(parent ? { slot: { parent } } : {}) });
const blur = { type: 'BackdropFilter', data: [{ fn: 'blur', r: { px: 8 } }] };

// The shape of fixtures/composition-test.json: a striped box with a glass panel in it, and its control.
const doc = { irVersion: 2, components: [
  component('stripes', [length('Width', 220), length('Height', 90)]), component('glass', [blur], 'stripes'),
  component('control', [length('Width', 220), length('Height', 90)]), component('plain', [], 'control'),
  component('auto', [length('Width', 220)]), component('pane', [blur], 'auto'),
  component('alone', [length('Width', 50), length('Height', 50), blur]),
] };

test('only a root with a backdrop child and a whole px box borrows the composed picture', () => {
  const { roots, skipped } = backdropRoots(doc);
  assert.deepEqual(roots.map((r) => [r.file, r.width, r.height]), [['000_stripes.png', 220, 90]]);
  // The document that is fed holds this root and its members, nothing beside them.
  assert.deepEqual(roots[0].doc.components.map((c) => c.id), ['stripes', 'glass']);
  assert.deepEqual(skipped, ['auto']);
});

test('the box is copied, the stage around it stays', () => {
  const filled = (value) => { const p = new PNG({ width: 60, height: 50 }); p.data.fill(value); return p; };
  const from = filled(200), to = filled(20);
  assert.equal(copyBox(from, to, 30, 10), true);
  const at = (x, y) => to.data[(y * 60 + x) * 4];
  assert.deepEqual([at(15, 16), at(16, 15), at(16, 16), at(45, 25), at(46, 25), at(45, 26)], [20, 20, 200, 200, 20, 20]);
  // A picture too small for the box is refused, not cut.
  assert.equal(copyBox(from, filled(20), 60, 10), false);
});
