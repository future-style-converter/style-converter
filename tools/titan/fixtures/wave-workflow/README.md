# fixtures/wave-workflow

Inputs of `tools/titan/wave-workflow.test.mjs`. All tracked; no run dir needed.

| file | kind | what |
|---|---|---|
| `wave55.lanes.json` | synthetic (back-filled) | wave 55's per-wave data, lifted by hand from the literals of `tools/titan/results/wave55-plan/build-workflow.js` (blob 93dc00e5…); its lanes equal the keys of `wave55-plan/expectations.json` `lanes` (a test checks) |
| `wave55.build-workflow.gen.js.txt` | generated | `render.mjs --lanes wave55.lanes.json` output, stored `.txt` (code-like fixture); `--check` must pass against it. Regenerate only with a reviewed prompt change (last: the verify round, 2026-12-18 — rule (4) gained the optional `--residual-specs` clause, absent for wave 55; before that the skeptic round — command-shape flags and the lane-count noun joined the config; the wave-55 differential stayed byte-equal both times) |
| `stub-harness.mjs` | synthetic harness | evaluates a Workflow script under stubs of `agent` / `parallel` / `pipeline` / `phase` / `log` with deterministic agent replies and returns its meta, calls and result |
| `goldens.json` | pins | `runs: []`, `commits: []`; the frozen oracle's path, blob and sha256; the render pin's sha256 and size; the three differential argument sets and their expected agent-call counts |
