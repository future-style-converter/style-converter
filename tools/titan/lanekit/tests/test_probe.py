"""lanekit.probe: the verdict line spelling the geometry gate reads, and the self-check exit code. Stdlib only."""
import io
import unittest

from lanekit.probe import Probe


class Lines(unittest.TestCase):
    def test_spelling(self):
        out = io.StringIO()
        p = Probe(out=out)
        self.assertTrue(p.emit('[K] k', 'web', 'ink 3', None))
        self.assertFalse(p.emit('[K] k', 'android', 'ink 0', ['no ink', 'moved']))
        p.missing('[K] k', 'ios', '/x.png')
        self.assertEqual(out.getvalue().splitlines(), [
            '[K] k web      ink 3 → GEOMETRY OK',
            '[K] k android  ink 0 → GEOMETRY WRONG (no ink; moved)',
            '[K] k ios      MISSING /x.png',
        ])
        self.assertEqual(p.exit_code(), 0, 'a platform row that is WRONG is a verdict, not a self-check failure')


class SelfCheck(unittest.TestCase):
    def test_ref_row(self):
        p = Probe(out=io.StringIO())
        p.emit('k', 'ref', 'x', None)
        self.assertEqual(p.exit_code(), 0)
        p.emit('k', 'ref', 'x', 'off')
        self.assertEqual(p.exit_code(), 1)

    def test_labels_and_override(self):
        p = Probe(selfcheck_labels=('web',), out=io.StringIO())
        p.emit('k', 'ref', 'x', 'off')                            # not a self-check label here
        self.assertEqual(p.exit_code(), 0)
        p.emit('k', 'ios', 'x', 'off', selfcheck=True)            # explicit per-line self-check
        self.assertEqual(p.exit_code(), 1)
        q = Probe(out=io.StringIO())
        q.emit('k', 'ref', 'x', 'off', selfcheck=False)           # explicit opt-out wins over the label
        self.assertEqual(q.exit_code(), 0)

    def test_empty_why_is_ok(self):
        out = io.StringIO()
        p = Probe(out=out)
        self.assertTrue(p.emit('k', 'ref', 'x', ''))
        self.assertTrue(p.emit('k', 'ref', 'x', []))
        self.assertEqual(out.getvalue().splitlines(), ['k ref      x → GEOMETRY OK'] * 2, "'' and [] are no reason: OK")
        self.assertEqual(p.exit_code(), 0)


if __name__ == '__main__':
    unittest.main()
