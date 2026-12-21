"""Differential against the frozen per-wave copies (needs numpy + PIL): the shared engine and helpers give the frozen
files' numbers on the same synthetic inputs. The frozen sources are executed from a copy of their text in a temp mirror
(never from their tracked location); their module level only computes paths and builds lambdas."""
import json
import os
import tempfile
import unittest

import numpy as np

from geomlib import residual_engine as E, pixels, captures
from geomlib.residual import load_specs

TITAN = os.path.dirname(os.path.dirname(os.path.dirname(os.path.realpath(__file__))))
REPO = os.path.dirname(os.path.dirname(TITAN))
# The frozen copies and the specs module are named once, in the lane's goldens.json (no wave literal in test code).
with open(os.path.join(TITAN, 'fixtures', 'geometry', 'goldens.json'), encoding='utf-8') as _fh:
    GOLDENS = json.load(_fh)
FROZEN_RESIDUAL = os.path.join(REPO, GOLDENS['frozen']['residual'])
FROZEN_COMMON = os.path.join(REPO, GOLDENS['frozen']['common'])
SPECS_55 = os.path.join(REPO, GOLDENS['specs'])


def run_frozen(src, mirror, rel):
    """Execute a frozen file's source as if it sat at <mirror>/<rel>; return its namespace."""
    f = os.path.join(mirror, rel)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    with open(src, encoding='utf-8') as fh:
        text = fh.read()
    with open(f, 'w', encoding='utf-8') as fh:
        fh.write(text)
    ns = {'__file__': f, '__name__': 'frozen'}
    exec(compile(text, f, 'exec'), ns)
    return ns


def picture_pair(seed, h=360, w=400):
    """A base of palette blocks and a capture with recoloured blocks, moved blocks and single-pixel noise."""
    rs = np.random.RandomState(seed)
    cols = np.array([(255, 255, 255), (0, 128, 0), (255, 127, 255), (102, 204, 255), (255, 255, 0), (0, 0, 0),
                     (40, 130, 130), (230, 30, 30), (240, 240, 40), (60, 60, 200), (128, 128, 128), (220, 40, 220)], np.int16)
    B = np.zeros((h, w, 3), np.int16); B[...] = 255
    for _ in range(40):
        y, x, hh, ww = rs.randint(0, h - 20), rs.randint(0, w - 20), rs.randint(2, 20), rs.randint(2, 20)
        B[y:y + hh, x:x + ww] = cols[rs.randint(len(cols))]
    C = B.copy()
    for _ in range(12):
        y, x, hh, ww = rs.randint(0, h - 20), rs.randint(0, w - 20), rs.randint(1, 12), rs.randint(1, 12)
        C[y:y + hh, x:x + ww] = cols[rs.randint(len(cols))]
    for _ in range(60):
        C[rs.randint(h), rs.randint(w)] = rs.randint(0, 256, 3)
    return C, B


class Parity(unittest.TestCase):
    def setUp(self):
        for f in (FROZEN_RESIDUAL, FROZEN_COMMON):
            if not os.path.exists(f):
                self.skipTest(f'{os.path.dirname(f)} absent')
        self.tmp = tempfile.TemporaryDirectory()
        self.mirror = self.tmp.name

    def tearDown(self):
        self.tmp.cleanup()

    def test_read_arrays_equals_frozen_on_every_declared_cell(self):
        fr = run_frozen(FROZEN_RESIDUAL, self.mirror, GOLDENS['frozen']['residual'])
        specs = load_specs(SPECS_55)['SPECS']
        totals = [0, 0, 0]
        for i, cell in enumerate(sorted(specs)):
            C, B = picture_pair(i)
            mine, theirs = E.read_arrays(C, B, specs[cell])[:3], fr['read_arrays'](C, B, fr['SPECS'][cell])[:3]
            self.assertEqual(mine, theirs, cell)
            totals = [t + m for t, m in zip(totals, mine)]
        # Teeth: the pairs exercise all three reads, so equality is not 0 == 0 everywhere.
        self.assertTrue(all(t > 0 for t in totals), totals)

    def test_bands_and_paths_equal_geometry_common(self):
        gc = run_frozen(FROZEN_COMMON, self.mirror, GOLDENS['frozen']['common'])
        C, _ = picture_pair(99, 60, 50)
        px = {(x, y): tuple(int(v) for v in C[y, x]) for y in range(60) for x in range(50)}
        pred = lambda p: sum(p) < 300
        for gap in (0, 1, 2, 4):
            want = gc['bands'](px, 3, 47, 0, 60, pred, gap)
            self.assertEqual(pixels.bands(px, 3, 47, 0, 60, pred, gap), want)
            m = np.zeros((60, 50), bool); m[:, 3:47] = (C[:, 3:47].sum(axis=2) < 300)
            self.assertEqual([tuple(b) for b in E.row_bands(m, gap)], [(t, b) for t, b, _, _ in want])
        self.assertEqual(pixels.bbox(px, 50, 60, pred), gc['bbox'](px, 50, 60, pred))
        self.assertEqual(pixels.near((1, 2), (3, 2), 2), gc['near']((1, 2), (3, 2), 2))
        sha = os.path.basename(os.path.dirname(gc['REFS']))   # the revision geometry_common hard-codes
        mine = captures.paths(os.path.join(self.mirror, 'tools', 'titan', 'runs', 'r1'), captures.refs_dir(self.mirror, sha), 'css-x', 'a/b-1')
        self.assertEqual([(l, os.path.normpath(p)) for l, p in mine], [(l, os.path.normpath(p)) for l, p in gc['paths']('r1', 'css-x', 'a/b-1')])


if __name__ == '__main__':
    unittest.main()
