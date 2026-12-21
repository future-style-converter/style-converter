"""The residual read's stdlib half (geomlib.residual): spec loading, NO SPEC / MISSING decided on paths alone, the
decided-picture sources, and the wave-55 data module's equality with the frozen engine file's declarations."""
import json
import os
import sys
import tempfile
import types
import unittest

from geomlib.residual import Residual, load_specs, check_specs
from geomlib.captures import cell_path

TITAN = os.path.dirname(os.path.dirname(os.path.dirname(os.path.realpath(__file__))))
REPO = os.path.dirname(os.path.dirname(TITAN))
# The golden inputs are named once, in the lane's goldens.json (no wave literal in test code).
with open(os.path.join(TITAN, 'fixtures', 'geometry', 'goldens.json'), encoding='utf-8') as _fh:
    GOLDENS = json.load(_fh)
SPECS_55 = os.path.join(REPO, GOLDENS['specs'])
FROZEN_55 = os.path.join(REPO, GOLDENS['frozen']['residual'])


class NoEngine(Residual):
    """A Residual whose numpy engine must never be reached (the CI path)."""
    def engine(self):
        raise AssertionError('the numpy engine was imported for a read that needs no picture')


def touch(p):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, 'wb').close()


class Specs(unittest.TestCase):
    def test_load_requires_specs(self):
        # A data module without a SPECS dict is an error, never an empty declaration set.
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, 's.py')
            with open(f, 'w') as fh:
                fh.write('X = 1\n')
            with self.assertRaises(ValueError):
                load_specs(f)

    def test_specs_module_loads(self):
        ns = load_specs(SPECS_55)
        self.assertEqual(len(ns['SPECS']), GOLDENS['specsCount'])
        self.assertEqual(len(ns['WINDOWS_ALSO']), 5)

    def test_specs_module_equals_frozen_declarations(self):
        # The moved data must be the frozen file's own: execute its source (never its tracked location) with stub numpy /
        # PIL when the real ones are absent (its module level only builds lambdas), then compare SPECS and WINDOWS_ALSO.
        if not os.path.exists(FROZEN_55):
            self.skipTest('the frozen per-wave folder is absent')
        # Only stubs this test planted are taken back out: popping a REAL numpy (imported here) would leave its
        # submodules behind and break the next `import numpy` (geomlib.classes, via load_specs' check).
        saved, stubbed = {k: sys.modules.get(k) for k in ('numpy', 'PIL', 'PIL.Image')}, False
        try:
            try:
                import numpy, PIL.Image  # noqa: F401
            except ImportError:
                stubbed = True
                sys.modules['numpy'] = types.ModuleType('numpy')
                pil = types.ModuleType('PIL'); pil.Image = types.ModuleType('PIL.Image')
                sys.modules['PIL'], sys.modules['PIL.Image'] = pil, pil.Image
            with tempfile.TemporaryDirectory() as d:
                ns = {'__file__': os.path.join(d, 'residual-read.py'), '__name__': 'frozen_residual'}
                with open(FROZEN_55, encoding='utf-8') as fh:
                    exec(compile(fh.read(), ns['__file__'], 'exec'), ns)
        finally:
            for k, v in (saved.items() if stubbed else ()):
                if v is None:
                    sys.modules.pop(k, None)
                else:
                    sys.modules[k] = v
        mine = load_specs(SPECS_55)
        self.assertEqual(mine['SPECS'], ns['SPECS'])
        self.assertEqual(mine['WINDOWS_ALSO'], ns['WINDOWS_ALSO'])

    def test_extend_refuses_a_redefined_class(self):
        # A later wave adds classes through its specs module; redefining one would silently change every recorded cell
        # that reads it. Refused, and a refused call leaves both tables untouched; a new name is added. geomlib.classes
        # imports without numpy (names only), so this runs on CI.
        from geomlib import classes
        white, n_pred, n_pal = classes.PRED['white'], len(classes.PRED), len(classes.PALETTE)
        with self.assertRaises(ValueError):
            classes.extend({'cyan': len}, {'white': (1, 2, 3)})
        self.assertEqual((classes.PRED['white'], len(classes.PRED), len(classes.PALETTE)), (white, n_pred, n_pal))
        classes.extend({'cyan': len}, {'cyanP': (0, 255, 255)})
        self.assertEqual((classes.PRED['cyan'], classes.PALETTE['cyanP']), (len, (0, 255, 255)))

    def test_check_refuses_what_the_engine_would_crash_on(self):
        # Each declaration below would crash residual_engine.read_arrays (or misread) only AFTER the probes ran; the
        # check names it at load. A declaration using a class the module itself adds is accepted.
        ok = {'zone': [('mask', ['cyan'], 0)], 'ink': ['cyan']}
        bad = {
            'c/t.html': (ok, 'a cell is'),
            'c/t.html web': ({'zone': [('mask', ['nosuch'], 0)], 'ink': []}, "class 'nosuch' is not defined"),
            'c/u.html web': ({'zone': []}, "no 'ink'"),
            'c/v.html web': ({'zone': [], 'ink': [], 'inks': []}, "unknown key 'inks'"),
            'c/w.html web': ({'zone': [('circle', 1)], 'ink': []}, 'is not mask / bands / rect'),
            'c/x.html web': ({'zone': [], 'ink': [], 'aa': 'box'}, 'needs a palette list'),
            'c/y.html web': ({'zone': [], 'ink': [], 'aa': 'ramp', 'palette': ['nosuchP']}, "palette colour 'nosuchP'"),
        }
        for cell, (spec, why) in bad.items():
            problems = check_specs({'SPECS': {cell: spec}, 'PRED': {'cyan': len}})
            self.assertTrue(any(why in p for p in problems), (cell, problems))
        self.assertEqual(check_specs({'SPECS': {'c/t.html web': ok}, 'PRED': {'cyan': len}}), [])
        self.assertTrue(check_specs({'SPECS': {}, 'PRED': {'white': len}}))
        self.assertTrue(check_specs({'SPECS': {}, 'WINDOWS_ALSO': ['c/t.html web']}))

    def test_check_names_every_shape_it_refuses(self):
        # One row per refusal branch of check_specs (and per condition of a zone / window shape), plus the accepted
        # shapes beside them: each branch has a row that fails when the branch is removed or loosened, and the accepted
        # rows fail when a check is made stricter than the engine needs.
        cell = 'c/t.html web'
        spec = lambda **kw: {'SPECS': {cell: dict({'zone': [], 'ink': []}, **kw)}}
        zone = lambda *comps: spec(zone=list(comps))
        refused = [
            ({'SPECS': {}, 'PRED': ['cyan']}, 'PRED / PALETTE must be dicts'),
            ({'SPECS': {}, 'PALETTE': 5}, 'PRED / PALETTE must be dicts'),
            ({'SPECS': {}, 'PRED': {'cyan': 5}}, "PRED 'cyan' is not callable"),
            ({'SPECS': {}, 'PALETTE': {'cyanP': (0, 255)}}, "PALETTE 'cyanP' is not an (r, g, b) of ints"),
            ({'SPECS': {}, 'PALETTE': {'cyanP': (0, 255, 9.5)}}, "PALETTE 'cyanP' is not an (r, g, b) of ints"),
            ({'SPECS': {7: {'zone': [], 'ink': []}}}, 'a cell is'),
            ({'SPECS': {'c/t.html tv': {'zone': [], 'ink': []}}}, 'a cell is'),
            ({'SPECS': {cell: ['zone']}}, 'is not a dict'),
            (spec(zone=None), "no 'zone'"),
            (spec(vacate=['nosuch']), "class 'nosuch' is not defined"),
            (zone(('mask', ['white'])), 'is not mask / bands / rect'),
            (zone(('mask', 'white', 0)), 'is not mask / bands / rect'),
            (zone(('mask', ['white'], 1.5)), 'is not mask / bands / rect'),
            (zone(('mask', ['nosuch'], 0)), "class 'nosuch' is not defined"),
            (zone(('bands', 'core', (0, 0, 9, 9), 1)), 'is not mask / bands / rect'),
            (zone(('bands', ['core'], (0, 0, 9, 9), 1, 2)), 'is not mask / bands / rect'),
            (zone(('bands', 'core', (0, None, 9, 9), 1, 2)), 'is not mask / bands / rect'),
            (zone(('bands', 'core', (0, 0, 9), 1, 2)), 'is not mask / bands / rect'),
            (zone(('bands', 'core', (0, 0, 9, 9), 1, 2.0)), 'is not mask / bands / rect'),
            (zone(('bands', 'nosuch', (0, 0, 9, 9), 1, 2)), "class 'nosuch' is not defined"),
            (zone(('rect', (0, 0, 9, None))), 'is not mask / bands / rect'),
            (zone(('rect', (0, 0, 9, 9), 1)), 'is not mask / bands / rect'),
            (zone(('rect', '0 0 9 9')), 'is not mask / bands / rect'),
            (zone(()), 'is not mask / bands / rect'),
            (spec(aa='blur'), "aa 'blur' is not one of"),
            (spec(aa='segment'), "aa 'segment' needs a palette list"),
            (spec(aa='neutral', palette=['nosuchP']), "palette colour 'nosuchP' is not defined"),
            (spec(windows=(0, 0, 4, 4)), 'windows must be a list'),
            (spec(windows=[(0, 0, 4)]), 'windows must be a list'),
            ({'SPECS': {}, 'WINDOWS_ALSO': [':' + cell]}, 'is not "<run>:<cell>"'),
            ({'SPECS': {}, 'WINDOWS_ALSO': ['pre:c/t.html']}, 'is not "<run>:<cell>"'),
            ({'SPECS': {}, 'WINDOWS_ALSO': [5]}, 'is not "<run>:<cell>"'),
        ]
        for ns, why in refused:
            problems = check_specs(ns)
            self.assertTrue(any(why in p for p in problems), (ns, why, problems))
        accepted = [
            zone(('mask', ('white', 'core'), 2), ('bands', 'core', (0, 0, None, None), 1, 2), ('rect', [0, 0, 9, 9])),
            spec(vacate=['white'], aa='neutral'), spec(aa=None), spec(aa='box', palette=['white', 'cyanP']),
            spec(aa='ramp', palette=[]), spec(windows=[(0, 0, 4, 4), [1, 1, 2, 2]]),
            {'SPECS': {'c/t.html ios': {'zone': [], 'ink': []}, 'd/u android': {'zone': [], 'ink': []}},
             'WINDOWS_ALSO': ['pre:c/t.html ios'], 'PRED': None},
        ]
        for ns in accepted:
            ns = dict(ns, PALETTE={'cyanP': (0, 255, 255)}) if 'PALETTE' not in ns else ns
            self.assertEqual(check_specs(ns), [], ns)

    def test_load_turns_every_failure_into_a_specs_error(self):
        # Whatever a data module does — declare a type check_specs never foresaw (a list where a class name goes, an int
        # where a list goes, a non-string key beside a string one) or call sys.exit() — load_specs raises SpecsError
        # naming the file (the CLIs: exit 2, one line), never a TypeError, and never ends the process.
        from geomlib.residual import SpecsError
        cell = 'c/t.html web'
        cases = [
            ("SPECS = {%r: {'zone': [], 'ink': [['white']]}}\n" % cell, 'cannot be checked (TypeError'),
            ("SPECS = {%r: {'zone': [], 'ink': [], 'vacate': 5}}\n" % cell, 'cannot be checked (TypeError'),
            ("SPECS = {%r: {'zone': [], 'ink': [], 1: 2, 'x': 3}}\n" % cell, 'cannot be checked (TypeError'),
            ("WINDOWS_ALSO = 5\nSPECS = {}\n", 'cannot be checked (TypeError'),
            ("import sys\nsys.exit(0)\nSPECS = {}\n", 'failed to load (SystemExit'),
            ("raise RuntimeError('boom')\n", 'failed to load (RuntimeError: boom)'),
        ]
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, 's.py')
            for src, why in cases:
                with open(f, 'w') as fh:
                    fh.write(src)
                with self.assertRaises(SpecsError) as cm:
                    load_specs(f)
                self.assertIn(why, str(cm.exception), src)
                self.assertIn(f, str(cm.exception))

    def test_extended_classes_do_not_outlive_the_read(self):
        # A specs module's classes are registered only inside classes.extended(): afterwards both tables are as before,
        # so the same module loads (and reads) again in one process — a library caller builds more than one Residual.
        from geomlib import classes
        before = (dict(classes.PRED), dict(classes.PALETTE))
        with classes.extended({'cyan': len}, {'cyanP': (0, 255, 255)}):
            self.assertEqual((classes.PRED['cyan'], classes.PALETTE['cyanP']), (len, (0, 255, 255)))
            with self.assertRaises(ValueError):                 # a clash inside the block is still refused
                with classes.extended({'cyan': abs}):
                    pass
            self.assertIs(classes.PRED['cyan'], len)            # ... and the refused call took nothing out
        self.assertEqual((classes.PRED, classes.PALETTE), before)
        with self.assertRaises(KeyError):                       # the block is left as it was even when the body raises
            with classes.extended({'cyan': len}):
                raise KeyError('body')
        self.assertEqual((classes.PRED, classes.PALETTE), before)
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, 's.py')
            with open(f, 'w') as fh:
                fh.write("PRED = {'cyan': len}\nSPECS = {'c/t.html web': {'zone': [], 'ink': ['cyan']}}\n")
            ns = load_specs(f)
            with classes.extended(ns['PRED']):
                pass
            self.assertEqual(load_specs(f)['SPECS'], ns['SPECS'])   # a second load of the same module is not a clash


