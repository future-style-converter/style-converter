# Provenance: cells_of() and the per-test IR loop of tools/titan/results/wave55-plan/counter-suffix-rows.census.py
# (blob 45d5f3ff2ff6b3b973df9e360ff84ef37b50a464); stem/key rules from tools/titan/lanekit.mjs.
"""lanekit.runs — which directory is run <id>, its per-test IR documents, and its scored cells.

The run lookup is gate_common's (the path itself, --runs-root, this tree's
tools/titan/runs, then $TITAN_RUNS_ROOT), so a lane script no longer derives it
from its own location. cells() is the scorer idiom of score-gate.mjs:
    scored  iff  ssim is a number (not a bool) and not scoreExcluded
    pass    iff  wptPass is True
It is a port, so lanekit.test.mjs pins it to score-gate's loadRun (through
`lanekit.mjs cells --json`) on one synthetic run that holds every edge case.
Stdlib only.
"""
import json
import os
import sys

# tools/titan holds gate_common.py; put it on the path once, from this file's own location.
_TITAN = os.path.dirname(os.path.dirname(os.path.realpath(__file__)))
if _TITAN not in sys.path:
    sys.path.insert(0, _TITAN)
import gate_common  # noqa: E402  (after the path insert on purpose)

# The browser-ref diff keys and the platform each scores (score-gate.mjs PLATFORM_KEYS), in print order.
PLATFORM_KEYS = (('web-ref', 'web'), ('ios-ref', 'ios'), ('android-ref', 'android'))
PLATFORMS = tuple(p for _, p in PLATFORM_KEYS)


def run_dir(id_or_path, runs_root=None):
    """A run id or path -> absolute run dir; raises gate_common.UsageError naming every root searched."""
    return gate_common.require_run(id_or_path, runs_root=runs_root)


def sections(rdir):
    """The section names of a run dir, sorted (the order every census prints in)."""
    return sorted(os.listdir(os.path.join(rdir, 'sections')))


def test_of_stem(sec, stem):
    """wpt__<sec>__a__b -> 'a/b' (the capture stem's test path)."""
    return '/'.join(stem[len('wpt__%s__' % sec):].split('__'))


def stem_of_key(sec, key):
    """The capture stem of a scorer key read under section `sec` (same rule as lanekit.mjs stemOfKey):
    drop a leading css/ and <sec>/, then a trailing alphabetic extension; / becomes __."""
    rest = key[4:] if key.startswith('css/') else key
    if rest.startswith(sec + '/'):
        rest = rest[len(sec) + 1:]
    dot = rest.rfind('.')
    ext = rest[dot + 1:] if dot >= 0 else ''
    if ext and all(('a' <= ch <= 'z') or ('A' <= ch <= 'Z') for ch in ext):
        rest = rest[:dot]
    return 'wpt__%s__%s' % (sec, '__'.join(rest.split('/')))


def iter_docs(rdir):
    """Every per-test IR document of a run dir as (sec, stem, doc), sections and files sorted."""
    for sec in sections(rdir):
        d = os.path.join(rdir, 'sections', sec, 'per-test-ir')
        if not os.path.isdir(d):
            continue
        for f in sorted(x for x in os.listdir(d) if x.endswith('.json')):
            with open(os.path.join(d, f), encoding='utf-8') as fh:
                try:
                    doc = json.load(fh)
                except ValueError as e:       # not JSON: name the document, so the one refusal line says which
                    raise ValueError('%s: %s' % (os.path.join(sec, 'per-test-ir', f), e))
            yield sec, f[:-len('.json')], doc


def count_docs(rdir):
    """How many per-test IR documents a run holds (without parsing them)."""
    n = 0
    for sec in sections(rdir):
        d = os.path.join(rdir, 'sections', sec, 'per-test-ir')
        if os.path.isdir(d):
            n += sum(1 for x in os.listdir(d) if x.endswith('.json'))
    return n


def js_truthy(v):
    """JavaScript truthiness, because score-gate tests `!x.scoreExcluded` in JS: only null, false, 0, NaN and ''
    are falsy there. An empty list or object is truthy in JS but falsy in Python, so `not v` would score a cell
    the scorer of record excludes."""
    if v is None or v is False:
        return False
    if isinstance(v, (int, float)) and not isinstance(v, bool):
        return v == v and v != 0              # NaN (v != v) and 0 are falsy
    if isinstance(v, str):
        return v != ''
    return True


def is_scored(x):
    """score-gate isScored: a numeric ssim (a JSON true/false is not one) on a cell not scoreExcluded (JS truthiness)."""
    if not isinstance(x, dict):
        return False
    s = x.get('ssim')
    return isinstance(s, (int, float)) and not isinstance(s, bool) and not js_truthy(x.get('scoreExcluded'))


def cells(rdir, keep='first'):
    """{stem: {platform: (ssim, pass)}} over every section manifest of a run dir (a section with no manifest has no
    cells). ssim is kept as parsed (an int stays an int), so a census prints it exactly as the manifest spelled it.
    When two keys of one section map to one stem (a.html and a.htm), keep='first' keeps the first in manifest order
    (as lanekit.mjs loadCells does); keep='last' keeps the last (what a census that assigned per key printed, e.g.
    the frozen counter-suffix-rows cells_of)."""
    if keep not in ('first', 'last'):
        raise ValueError("keep must be 'first' or 'last', got %r" % (keep,))
    out = {}
    for sec in sections(rdir):
        mp = os.path.join(rdir, 'sections', sec, 'manifest.json')
        if not os.path.exists(mp):
            continue
        with open(mp, encoding='utf-8') as fh:
            m = json.load(fh)
        for key, r in ((m.get('wpt') or {}).get('results') or {}).items():
            diffs = ((r or {}).get('browserRef') or {}).get('diffs') or {}
            for dkey, plat in PLATFORM_KEYS:
                x = diffs.get(dkey)
                if not is_scored(x):
                    continue
                row = out.setdefault(stem_of_key(sec, key), {})
                if keep == 'last' or plat not in row:
                    row[plat] = (x['ssim'], x.get('wptPass') is True)
    return out


def cell_text(cell):
    """(ssim, pass) -> 'P 0.9873' / 'f 0.41', the spelling every census prints."""
    return '%s %s' % ('P' if cell[1] else 'f', cell[0])
