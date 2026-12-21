# wave-workflow — one generator for a wave's BUILD fan-out

Each wave used to hand-copy the previous `tools/titan/results/wave<NN>-plan/build-workflow.js`
(builder → adversarial skeptic → fix → re-verify per lane, run through the
Claude Code Workflow tool) and swap the literals in its prompt text. The copies
drifted (the wave-54 S1 prompt still said "wave 53" and "the five lanes").
This folder holds that script ONCE:

| file | what |
|---|---|
| `prompts.mjs` | the rule text and role prompts of the `own-worktree-v1` profile (the wave-55 lane model) as pure functions of a context `X`, plus the LANE / SKEPTIC schemas and the meta |
| `render.mjs` | the generator + CLI: lanes.json → one self-contained Workflow script |
| `lanes.schema.json` | what a wave's lanes.json holds |

Why a generator: a Workflow script cannot import modules or read files, and its
`meta` must be a pure literal. `render.mjs` therefore writes the meta, the
lanes config (JSON) and the prompt functions (via `Function.prototype.toString`)
into one file.

## Use

```
node tools/titan/wave-workflow/render.mjs --lanes <lanes.json> \
     [--exp <expectations.json> | --wave <NN>] [--out <file> | --check <file>]
```

- no `--out` / `--check`: the script on stdout; `--out`: written there;
  `--check`: re-render and byte-compare (exit 1 on drift).
- `--exp` / `--wave`: refuse (exit 2) unless the plan's `lanes` keys are
  exactly the lanes file's `<id>-<name>`, in order, and its `wave` matches.
- Exit 2 also for an empty or repeated flag value, an unreadable `--check`
  file and an unwritable `--out` path (1 is reserved for `--check` drift).
- The lanes file is validated strictly (`lanes.schema.json` and `render.mjs`
  agree; a test runs both on the same samples): unknown keys are refused,
  `wave` is 10..9999, runs are run ids (never paths), every string is one
  non-blank line, `windows` / `seamFiles` are non-empty, and every path is
  relative and in its one normal spelling (no `./`, `//`, `.` or `..`
  segment, no trailing `/`): the spelling decides the command shape below.
- Reader command shapes follow the paths: a `cellsTool` / `geometryGate`
  under `tools/titan/results/` is a frozen per-wave copy and keeps the wave-55
  commands; a shared tool gets the shared shape
  (`<python> -B <gate.py> <run> --exp <expectations> --base <run> --lanes <id> --self-test`,
  `node <cells.mjs> lookup '<terms>' <run>`). Tests run both shared commands.
  A lane whose plan entry has no `geometryProbes` owes no geometry self-test:
  its prompt drops that clause (render with `--exp` / `--wave` so the
  renderer can read the plan).
  Each reader is classified by its own path; a copy of a shared tool placed
  under `tools/titan/results/` counts as frozen (wave-55 shape) — keep shared
  tools outside `results/`.
- The shared gate refuses every gating key that has no residual declaration.
  A forward wave either carries `geometryGate.residualSpecs` in its plan or
  sets the optional lanes key `paths.residualSpecs` (rendered as
  `--residual-specs <tree>/<path>`; refused next to a frozen gate, which takes
  no such flag).
- `--check` compares the whole script, including the header line that names
  the lanes file by basename: re-render from a file with the SAME basename,
  or a renamed lanes file reads as drift.
- Then `Workflow({ scriptPath: <out>, args: { tree, head, sp, done?, only?, model? } })`
  — the same runtime args waves 53–55 took. `done` drops a lane, `only`
  keeps the listed ids (exact match), `model` defaults to `opus`.

Write the generated script into the wave's plan dir as `build-workflow.js` (or
`build-workflow.gen.js`) and commit it: it is the record a resume
(`resumeFromRunId`) targets. Promote between waves, not mid-wave: Workflow
resume keys on prompt prefixes.

## Proof

`tools/titan/wave-workflow.test.mjs` runs the frozen wave-55 script and the
render of `tools/titan/fixtures/wave-workflow/wave55.lanes.json` under one
stub of the Workflow globals for three argument sets and requires byte-equal
meta, calls and return value (DIFFERENTIAL). See
`tools/titan/results/shared-toolkit/wave-workflow/_note.md`.

## Not in v1

The plan and S1 stages, the wave-52 v2 `dependsOn` / audit-done options, and
the wave-53/54 shared-tree (mkdir-lock) profile. Known prompt defects of the
wave-55 text are kept for byte identity (rule (1) "never checkout" vs rule (5)
`git checkout -- .`); see the lane note's FOLLOW-UPS.
