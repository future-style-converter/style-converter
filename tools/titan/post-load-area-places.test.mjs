// Wave 58 L9 U2 — the place of a generated box under position-area. The answers are
// those Chrome gave for css-anchor-position/anchor-fieldset-001.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { placeFrom, readAreaPlaces } from './post-load-area-places.mjs';

const area = () => ({ path: ['1'], pseudoPlaces: { before: { top: '0px', left: '0px', width: '10px', height: '10px', area: true } } });

/** A page that answers what Chrome answered for anchor-fieldset-001. */
function page(boxModel, sent = []) {
  return {
    evaluate: async () => ({ x: 10, y: 20 }),
    createCDPSession: async () => ({
      send: async (method, params) => {
        sent.push(method);
        if (method === 'Runtime.evaluate') return { result: { objectId: 'host' } };
        if (method === 'DOM.describeNode') return { node: { pseudoElements: [{ pseudoType: 'before', backendNodeId: 7 }] } };
        assert.equal(params.backendNodeId, 7);
        return { model: boxModel };
      },
      detach: async () => { sent.push('detach'); },
    }),
  };
}

test('the insets are the margin edge, counted from the containing block', () => {
  assert.deepEqual(placeFrom({ margin: [256, 65.59375, 266, 65.59375] }, { x: 10, y: 20 }), { left: '246px', top: '45.594px' });
  assert.equal(placeFrom(null, { x: 0, y: 0 }), null);
  assert.equal(placeFrom({ margin: [0, 0] }, null), null);
});

test('the record gets the browser\'s place, and the session is closed', async () => {
  const sent = [];
  const rec = area();
  await readAreaPlaces(page({ margin: [256, 65.59375] }, sent), [rec, { path: ['2'] }]);
  assert.deepEqual([rec.pseudoPlaces.before.left, rec.pseudoPlaces.before.top], ['246px', '45.594px']);
  assert.equal(sent.at(-1), 'detach');
});

test('a box the browser cannot give loses its record; pages without such a box are not asked', async () => {
  const rec = area();
  await readAreaPlaces(page(undefined), [rec]);
  assert.deepEqual(rec.pseudoPlaces, {});
  await readAreaPlaces({}, [{ path: ['1'], pseudoPlaces: { before: { top: '0px' } } }]); // no evaluate, no session
});
