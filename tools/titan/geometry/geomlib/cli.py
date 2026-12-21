"""geomlib.cli — the one top-level catch-all of the geometry CLIs (gate.py, residual_cli.py).

Why: exit 1 is the gate's own verdict (a gating key FAILed, a probe's
self-check failed; for residual_cli a cell is not OK). Anything that stops a
tool from judging — an error nobody planned for: a library missing mid
read-out, a declaration of a shape no check foresaw — must not end in a
traceback with exit 1, where a reader takes it for a verdict. So every CLI
runs its main() through run(): planned exits (sys.exit, the refusals) pass
through with their codes; any other Exception prints ONE line on stderr and
returns 2. TITAN_DEBUG=1 adds the stack. This replaces a guard per input shape.

The line is the Python twin of gate-common.mjs unfinishedLine(). Stdlib only.
"""
import os
import sys
import traceback


def unfinished_line(e):
    """The one line an unplanned error is reported with: its class and the first line of its message."""
    return 'REFUSED — could not finish: %s: %s (exit 2; TITAN_DEBUG=1 prints the stack)' % (
        e.__class__.__name__, str(e).split('\n')[0])


def run(main, *args):
    """main(*args)'s return value; an Exception (not SystemExit / KeyboardInterrupt, which are planned) becomes exit 2."""
    try:
        return main(*args)
    except Exception as e:
        sys.stdout.flush()                    # what the read-out printed so far stays above the one line
        print(unfinished_line(e), file=sys.stderr)
        if os.environ.get('TITAN_DEBUG'):
            traceback.print_exc()
        return 2
