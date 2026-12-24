"""geomlib.plancheck — the plan shape the geometry gate reads, checked BEFORE any probe runs.

Why: the gate indexes a plan (expectations.json) directly — EXP['lanes'], probe['cmd'], probe['keyCells'][key],
tally entries' 'keys', reverted decisions' 'lane' / 'unit'. A plan from another wave, a hand edit or a truncated file used
to end in a Python traceback with exit 1 — the gate's own "a gating key FAILed" code — sometimes after half the read-out
was printed. CONTRACT §2 reserves exit 1 for "a rule failed": a plan the gate cannot read is a missing input (exit 2).

Only shape is checked here (types and required keys); the rules (STALE, interpreter pin, keyCells, residual
declarations) stay in the gate, with their recorded refusal texts. No key wave 55 lacks is required. Stdlib only.
"""
import json


def load_plan(path):
    """(plan dict, None) or (None, why) — a directory, an unreadable file or non-JSON is a why, never a traceback."""
    try:
        with open(path, encoding='utf-8') as fh:
            plan = json.load(fh)
    except (OSError, UnicodeDecodeError) as e:
        return None, 'cannot be read (%s)' % e.__class__.__name__
    except ValueError as e:                    # json.JSONDecodeError is a ValueError
        return None, 'is not JSON (%s)' % e
    if not isinstance(plan, dict):
        return None, 'is not a JSON object'
    return plan, None


def _strs(v):
    return isinstance(v, list) and all(isinstance(x, str) for x in v)


def _str_map(v):
    return isinstance(v, dict) and all(isinstance(k, str) and isinstance(x, str) for k, x in v.items())


def problems(plan):
    """Every shape problem the gate would crash on, as strings (empty = readable)."""
    out = []
    if not isinstance(plan.get('interpreter'), str) or not plan['interpreter'].strip():
        out.append('no "interpreter" string (the pinned probe interpreter)')
    lanes = plan.get('lanes')
    if not isinstance(lanes, dict):
        return out + ['no "lanes" object']
    for lane_id, lane in lanes.items():
        if not isinstance(lane, dict):
            out.append('lanes.%s is not an object' % lane_id); continue
        probes = lane.get('geometryProbes', [])
        if not isinstance(probes, list):
            out.append('lanes.%s.geometryProbes is not a list' % lane_id); continue
        for i, pr in enumerate(probes):
            at = 'lanes.%s.geometryProbes[%d]' % (lane_id, i)
            if not isinstance(pr, dict):
                out.append('%s is not an object' % at); continue
            if not isinstance(pr.get('cmd'), str) or not any(t.endswith('.py') for t in pr['cmd'].split()):
                out.append('%s.cmd is not a command naming a .py probe' % at)
            if not _str_map(pr.get('expect')):
                out.append('%s.expect is not an object of strings' % at)
            for k in ('keyCells', 'gating', 'withdrawn', 'contains'):
                if k in pr and not _str_map(pr[k]):
                    out.append('%s.%s is not an object of strings' % (at, k))
            if 'report' in pr and not _strs(pr['report']):
                out.append('%s.report is not a list of strings' % at)
            req = pr.get('requires', {})
            if not (isinstance(req, dict) and all(v is None or _strs(v) for v in req.values())):
                out.append('%s.requires is not an object of unit lists' % at)
            cells = pr.get('keyCells') if _str_map(pr.get('keyCells')) else {}
            out += ['%s: keyCells[%r] = %r names no section ("<section>/<test> <platform>")' % (at, k, c)
                    for k, c in cells.items() if '/' not in c or not c.split('/')[0]]
    tally = plan.get('pictureCorrectTally') or {}
    if not isinstance(tally, dict):
        out.append('pictureCorrectTally is not an object')
    else:
        for part in ('full', 'part', 'paintOrderOnly'):
            entries = tally.get(part, [])
            if not isinstance(entries, list) or not all(isinstance(e, dict) and _strs(e.get('keys')) for e in entries):
                out.append('pictureCorrectTally.%s: every entry needs a "keys" list of strings' % part)
    pd = plan.get('probeDecisions') or {}
    rev = pd.get('reverted') or [] if isinstance(pd, dict) else None
    if not isinstance(rev, list) or not all(isinstance(d, dict) and isinstance(d.get('lane'), str) and isinstance(d.get('unit'), str) for d in rev):
        out.append('probeDecisions.reverted: every entry needs "lane" and "unit" strings')
    gg = plan.get('geometryGate')
    if gg is not None and not (isinstance(gg, dict) and isinstance(gg.get('residualSpecs', ''), str)):
        out.append('geometryGate.residualSpecs is not a path string')
    return out
