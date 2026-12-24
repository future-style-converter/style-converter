"""geomlib.plancheck — every shape problem the gate refuses before any probe runs is named, and a readable plan has none.

One row per refusal branch of problems() and load_plan(): each row fails when its branch is removed or loosened; the
accepted plans fail when a check is made stricter than the gate needs. Stdlib only (runs on CI)."""
import copy
import json
import os
import tempfile
import unittest

from geomlib.plancheck import load_plan, problems

PROBE = {'cmd': 'py -B probes/a.geometry.py <run> <base>', 'expect': {'A1 web': '→ GEOMETRY OK'},
         'keyCells': {'A1 web': 'css-a/a1.html web'}, 'gating': {'A1 web': 'U1'}, 'withdrawn': {}, 'contains': {},
         'report': ['A1 web'], 'requires': {'A1 web': ['U1'], 'A2 web': None}}
PLAN = {'interpreter': 'py -B', 'lanes': {'L1-a': {'geometryProbes': [PROBE]}, 'L2-empty': {}},
        'pictureCorrectTally': {'full': [{'keys': ['a.geometry.py A1 web']}], 'part': []},
        'probeDecisions': {'reverted': [{'lane': 'L1-a', 'unit': 'U9'}]}, 'geometryGate': {'residualSpecs': 'specs/s.py'}}


def edited(path, value):
    """A copy of PLAN with the dotted `path` set to `value` (a list index is a digit); None deletes the key."""
    plan = copy.deepcopy(PLAN)
    *head, last = path.split('.')
    node = plan
    for k in head:
        node = node[int(k)] if k.isdigit() else node[k]
    if value is None:
        del node[last]
    else:
        node[last] = value
    return plan


P = 'lanes.L1-a.geometryProbes.0'


class Shapes(unittest.TestCase):
    def test_every_problem_is_named(self):
        refused = [
            ('interpreter', None, 'no "interpreter" string'),
            ('interpreter', '  ', 'no "interpreter" string'),
            ('interpreter', 5, 'no "interpreter" string'),
            ('lanes', ['L1-a'], 'no "lanes" object'),
            ('lanes.L2-empty', [], 'lanes.L2-empty is not an object'),
            ('lanes.L2-empty', {'geometryProbes': {}}, 'lanes.L2-empty.geometryProbes is not a list'),
            ('lanes.L2-empty', {'geometryProbes': ['x']}, 'lanes.L2-empty.geometryProbes[0] is not an object'),
            (P + '.cmd', None, '.cmd is not a command naming a .py probe'),
            (P + '.cmd', 'py -B probes/a.sh <run>', '.cmd is not a command naming a .py probe'),
            (P + '.expect', ['A1 web'], '.expect is not an object of strings'),
            (P + '.expect', {'A1 web': 1}, '.expect is not an object of strings'),
            (P + '.keyCells', {'A1 web': None}, '.keyCells is not an object of strings'),
            (P + '.gating', ['A1 web'], '.gating is not an object of strings'),
            (P + '.withdrawn', {'A1 web': 3}, '.withdrawn is not an object of strings'),
            (P + '.contains', 'vs', '.contains is not an object of strings'),
            (P + '.report', 'A1 web', '.report is not a list of strings'),
            (P + '.report', [1], '.report is not a list of strings'),
            (P + '.requires', [], '.requires is not an object of unit lists'),
            (P + '.requires', {'A1 web': 'U1'}, '.requires is not an object of unit lists'),
            (P + '.keyCells', {'A1 web': 'a1.html web'}, "keyCells['A1 web'] = 'a1.html web' names no section"),
            (P + '.keyCells', {'A1 web': '/a1.html web'}, "keyCells['A1 web'] = '/a1.html web' names no section"),
            ('pictureCorrectTally', ['x'], 'pictureCorrectTally is not an object'),
            ('pictureCorrectTally.part', {}, 'pictureCorrectTally.part: every entry needs a "keys" list'),
            ('pictureCorrectTally.full', [{'keys': 'a A1 web'}], 'pictureCorrectTally.full: every entry needs a "keys" list'),
            ('pictureCorrectTally.paintOrderOnly', ['k'], 'pictureCorrectTally.paintOrderOnly: every entry needs a "keys" list'),
            ('probeDecisions', ['x'], 'probeDecisions.reverted: every entry'),
            ('probeDecisions.reverted', {'lane': 'L1-a'}, 'probeDecisions.reverted: every entry'),
            ('probeDecisions.reverted', [{'lane': 'L1-a', 'unit': 9}], 'probeDecisions.reverted: every entry'),
            ('probeDecisions.reverted', [{'unit': 'U9'}], 'probeDecisions.reverted: every entry'),
            ('geometryGate', 'specs/s.py', 'geometryGate.residualSpecs is not a path string'),
            ('geometryGate', {'residualSpecs': 5}, 'geometryGate.residualSpecs is not a path string'),
        ]
        for path, value, why in refused:
            out = problems(edited(path, value))
            self.assertTrue(any(why in p for p in out), (path, value, why, out))
        accepted = [PLAN, edited('pictureCorrectTally', None), edited('probeDecisions', None), edited('geometryGate', None),
                    edited('geometryGate', {}), edited('probeDecisions', {}), edited(P + '.requires', None),
                    edited(P + '.report', None), edited('lanes.L2-empty', {'geometryProbes': []})]
        for plan in accepted:
            self.assertEqual(problems(plan), [], plan)

    def test_load_plan_names_why_a_file_is_not_a_plan(self):
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, 'p.json')
            for text, why in (('[]', 'is not a JSON object'), ('{"lanes": ', 'is not JSON'), (b'\xff\xfe{', 'cannot be read')):
                with open(f, 'wb') as fh:
                    fh.write(text if isinstance(text, bytes) else text.encode())
                self.assertEqual(load_plan(f)[0], None)
                self.assertTrue(load_plan(f)[1].startswith(why), (text, load_plan(f)))
            self.assertTrue(load_plan(d)[1].startswith('cannot be read'))
            with open(f, 'w', encoding='utf-8') as fh:
                json.dump(PLAN, fh)
            self.assertEqual(load_plan(f), (PLAN, None))


if __name__ == '__main__':
    unittest.main()