class Read(unittest.TestCase):
    SPEC = {'c/t.html web': {'zone': [('rect', (0, 0, 1, 1))], 'ink': []}}

    def test_no_spec(self):
        r = NoEngine({}).read('/r', '/b', 'b', 'c/t.html web')
        self.assertEqual(r, {'state': 'NO SPEC', 'line': 'residual: no declared zone for c/t.html web'})

    def test_missing_run_then_base(self):
        # The run is named first when both are missing; the base only when the run's capture exists. No picture is decoded.
        with tempfile.TemporaryDirectory() as d:
            run, base = os.path.join(d, 'run'), os.path.join(d, 'base')
            res = NoEngine(self.SPEC)
            self.assertEqual(res.read(run, base, 'b', 'c/t.html web')['line'], 'residual: capture MISSING (run c/t.html web)')
            touch(cell_path(run, 'c/t.html web'))
            res = NoEngine(self.SPEC)
            r = res.read(run, base, 'b', 'c/t.html web')
            self.assertEqual((r['state'], r['line']), ('MISSING', 'residual: capture MISSING (base c/t.html web)'))
            self.assertEqual(NoEngine(self.SPEC).read(run, None, 'b', 'c/t.html web')['state'], 'MISSING')

    def test_also_sources(self):
        # A decided-picture source is used only for its own cell, and skipped when its run does not resolve or its
        # capture is absent (the frozen behaviour; a FOLLOW-UP would make it MISSING).
        with tempfile.TemporaryDirectory() as d:
            pre = os.path.join(d, 'pre'); touch(cell_path(pre, 'c/t.html web'))
            res = Residual({}, ['pre:c/t.html web', 'gone:c/t.html web', 'pre:c/u.html web', 'pre:c/v.html web'],
                           resolve=lambda r: pre if r == 'pre' else None)
            self.assertEqual(res.also_paths('c/t.html web'), [cell_path(pre, 'c/t.html web')])
            self.assertEqual(res.also_paths('c/v.html web'), [])


if __name__ == '__main__':
    unittest.main()
