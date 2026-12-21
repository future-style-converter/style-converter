# tools/titan/fixtures/geometry/wave55_residual_specs.py — wave 55's residual declarations, as a data module.
#
# Why: wave 55 kept its per-cell residual declarations inside the engine file
# (tools/titan/results/wave55-plan/residual-read.py lines 82-151, blob
# 5f37efd912b3ac8cc854c83ca22d4306b61509bd), so the next wave would have had to
# fork the engine to change them. The shared engine (tools/titan/geometry/geomlib)
# executes this file in its own namespace and reads SPECS and WINDOWS_ALSO.
# Everything below the marker line is lines 82-151 of that file VERBATIM (the
# geometry test pins it, and pins SPECS / WINDOWS_ALSO equal to the frozen
# module's). Pass it with: gate.py ... --residual-specs tools/titan/fixtures/geometry/wave55_residual_specs.py
# ---- verbatim from residual-read.py:82-151 below ----
# ── the per-cell declarations ─────────────────────────────────────────────────────────────────────────────────────────────
def _l1(y0):            # L1: the probe's lines (core, x < 140, gap 2) with the crop rows −3 … +3 its two-level XOR reads
    return {'zone': [('bands', 'core', (0, y0, 140, None), 3, 2)], 'ink': [], 'aa': 'neutral'}


def _l4(y0):            # L4: the probe's dark bands (sum < 300, gap 2) from y96 (011: y112), rows ±2 (face xor's own rows)
    return {'zone': [('bands', 'dark', (0, y0, None, 400), 2, 2)], 'ink': [], 'aa': 'neutral'}


_CLIP_PAL = ['white', 'green', 'pink', 'blue66', 'grey204', 'yellowFF']
SPECS = {}
for _t, _y in (('001', 100), ('003', 80), ('004', 80)):
    SPECS[f'css-text/hyphens/hyphenate-character-{_t}.html ios'] = _l1(_y)
for _m in ('htb', 'vlr', 'vrl'):
    SPECS[f'css-flexbox/abspos/abspos-autopos-{_m}-ltr.html android'] = {'zone': [('mask', ['green', 'red'], 0)], 'ink': ['green']}
for _s in ('', '-2', '-3', '-4'):
    SPECS[f'filter-effects/backdrop-filter-nested-border-radius-clip{_s}.html android'] = {
        'zone': [('mask', ['green', 'pink'], 0)], 'ink': ['green'], 'aa': 'box', 'palette': _CLIP_PAL, 'windows': []}
SPECS['selectors/dir-style-02a.html android'] = {           # the three moved rows' 20-px bands (the probe's row reads)
    'zone': [('rect', (0, 116, 390, 136)), ('rect', (0, 136, 390, 156)), ('rect', (0, 176, 390, 196))], 'ink': [], 'aa': 'ramp',
    'palette': ['lime', 'blueFF']}
SPECS['css-text/bidi/bidi-tab-001.html android'] = {
    'zone': [('mask', ['blue3'], 0)], 'ink': ['blue3', 'yellow3'], 'vacate': ['yellow3'], 'aa': 'segment',
    'palette': ['white', 'yellowFF', 'blueFF', 'black'], 'windows': []}
SPECS['css-anchor-position/anchor-position-multicol-nested-001.html android'] = {'zone': [('mask', ['green3'], 0)], 'ink': ['green3']}
for _d in ('rtl-001', 'rtl-002', 'vrl-rtl-001'):
    SPECS[f'css-writing-modes/dynamic-offset-{_d}.html android'] = {'zone': [('mask', ['magenta'], 0)], 'ink': ['magenta']}
for _t in ('005', '006', '014', '011'):
    for _p in ('ios', 'android'):
        SPECS[f'css-text-decor/text-decoration-inset-{_t}.html {_p}'] = _l4(112 if _t == '011' else 96)
SPECS['css-counter-styles/counter-suffix.html ios'] = {      # [H] rows 3-4 / [C] rows 5-6 marker zones, [T] row 9's digit window,
    # and (pre-landing regeneration, L5 fix-r1 R3) U3-ios's five other tabular run boxes — the periods of rows 9-12 (x130-135)
    # and row 10's '2' (x136-150): Inter's `tnum` is run-wide (wave55-counter-suffix-rows/fix-r1.u3-boxes.measure.out.txt)
    'zone': [('rect', (0, 64, 64, 112)), ('rect', (0, 112, 64, 160)), ('rect', (136, 208, 151, 232)),
             ('rect', (130, 208, 136, 304)), ('rect', (136, 232, 151, 256))], 'ink': [], 'aa': 'neutral',
    # stage 1 (D40, PLAN §10 item 12): windows recorded from the device capture — the periods' right AA fringe at x136, rows 11-12
    # (4 px: (136,272) (136,273) (136,296) (136,297)), 1 px right of the Catalyst-measured run boxes
    'windows': []}
