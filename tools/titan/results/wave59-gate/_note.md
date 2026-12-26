# Wave 59 device runs

## No opening run

`wave58-final` measured the code of da9ea7f3 and, for css-contain, a8848b0e. Between a8848b0e and dev 334b8dd7, where this wave
starts, `git diff --stat a8848b0e 334b8dd7` lists only docs (`CLAUDE.md`, `README.md`, `docs/STATUS.md`, `docs/BACKLOG.md`), gate
records and the ledger dates, the run pointer, the picker's tried list, tests (three Compose files, one Swift file, three tool
tests) and two tool scripts:

- `tools/titan/dropped-properties.mjs` only reads a finished run;
- `tools/titan/phrase-styles.mjs`, a helper of the extractor, repeats one removal until nothing changes. On all 47235 WPT pages
  the second pass removes nothing, so no document changes.

The browser (installed 2026-11-05), Xcode 27.2 (2026-10-23) and the libraries (lock file of 2026-12-24) are the ones of that run. So
`wave58-final` is the base of every comparison.
