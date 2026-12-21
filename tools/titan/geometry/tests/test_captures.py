"""Capture / ref path layout (geomlib.captures). Stdlib only."""
import os
import unittest

from geomlib import captures


class Layout(unittest.TestCase):
    def test_capture_path(self):
        # section-runner layout: <run>/sections/<sec>/<platform dir>/wpt__<sec>__<flat>.png
        p = captures.capture_path('/r', 'css-text', 'hyphens/x-001', 'ios')
        self.assertEqual(p, os.path.join('/r', 'sections', 'css-text', 'ios-screenshots', 'wpt__css-text__hyphens__x-001.png'))

    def test_paths_order(self):
        # ref first (a probe's self-check row), then web, ios, android
        out = captures.paths('/r', '/refs', 'sec', 'a/b')
        self.assertEqual([l for l, _ in out], ['ref', 'web', 'ios', 'android'])
        self.assertEqual(out[0][1], os.path.join('/refs', 'sec', 'a__b.png'))
        self.assertTrue(out[3][1].endswith(os.path.join('android-screenshots', 'wpt__sec__a__b.png')))

    def test_cell_strips_html_only_when_present(self):
        # residual cells carry '.html'; a cell without it keeps its full name
        self.assertEqual(captures.split_cell('sec/a/b.html android'), ('sec', 'a/b', 'android'))
        self.assertEqual(captures.split_cell('sec/a/b.htm web'), ('sec', 'a/b.htm', 'web'))
        self.assertEqual(captures.cell_path('/r', 'sec/a/b.html web'), captures.capture_path('/r', 'sec', 'a/b', 'web'))

    def test_refs_dir(self):
        self.assertEqual(captures.refs_dir('/t', 'abc', 'v'), os.path.join('/t', 'tools', 'wpt', 'refs', 'abc', 'v'))
        self.assertTrue(captures.refs_dir('/t', 'abc').endswith(captures.DEFAULT_VARIANT))


class RunId(unittest.TestCase):
    def test_run_id_names_the_dir_by_its_own_name(self):
        # Every spelling of one run dir gives the id a runs root holds it under (the records' canonical run id).
        import tempfile
        with tempfile.TemporaryDirectory() as t:
            runs, other = os.path.join(t, 'runs'), os.path.join(t, 'other')
            for d in (os.path.join(runs, 'synth-final', 'sections'), os.path.join(t, 'archive', 'zzz', 'sections'), other):
                os.makedirs(d)
            final = os.path.join(runs, 'synth-final')
            os.symlink(final, os.path.join(other, 'xx'))                        # an alias outside the root
            os.symlink(final, os.path.join(runs, 'alias'))                      # an alias inside the root
            os.symlink(os.path.join(t, 'archive', 'zzz'), os.path.join(runs, 'synth-link'))   # an entry linked outside
            os.symlink(os.path.join(t, 'archive', 'zzz'), os.path.join(runs, 'aaa-link'))     # a second entry for it
            for spelled in (final, final + '/', os.path.join(other, 'xx'), os.path.join(runs, 'alias')):
                self.assertEqual(captures.run_id(spelled, [runs]), 'synth-final', spelled)
            # the entry's own name when its link target is held by no root (not another entry for the same dir)
            self.assertEqual(captures.run_id(os.path.join(runs, 'synth-link'), [runs]), 'synth-link')
            self.assertEqual(captures.run_id(os.path.join(runs, 'aaa-link'), [runs]), 'aaa-link')
            # a dir no root holds: None (the caller decides); a missing or empty root is skipped
            self.assertIsNone(captures.run_id(os.path.join(t, 'archive', 'zzz'), [os.path.join(t, 'gone'), None]))
            # roots are tried in order: the first root holding the dir names it
            self.assertEqual(captures.run_id(os.path.join(other, 'xx'), [other, runs]), 'synth-final')
            # a letter-case spelling on a case-insensitive volume: the entry as the root lists it
            upper = os.path.join(runs, 'SYNTH-FINAL')
            if os.path.exists(upper):
                self.assertEqual(captures.run_id(upper, [runs]), 'synth-final')
            # the scan fallback: a dir reachable only through an entry of another name
            os.rename(os.path.join(runs, 'alias'), os.path.join(runs, 'only-name'))
            os.rename(final, os.path.join(t, 'archive', 'real'))
            os.symlink(os.path.join(t, 'archive', 'real'), os.path.join(other, 'yy'))
            self.assertEqual(captures.run_id(os.path.join(other, 'yy'), [runs]), None)       # only-name points at the gone path
            os.remove(os.path.join(runs, 'only-name'))
            os.symlink(os.path.join(t, 'archive', 'real'), os.path.join(runs, 'only-name'))
            self.assertEqual(captures.run_id(os.path.join(other, 'yy'), [runs]), 'only-name')


if __name__ == '__main__':
    unittest.main()
