# Provenance: prop() / inherited() of tools/titan/results/wave55-plan/counter-suffix-rows.census.py
# (blob 45d5f3ff2ff6b3b973df9e360ff84ef37b50a464); last_data / kw mirror tools/titan/lanekit.mjs prop / kw.
"""lanekit.wire — reading declarations off a per-test IR component.

A component carries `properties`: a list of {"type": <IR type>, "data": ...} in
wire order. The runtimes fold them in that order, so the LAST declaration of a
type is the value applied (last_data). Some censuses deliberately read the
FIRST (first_data — the frozen counter-suffix-rows prop() did; its wave-54 record
holds no component where the two differ, so the synthetic differential in
lanekit.test.mjs pins it), so both exist and a caller names which one it means.
Stdlib only.
"""


def props_of(c):
    """A component's declarations, in wire order ([] when it has none)."""
    p = (c or {}).get('properties')
    return p if isinstance(p, list) else []


def first_data(c, t):
    """The data of the FIRST declaration of type t, or None."""
    for p in props_of(c):
        if p.get('type') == t:
            return p.get('data')
    return None


def last_data(c, t):
    """The data of the LAST declaration of type t (the value the runtime applies), or None."""
    for p in reversed(props_of(c)):
        if p.get('type') == t:
            return p.get('data')
    return None


def has(c, t):
    """True when the component declares type t at all."""
    return any(p.get('type') == t for p in props_of(c))


def kw(d):
    """ValueExtractors.extractKeyword: a primitive as a string, or an object's keyword / value; None otherwise."""
    if d is None:
        return None
    if isinstance(d, dict):
        v = d.get('keyword')
        return v if v is not None else d.get('value')
    if isinstance(d, bool):
        return 'true' if d else 'false'          # JS String(true): the wire's JSON booleans print lower-case
    return str(d)


def parent_of(c, byid):
    """The component's slot.parent component, or None."""
    return byid.get(((c or {}).get('slot') or {}).get('parent'))


def ancestors(c, byid):
    """The component itself, then each slot.parent up to a root; a cycle ends the walk instead of hanging it."""
    seen = set()
    while c is not None and id(c) not in seen:
        seen.add(id(c))
        yield c
        c = parent_of(c, byid)


def inherited(c, byid, t, read=first_data):
    """The nearest non-None read(c, t) along the slot.parent chain, own declaration first (an inherited
    property such as direction or list-style-type). `read` defaults to first_data, as the census it is
    lifted from read it."""
    for n in ancestors(c, byid):
        v = read(n, t)
        if v is not None:
            return v
    return None
