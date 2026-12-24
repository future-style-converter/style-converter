"""lanekit.runs: the run lookup, the IR walk, the stem <-> key names and the scorer idiom. Stdlib only."""
import json
import os
import shutil
import tempfile
import unittest

from lanekit import runs
import gate_common


def make_run(root, name, docs, manifests):
    """A synthetic run dir: docs {sec: {stem: components}}, manifests {sec: results}."""
    rd = os.path.join(root, name)
    for sec, by_stem in docs.items():
        d = os.path.join(rd, 'sections', sec, 'per-test-ir')
        os.makedirs(d)
        for stem, comps in by_stem.items():
            with open(os.path.join(d, stem + '.json'), 'w') as fh:
                json.dump({'components': comps}, fh)
    for sec, results in manifests.items():
        d = os.path.join(rd, 'sections', sec)
        os.makedirs(d, exist_ok=True)
        with open(os.path.join(d, 'manifest.json'), 'w') as fh:
            json.dump({'wpt': {'results': results}}, fh)
    return rd


def diffs(**k):
    return {'browserRef': {'diffs': k}}


class Names(unittest.TestCase):
    def test_stem_of_key(self):
        # css/<sec>/ and a trailing alphabetic extension are dropped; / becomes __.
        self.assertEqual(runs.stem_of_key('s', 'css/s/a/b-001.html'), 'wpt__s__a__b-001')
        self.assertEqual(runs.stem_of_key('s', 'css/s/x.XHT'), 'wpt__s__x')
        # an extension with a digit is not an extension; a key of another section keeps its section path.
        self.assertEqual(runs.stem_of_key('s', 'css/s/x.v2'), 'wpt__s__x.v2')
        self.assertEqual(runs.stem_of_key('s', 'css/t/x.html'), 'wpt__s__t__x')
        self.assertEqual(runs.stem_of_key('s', 's/x'), 'wpt__s__x')
        # only the LAST dot starts the extension (real runs hold *.tentative.html keys).
        self.assertEqual(runs.stem_of_key('s', 'css/s/a.tentative.html'), 'wpt__s__a.tentative')

    def test_test_of_stem(self):
        self.assertEqual(runs.test_of_stem('s', 'wpt__s__a__b-001'), 'a/b-001')


class Idiom(unittest.TestCase):
    def test_is_scored(self):
        self.assertTrue(runs.is_scored({'ssim': 0.5}))
        self.assertTrue(runs.is_scored({'ssim': 1}))
        self.assertFalse(runs.is_scored({'ssim': True}), 'a JSON boolean is not a score')
        self.assertFalse(runs.is_scored({'ssim': '0.5'}), 'a string is not a score')
        self.assertFalse(runs.is_scored({'ssim': 0.9, 'scoreExcluded': True}), 'excluded is unmeasured')
        self.assertFalse(runs.is_scored(None))
        self.assertFalse(runs.is_scored([0.5]))
        # scoreExcluded is tested with JS truthiness (score-gate is JS): [] and {} exclude; 0, '' and None do not.
        self.assertFalse(runs.is_scored({'ssim': 0.5, 'scoreExcluded': []}))
        self.assertFalse(runs.is_scored({'ssim': 0.5, 'scoreExcluded': {}}))
        self.assertFalse(runs.is_scored({'ssim': 0.5, 'scoreExcluded': 'yes'}))
        for falsy in (0, 0.0, '', None, False, float('nan')):
            self.assertTrue(runs.is_scored({'ssim': 0.5, 'scoreExcluded': falsy}), repr(falsy))

    def test_cell_text(self):
        self.assertEqual(runs.cell_text((0.25, True)), 'P 0.25')
        self.assertEqual(runs.cell_text((1, False)), 'f 1')


class RunDir(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp(prefix='lanekit-runs-')

    def tearDown(self):
        shutil.rmtree(self.tmp)

    def test_cells(self):
        rd = make_run(self.tmp, 'synth-open', {'z': {'wpt__z__a': []}}, {'s': {
            'css/s/a.html': diffs(**{'web-ref': {'ssim': 0.75, 'wptPass': True}, 'ios-ref': {'ssim': 1, 'wptPass': 'true'},
                                     'android-ref': {'ssim': 0.5, 'scoreExcluded': True}}),
            'css/s/a.htm': diffs(**{'web-ref': {'ssim': 0.1, 'wptPass': False}}),
            'css/s/b.html': diffs(**{'web-ref': {'ssim': True}}),
        }})
        c = runs.cells(rd)
        # pass only for the boolean True; the int stays an int; excluded and boolean ssim are not cells; the
        # first key of a stem wins (a.html before a.htm in manifest order).
        self.assertEqual(c, {'wpt__s__a': {'web': (0.75, True), 'ios': (1, False)}})
        self.assertIsInstance(c['wpt__s__a']['ios'][0], int)
        # section z has documents but no manifest: it has no cells (and is not an error).
        self.assertNotIn('wpt__z__a', c)

    def test_cells_keep_last(self):
        rd = make_run(self.tmp, 'synth-open', {}, {'s': {
            'css/s/a.html': diffs(**{'web-ref': {'ssim': 0.1, 'wptPass': False}}),
            'css/s/a.htm': diffs(**{'web-ref': {'ssim': 0.9, 'wptPass': True}}),
        }})
        self.assertEqual(runs.cells(rd)['wpt__s__a'], {'web': (0.1, False)}, 'first key of a stem by default')
        self.assertEqual(runs.cells(rd, keep='last')['wpt__s__a'], {'web': (0.9, True)})
        with self.assertRaises(ValueError):
            runs.cells(rd, keep='middle')

    def test_iter_docs_order(self):
        rd = make_run(self.tmp, 'synth-open', {'b': {'wpt__b__z': [], 'wpt__b__a': [{'id': 'x'}]}, 'a': {'wpt__a__m': []}}, {})
        os.makedirs(os.path.join(rd, 'sections', 'c'))          # a section with no per-test-ir is skipped
        with open(os.path.join(rd, 'sections', 'b', 'per-test-ir', 'notes.txt'), 'w') as fh:
            fh.write('not a document')
        got = [(s, st) for s, st, _ in runs.iter_docs(rd)]
        self.assertEqual(got, [('a', 'wpt__a__m'), ('b', 'wpt__b__a'), ('b', 'wpt__b__z')])
        self.assertEqual(runs.count_docs(rd), 3)

    def test_iter_docs_names_a_document_that_is_not_json(self):
        rd = make_run(self.tmp, 'synth-open', {'s': {'wpt__s__a': []}}, {})
        with open(os.path.join(rd, 'sections', 's', 'per-test-ir', 'wpt__s__a.json'), 'w') as fh:
            fh.write('{')
        with self.assertRaises(ValueError) as cm:
            list(runs.iter_docs(rd))
        self.assertIn(os.path.join('s', 'per-test-ir', 'wpt__s__a.json'), str(cm.exception))

    def test_run_dir(self):
        rd = make_run(self.tmp, 'synth-open', {'a': {}}, {})
        self.assertEqual(runs.run_dir('synth-open', runs_root=self.tmp), os.path.abspath(rd))
        self.assertEqual(runs.run_dir(rd), os.path.abspath(rd))
        with self.assertRaises(gate_common.UsageError):
            runs.run_dir('absent-run', runs_root=self.tmp)


if __name__ == '__main__':
    unittest.main()
