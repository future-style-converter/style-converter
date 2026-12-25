#!/usr/bin/env python3
"""census-renumber-check.py <base> <after> <now>

Reads one out-of-flow census three ways and says whether the corpus pin
(OutOfFlowContainingBlockTest.kt / OutOfFlowContainingBlockTests.swift) holds
on the documents of a newer gate run:

  <base>   the PRE-UNIT census, cut on the run the unit was built on
           (tools/titan/results/wave54-oof-layout/census-{compose,swift}.base.txt)
  <after>  the POST-UNIT census of that same run (…/census-{compose,swift}.after.txt)
  <now>    the census the test wrote on the corpus run of record
           (runtimes/compose/build/oof-census.now.txt, $TMPDIR/oof-census-swift.now.txt)

The CARRIERS are the documents where <base> != <after>: the unit's effect.
Every other document that differs between <base> and <now> is classified:

  renumbered   equal once id serials are dropped (`…__1__0-253` → `…__1__0`):
               a bake added a component to an earlier document of the section
  STRUCTURAL   still different without serials: a decision or a tree moved

The tests compare without serials (CorpusRun.withoutIdSerials — the same
regex as below), so the pin holds exactly when no line is STRUCTURAL and the
serial-free moved set is the carrier set. Exit 0 then, 1 otherwise, 2 on usage.
"""
import hashlib
import re
import sys

# An id's trailing serial where the id ends: before `,` or `]` (a Kotlin list) or `"` (a Swift array).
SERIAL = re.compile(r'-\d+(?=[,\]"])')


def strip(line):
    """The line without id serials — CorpusRun.withoutIdSerials."""
    return SERIAL.sub('', line)


def name(line):
    """The document a census line describes: token 1 (Compose) or token 2 after OOFCENSUS (Swift)."""
    tokens = line.split(' ')
    return tokens[1] if tokens[0] == 'OOFCENSUS' else tokens[0]


def read(path):
    """A census file's lines, without the trailing newline."""
    with open(path, encoding='utf-8') as f:
        return f.read().splitlines()


def main(argv):
    if len(argv) != 4:
        print(__doc__)
        return 2
    base, after, now = read(argv[1]), read(argv[2]), read(argv[3])
    print(f'base  {argv[1]}  {len(base)} lines')
    print(f'after {argv[2]}  {len(after)} lines')
    print(f'now   {argv[3]}  {len(now)} lines  sha1 {hashlib.sha1(open(argv[3], "rb").read()).hexdigest()[:12]}')
    if not (len(base) == len(after) == len(now)):
        print('REFUSED: the three files do not have the same number of lines')
        return 1
    # The three files list the same documents in the same order, or nothing below means anything.
    if [name(l) for l in base] != [name(l) for l in now] or [name(l) for l in base] != [name(l) for l in after]:
        print('REFUSED: the files do not list the same documents in the same order')
        return 1
    carriers = [name(base[i]) for i in range(len(base)) if base[i] != after[i]]
    renumbered, structural, carrier_same_as_after, carrier_renumbered, carrier_moved = [], [], [], [], []
    for i in range(len(base)):
        doc = name(base[i])
        if doc in carriers:
            # A carrier differs from the base by design; what matters is that it still reads as it did after the unit.
            if now[i] == after[i]:
                carrier_same_as_after.append(doc)
            elif strip(now[i]) == strip(after[i]):
                carrier_renumbered.append(doc)
            else:
                carrier_moved.append(doc)
        elif base[i] != now[i]:
            (renumbered if strip(base[i]) == strip(now[i]) else structural).append(doc)
    moved_without_serials = [name(base[i]) for i in range(len(base)) if strip(base[i]) != strip(now[i])]
    print(f'carriers (base != after): {len(carriers)}')
    for d in carriers:
        print(f'  {d}')
    print(f'carriers reading exactly as after the unit: {len(carrier_same_as_after)}; '
          f'equal without serials: {len(carrier_renumbered)}; MOVED: {len(carrier_moved)} {carrier_moved}')
    print(f'non-carrier documents that differ byte-wise from the base: {len(renumbered) + len(structural)}')
    print(f'  renumbered only (equal without id serials): {len(renumbered)}')
    for d in renumbered:
        print(f'    {d}')
    print(f'  STRUCTURAL (different without serials): {len(structural)} {structural}')
    ok = not structural and not carrier_moved and moved_without_serials == carriers
    print(f'moved set without serials == carriers: {moved_without_serials == carriers}')
    print('VERDICT: the serial-free pin HOLDS on these documents' if ok else 'VERDICT: the pin does NOT hold — read the STRUCTURAL / MOVED lines')
    return 0 if ok else 1


if __name__ == '__main__':
    sys.exit(main(sys.argv))
