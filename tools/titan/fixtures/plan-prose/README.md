# fixtures/plan-prose

Inputs of `tools/titan/plan-prose.test.mjs` (tools `plan/plan-prose.py`, `plan/json-intended-diff.py`).
The wave-55 goldens read their inputs in place from the tracked `tools/titan/results/wave55-plan/`.

| file | kind | what |
|---|---|---|
| `goldens.json` | data | `runs` (none), `commits` (the four wave-55 commits the history goldens replay), the blob shas of the frozen sources, and the three diff-record rows (inputs, label, flags, exit). |
| `wave55.prose.json` | verbatim (lifted) | wave 55's per-wave values for `plan-prose.py --prose`: run of record, cells file name, open-run column label, default A/B "against", readerChanges heading, probe note keys, and the landing rules C10 / NB-ios < U3-ios / C7 — lifted from `wave55-plan/plan-prose.py` (blob 999b19fe) lines 83, 110, 291, 306, 340, 443-452, 483-491. |
| `wave55.regen.intended.json` | verbatim (evaluated) | the INTENDED allowlist of `wave55-plan/regen.expectations-diff.py` (blob 03137f7f) lines 11-40, its f-strings evaluated, key order kept: the `--intended` file for that record's format. |
| `wave55.check.expected.txt` | record | stdout of `plan-prose.py --check --wave 55 --prose fixtures/plan-prose/wave55.prose.json` (HOLDS; same counts as the frozen copy's own --check). |
| `synthetic/` | synthetic | a wave-97 plan that does not exist (run of record `wave96-final`): `expectations.json` with a `planProse` key (hand-written, in the shapes plan-build writes: `probeRun.notProbed` a list, `pictureCorrectTally.paintOrderOnlyRule` present), a cells snapshot, a landing manifest, a report and a skeleton `PLAN.md` whose 21 gen blocks say `TO BE RENDERED`. Drives the forward-use tests. |
| `plan-keys.json` | generated | every key `plan-prose.py` reads, per input (`plan`, `landingManifest`, `cellsSnapshot`): `required`, JSON `type`, `default` for an optional key, and the gen `blocks` / `--check` rules that read it. Written by `plan_keys_doc()` (`python3 -B -c 'import runpy, json, sys; g = runpy.run_path(sys.argv[1]); sys.stdout.write(json.dumps(g["plan_keys_doc"](), indent=1, ensure_ascii=False) + "\n")' tools/titan/plan/plan-prose.py > tools/titan/fixtures/plan-prose/plan-keys.json`); a test pins the bytes. plan-build reads it to know what to emit. |
| `synthetic/landing.tables` | synthetic | land-units tables for the wave-97 plan (the forward-use review's F2 tables): no `deliveryContract` in `[MANIFEST]`, seam file `kt` only. |
| `synthetic/landing-manifest.land-units.json` | generated | `land-units.sh --tables synthetic/landing.tables --manifest <tmp> --emit-manifest` (run 2026-12-20 with cwd = a `git init` scratch repo), verbatim: `"deliveryContract": null`, `seamFiles` = `{kt}`. |

## Prose data keys (`--prose FILE` or the plan's optional `planProse` key; not both)

| key | default (derived from the plan, never a wave literal) |
|---|---|
| `runOfRecord` | the plan's `readAgainst` when the key is absent (refused when neither exists; a given value of the wrong type is refused, never replaced) |
| `cellsFile` | `cells-<runOfRecord>.json` (also the default `--cells`, beside the plan); the snapshot's own `run` must equal `runOfRecord` (exit 2 otherwise) |
| `openRunLabel` | `<plan base> (= <runOfRecord>)` |
| `armAgainst` | none: an A/B arm without `against` shows `—` |
| `readerChangesLabel` | `the gate readers this wave changed` |
| `probeNoteKeys` | `on<RunOfRecord in CamelCase>`, `teeth` |
| `landingRules` | `[]`; each entry `{before, after, why}` with sides `L<n>:<unit>` or `L<n>:*` |

Refused with exit 2 in every mode (never a silent HOLDS): an unknown key (`about` is allowed for provenance), a
value of the wrong JSON type (every key but `probeNoteKeys` and `landingRules` is a string, `probeNoteKeys` a list of
strings, `landingRules` a list; `runOfRecord` is checked also when it falls back to `readAgainst`), an entry without exactly string `before` / `after` / `why`, a side outside the
grammar, a lane the plan lacks, or a unit that is neither a revert nor a contingency unit of that lane. Lane ids must be
`L<n>-<name>` with distinct `L<n>`.

## Plan keys (round 4)

A REQUIRED key missing (or any key of the wrong JSON type) is refused once, every offender listed in one line (exit 2).
An OPTIONAL key absent or `null` renders neutrally: `not recorded` for text, nothing for a list or an object. The full
list is `plan-keys.json`; the required set is what `plan/plan-build.py` already emits.
