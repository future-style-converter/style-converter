"""Print every unittest case id under tools/titan/lanekit/tests, one per line, sorted.

lanekit.test.mjs keeps its case list as a literal (the "# tests" count must not
depend on the machine) and checks it against this discovery when an interpreter
is present. A module that fails to import prints as an error case id, so the
comparison fails loudly instead of silently shrinking.
"""
import os
import sys
import unittest

TITAN = os.path.dirname(os.path.dirname(os.path.dirname(os.path.realpath(__file__))))
sys.path.insert(0, TITAN)


def ids(suite):
    for t in suite:
        if isinstance(t, unittest.TestSuite):
            yield from ids(t)
        else:
            yield t.id()


if __name__ == '__main__':
    suite = unittest.defaultTestLoader.discover(os.path.join(TITAN, 'lanekit', 'tests'), pattern='test_*.py', top_level_dir=TITAN)
    print('\n'.join(sorted(ids(suite))))
