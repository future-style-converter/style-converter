"""The probe line protocol (geomlib.protocol): how a key's line is found and judged. Stdlib only."""
import unittest

from geomlib.protocol import norm, script_of, find_line, verdict


class FindLine(unittest.TestCase):
    def test_offsets(self):
        # The key may start at token 0, 1 or 2 (a run-id prefix); token 3 is too far.
        lines = ['k web → OK', 'run k web → OK', 'a b k web → OK', 'a b c k web → OK']
        self.assertEqual(find_line(lines, 'k web'), lines[:3])

    def test_contiguous_tokens_only(self):
        # 'k' and 'web' must be adjacent tokens; a prefix of a longer token does not match.
        self.assertEqual(find_line(['k ios web → OK', 'kk web → OK'], 'k web'), [])

    def test_short_line(self):
        # A line shorter than the key names nothing.
        self.assertEqual(find_line(['k'], 'k web'), [])


class Verdict(unittest.TestCase):
    def test_last_hit_wins(self):
        # A probe that prints several lines per key is judged on the LAST one.
        self.assertEqual(verdict(['k web → WRONG', 'k web → OK'], '→ OK', ''), ('PASS', 'k web → OK'))
        self.assertEqual(verdict(['k web → OK', 'k web → WRONG'], '→ OK', ''), ('FAIL', 'k web → WRONG'))

    def test_missing_is_unmeasured(self):
        # Any naming line that says MISSING makes the key UNMEASURED, even if a later line passes.
        self.assertEqual(verdict(['k web MISSING', 'k web → OK'], '→ OK', '')[0], 'UNMEASURED')
        self.assertEqual(verdict([], '→ OK', ''), ('UNMEASURED', '(no line)'))

    def test_contains_and_padding(self):
        # The expected suffix is compared after whitespace normalisation; `contains` must also be in the line.
        self.assertEqual(verdict(['k web base b → OK'], '  →   OK ', 'base b')[0], 'PASS')
        self.assertEqual(verdict(['k web base c → OK'], '→ OK', 'base b')[0], 'FAIL')


class Helpers(unittest.TestCase):
    def test_norm_and_script_of(self):
        self.assertEqual(norm('  a \t b   c '), 'a b c')
        # The first *.py token, not the interpreter's path.
        self.assertEqual(script_of('/usr/bin/python3 -B tools/x/probe.geometry.py run other.py'), 'probe.geometry.py')


if __name__ == '__main__':
    unittest.main()
