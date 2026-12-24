"""Print every unittest case id under tools/titan/geometry/tests, one per line, sorted.

geometry.test.mjs keeps its case list as a literal (the "# tests" count must not depend on the machine) and checks it
against this discovery when an interpreter with PIL + numpy is present. A module that cannot be imported (no numpy)
prints as an error line, so the comparison fails loudly instead of silently shrinking.
"""
import os
import sys
import unittest

GEOM = os.path.dirname(os.path.dirname(os.path.realpath(__file__)))
sys.path.insert(0, GEOM)


def ids(suite):
    for t in suite:
        if isinstance(t, unittest.TestSuite):
            yield from ids(t)
        else:
            yield t.id()


if __name__ == '__main__':
    suite = unittest.defaultTestLoader.discover(os.path.join(GEOM, 'tests'), pattern='test_*.py', top_level_dir=GEOM)
    print('\n'.join(sorted(ids(suite))))
