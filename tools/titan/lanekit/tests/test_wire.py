"""lanekit.wire: first vs last declaration, keywords, the parent chain. Stdlib only."""
import unittest

from lanekit import wire

C = {'id': 'c', 'properties': [{'type': 'Width', 'data': 1}, {'type': 'Width', 'data': 2}, {'type': 'Height', 'data': None}]}


class Declarations(unittest.TestCase):
    def test_first_and_last(self):
        self.assertEqual(wire.first_data(C, 'Width'), 1)
        self.assertEqual(wire.last_data(C, 'Width'), 2)
        self.assertIsNone(wire.first_data(C, 'Color'))
        self.assertIsNone(wire.last_data({'id': 'x'}, 'Width'), 'no properties at all reads None')

    def test_has(self):
        self.assertTrue(wire.has(C, 'Height'), 'a declaration with null data is still declared')
        self.assertFalse(wire.has(C, 'Color'))

    def test_kw(self):
        self.assertIsNone(wire.kw(None))
        self.assertEqual(wire.kw({'keyword': 'auto', 'value': 'x'}), 'auto')
        self.assertEqual(wire.kw({'value': 'x'}), 'x')
        self.assertEqual(wire.kw('RTL'), 'RTL')
        self.assertEqual(wire.kw(True), 'true')


class Chain(unittest.TestCase):
    def setUp(self):
        self.root = {'id': 'r', 'properties': [{'type': 'Direction', 'data': 'RTL'}, {'type': 'Direction', 'data': 'LTR'}]}
        self.mid = {'id': 'm', 'slot': {'parent': 'r'}, 'properties': []}
        self.leaf = {'id': 'l', 'slot': {'parent': 'm'}, 'properties': [{'type': 'Color', 'data': 'red'}]}
        self.byid = {c['id']: c for c in (self.root, self.mid, self.leaf)}

    def test_inherited(self):
        # nearest declaration up the chain; first_data by default (RTL), last_data on request (LTR).
        self.assertEqual(wire.inherited(self.leaf, self.byid, 'Direction'), 'RTL')
        self.assertEqual(wire.inherited(self.leaf, self.byid, 'Direction', read=wire.last_data), 'LTR')
        self.assertEqual(wire.inherited(self.leaf, self.byid, 'Color'), 'red', 'own declaration first')
        self.assertIsNone(wire.inherited(self.leaf, self.byid, 'Width'))

    def test_ancestors_and_cycle(self):
        self.assertEqual([c['id'] for c in wire.ancestors(self.leaf, self.byid)], ['l', 'm', 'r'])
        self.assertIs(wire.parent_of(self.leaf, self.byid), self.mid)
        self.root['slot'] = {'parent': 'l'}                       # a cycle must end the walk, not hang it
        self.assertEqual([c['id'] for c in wire.ancestors(self.leaf, self.byid)], ['l', 'm', 'r'])


if __name__ == '__main__':
    unittest.main()