SPECS['css-counter-styles/counter-suffix.html android'] = {'zone': [('rect', (0, 112, 64, 160))], 'ink': [], 'aa': 'neutral'}
for _p in ('ios', 'android'):                                # [I] 005's line windows
    SPECS[f'css-counter-styles/cjk-decimal/css3-counter-styles-005.html {_p}'] = {'zone': [('rect', (200, 95, 390, 152))], 'ink': [], 'aa': 'neutral'}
for _n, _f in (('css-flexbox/abspos/flex-abspos-staticpos-align-self-safe-001', 'yellow6'), ('css-flexbox/abspos/flex-abspos-staticpos-align-self-safe-002', 'yellow6'),
               ('css-grid/abspos/grid-abspos-staticpos-align-self-001', 'teal'), ('css-grid/abspos/grid-abspos-staticpos-justify-self-001', 'teal'),
               ('css-grid/abspos/grid-abspos-staticpos-align-self-vertWM-001', 'teal'), ('css-grid/abspos/grid-abspos-staticpos-align-self-rtl-001', 'teal')):
    SPECS[f'{_n}.html android'] = {'zone': [('mask', [_f], 0)], 'ink': [_f]}
SPECS['filter-effects/backdrop-filter-clip-rect.html android'] = {'zone': [('mask', ['red6'], 0)], 'ink': ['red6']}
for _n in ('css-flexbox/abspos/flex-abspos-staticpos-align-self-safe-001', 'css-flexbox/abspos/flex-abspos-staticpos-align-self-safe-002'):
    # stage 1 (D40, PLAN §10 item 12): the device pictures of U2's two [X] safe cells (the black border now at the box edge) are
    # decided right by the recorded look; their windows are recorded from the device capture (fix-r6.zones.py --also). Inside
    # Inside those 4×4 corner windows the black border's end meets the dotted magenta outline over the yellow fill — three-colour
    # blends no class rule names: they are read by identity to the decided device picture (read_arrays, stage 1)
    SPECS[f'{_n}.html android']['windows'] = []

# The recorded windows (fix-r6.zones.py → fix-r6.zones.out.txt: the clusters of each cell's fixed-picture diff the class zones
# leave out, bbox + 1 px; the record re-measures every fixed picture at 0 / 0 / 0 with them).
# WINDOWS_BEGIN
WINDOWS_ALSO = ['wave55-pre:css-text/bidi/bidi-tab-001.html android', 'wave55-pre:css-counter-styles/counter-suffix.html ios', 'wave55-pre:css-flexbox/abspos/flex-abspos-staticpos-align-self-safe-001.html android', 'wave55-pre:css-flexbox/abspos/flex-abspos-staticpos-align-self-safe-002.html android', 'wave55-pre:filter-effects/backdrop-filter-nested-border-radius-clip-3.html android']   # stage 1 (D40): '<run>:<cell>' device captures decided right by a recorded look, window sources beside the fixed pictures (fix-r6.zones.py --also … --write records them here; --check re-derives with them)
WINDOWS = {
    'css-counter-styles/counter-suffix.html ios': [(135, 271, 138, 275), (135, 295, 138, 299)],
    'css-flexbox/abspos/flex-abspos-staticpos-align-self-safe-001.html android': [(35, 190, 39, 194), (35, 266, 39, 270), (38, 89, 42, 93), (38, 165, 42, 169), (86, 241, 90, 245), (86, 317, 90, 321), (89, 38, 93, 42), (89, 114, 93, 118)],
    'css-flexbox/abspos/flex-abspos-staticpos-align-self-safe-002.html android': [(35, 43, 40, 47), (35, 233, 40, 237), (43, 111, 47, 116), (43, 316, 47, 321), (81, 88, 85, 91), (81, 187, 85, 192), (88, 157, 93, 161), (88, 271, 93, 275)],
    'css-text/bidi/bidi-tab-001.html android': [(26, 85, 41, 107), (26, 185, 41, 207), (26, 225, 41, 247), (112, 109, 125, 127), (125, 85, 138, 107), (125, 185, 138, 207), (125, 225, 138, 247), (209, 109, 221, 127)],
    'filter-effects/backdrop-filter-nested-border-radius-clip-2.html android': [(25, 25, 44, 44), (25, 108, 44, 127), (208, 108, 227, 127)],
    'filter-effects/backdrop-filter-nested-border-radius-clip-3.html android': [(15, 111, 61, 137), (24, 25, 37, 37), (211, 15, 237, 61), (211, 111, 237, 138)],
    'filter-effects/backdrop-filter-nested-border-radius-clip-4.html android': [(25, 26, 43, 51), (25, 96, 36, 107), (176, 96, 187, 107)],
    'filter-effects/backdrop-filter-nested-border-radius-clip.html android': [(25, 25, 47, 51), (25, 101, 51, 127), (201, 105, 227, 127)],
}
# WINDOWS_END
for _c, _w in WINDOWS.items():
    SPECS[_c]['windows'] = [tuple(b) for b in _w]
