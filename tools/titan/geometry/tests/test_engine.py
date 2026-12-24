"""The residual engine on synthetic pictures (needs numpy + PIL): each read can fail, a fixed picture reads 0 / 0 / 0."""
import os
import tempfile
import unittest

import numpy as np
from PIL import Image

from geomlib import residual_engine as E
from geomlib.residual import Residual, load_specs
from geomlib.captures import cell_path

WHITE, GREEN, RED, GREY = (255, 255, 255), (0, 128, 0), (255, 0, 0), (128, 128, 128)


def pic(h=20, w=20, fill=WHITE):
    a = np.zeros((h, w, 3), np.int16); a[...] = fill
    return a


class Reads(unittest.TestCase):
    MASK = {'zone': [('mask', ['green'], 0)], 'ink': ['green']}

    def test_identity_reads_zero(self):
        B = pic(); B[5:10, 5:10] = GREEN
        self.assertEqual(E.read_arrays(B.copy(), B, self.MASK)[:3], (0, 0, 0))

    def test_paint_outside_the_zone(self):
        B = pic(); B[5:10, 5:10] = GREEN
        C = B.copy(); C[18, 18] = GREY            # far from any green on either picture
        self.assertEqual(E.read_arrays(C, B, self.MASK)[:3], (1, 0, 0))

    def test_moved_shape_vacates_to_background_only(self):
        B = pic(); B[5:10, 5:10] = GREEN
        C = pic(); C[5:10, 10:15] = GREEN         # moved right: the vacated columns show white -> clean
        self.assertEqual(E.read_arrays(C, B, self.MASK)[:3], (0, 0, 0))
        C[5, 5] = GREY                            # a vacated px that is not background
        self.assertEqual(E.read_arrays(C, B, self.MASK)[1], 1)

    def test_hole_in_a_shape_that_did_not_move(self):
        B = pic(); B[5:10, 5:10] = GREEN
        C = B.copy(); C[7, 7] = WHITE             # white, but beside green that stayed: a hole
        self.assertEqual(E.read_arrays(C, B, self.MASK)[:3], (0, 1, 0))

    def test_non_class_colour_inside_a_rect_zone(self):
        spec = {'zone': [('rect', (0, 0, 10, 10))], 'ink': [], 'aa': 'neutral'}
        B = pic(); C = B.copy(); C[2, 2] = GREY   # neutral grey: declared AA -> ok
        self.assertEqual(E.read_arrays(C, B, spec)[:3], (0, 0, 0))
        C[3, 3] = RED                             # red is no declared class
        self.assertEqual(E.read_arrays(C, B, spec)[:3], (0, 0, 1))

    def test_second_component_in_a_window(self):
        spec = {'zone': [], 'ink': ['red'], 'windows': [(0, 0, 10, 10)]}
        B = pic(); C = B.copy(); C[1, 1:4] = RED; C[8, 8] = RED   # two separate changes: the smaller one is stray
        self.assertEqual(E.read_arrays(C, B, spec)[:3], (0, 0, 1))

    def test_size_mismatch_counts_every_pixel(self):
        self.assertEqual(E.read_arrays(pic(4, 5), pic(4, 6), self.MASK)[:3], (20, 0, 0))

    def test_decided_picture_accepted_inside_a_window(self):
        spec = {'zone': [], 'ink': [], 'windows': [(0, 0, 4, 4)]}
        B = pic(); C = B.copy(); C[1, 1] = RED
        self.assertEqual(E.read_arrays(C, B, spec)[2], 1)
        self.assertEqual(E.read_arrays(C, B, spec, also=[C.copy()])[2], 0)


class ReadCell(unittest.TestCase):
    def test_png_pair_ok_and_fail_lines(self):
        # Through PNG files and the stdlib wrapper: the OK line and the FAIL line are the frozen read's texts.
        cell = 'sec/t.html android'
        spec = {cell: {'zone': [('mask', ['green'], 0)], 'ink': ['green']}}
        with tempfile.TemporaryDirectory() as d:
            run, base = os.path.join(d, 'run'), os.path.join(d, 'base')
            for r, a in ((base, pic()), (run, pic())):
                os.makedirs(os.path.dirname(cell_path(r, cell)), exist_ok=True)
                Image.fromarray(a.astype(np.uint8)).save(cell_path(r, cell))
            self.assertEqual(Residual(spec).read(run, base, 'b0', cell)['line'], 'residual 0 / 0 / 0 vs b0')
            a = pic(); a[0, 0] = RED
            Image.fromarray(a.astype(np.uint8)).save(cell_path(run, cell))
            r = Residual(spec).read(run, base, 'b0', cell)
            self.assertEqual((r['state'], r['outside'], r['vacated'], r['nonClass']), ('FAIL', 1, 0, 0))
            self.assertTrue(r['line'].startswith('residual: 1 px differ from b0 OUTSIDE the declared change zone'))

    def test_specs_module_classes_are_registered(self):
        # A specs module that adds a colour class (PRED) and inks with it: the class is registered before the read, so a
        # cyan square inside the zone reads 0 / 0 / 0 (unregistered, the engine has no 'cyan' to call).
        cell = 'sec/t.html web'
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, 'specs.py')
            with open(f, 'w') as fh:
                fh.write("PRED = {'cyan': lambda a: (a[..., 0] < 10) & (a[..., 1] > 245) & (a[..., 2] > 245)}\n"
                         "SPECS = {%r: {'zone': [('rect', (2, 2, 8, 8))], 'ink': ['cyan']}}\n" % cell)
            ns = load_specs(f)
            run, base = os.path.join(d, 'run'), os.path.join(d, 'base')
            a = pic(); a[3:6, 3:6] = (0, 255, 255)
            save(cell_path(base, cell), pic()); save(cell_path(run, cell), a)
            res = Residual(ns['SPECS'], (), None, {k: ns.get(k) for k in ('PRED', 'PALETTE')})
            self.assertEqual(res.read(run, base, 'b0', cell)['state'], 'OK')
            # The class lives only for the read: the same module loads again and a second Residual reads the same
            # (registered for good, both were refused as a redefinition of 'cyan').
            ns2 = load_specs(f)
            res2 = Residual(ns2['SPECS'], (), None, {k: ns2.get(k) for k in ('PRED', 'PALETTE')})
            self.assertEqual(res2.read(run, base, 'b0', cell)['state'], 'OK')

    def test_decided_picture_source_wired_through_windows_also(self):
        # WINDOWS_ALSO through the stdlib wrapper: the decided picture of another run, equal to the capture inside a
        # recorded window, accepts a colour no class names; without the source the same pixel is non-class.
        cell = 'sec/t.html android'
        spec = {cell: {'zone': [], 'ink': [], 'windows': [(0, 0, 4, 4)]}}
        with tempfile.TemporaryDirectory() as d:
            run, base, pre = (os.path.join(d, x) for x in ('run', 'base', 'pre'))
            a = pic(); a[1, 1] = RED
            save(cell_path(base, cell), pic()); save(cell_path(run, cell), a); save(cell_path(pre, cell), a)
            resolve = lambda r: pre if r == 'pre' else None
            self.assertEqual(Residual(spec, ['pre:' + cell], resolve).read(run, base, 'b0', cell)['state'], 'OK')
            r = Residual(spec, [], resolve).read(run, base, 'b0', cell)
            self.assertEqual((r['state'], r['nonClass']), ('FAIL', 1))


def save(p, a):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    Image.fromarray(a.astype(np.uint8)).save(p)


if __name__ == '__main__':
    unittest.main()
