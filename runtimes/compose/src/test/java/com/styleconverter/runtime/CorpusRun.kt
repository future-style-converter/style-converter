package com.styleconverter.runtime

import java.io.File

/**
 * The gate run the local-only corpus tests read — the Compose reader of
 * `tools/titan/corpus-run-of-record.txt`.
 *
 * WHY (wave 56): four census tests in this suite walk every per-test IR
 * document of a gate run under `tools/titan/runs/<id>/` (gitignored). Each
 * named a run id of its own (wave52-ship, wave53-final, wave54-final), and
 * each `assumeTrue`-skipped when that run was absent — right on CI, where no
 * run exists. On 2026-11-17 a disk cleanup pruned the runs to "current +
 * previous gate" and two of the four went quiet with nothing to say why
 * (`tools/titan/results/wave56-gate/_note.md`). The run id is now ONE tracked
 * fact; `tools/titan/corpus-run.test.mjs` fails when a test names a run of its
 * own, and when the named run is missing from a machine that carries others.
 *
 * Twins: `tools/titan/corpus-run.mjs` (tooling), `CorpusRun.swift` (SwiftUI).
 */
object CorpusRun {
    /** The pointer, relative to the repo root. */
    private const val POINTER = "tools/titan/corpus-run-of-record.txt"

    /**
     * The repo root: the nearest ancestor of the JVM's working directory that
     * holds the pointer. Gradle runs unit tests from the module directory
     * (runtimes/compose), so the walk is two hops; null only outside a checkout.
     */
    val repoRoot: File? by lazy {
        // Start at the working directory and climb until the pointer is found.
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, POINTER).isFile) dir = dir.parentFile
        dir
    }

    /** A gate run id, `wave<N>-<suffix>`: the shape corpus-run.mjs `RUN_ID_PATTERN` accepts. */
    private val RUN_ID = Regex("wave\\d+-[a-z0-9][a-z0-9-]*")

    /**
     * The run id in pointer text: the first line that is neither blank nor a
     * `#` comment. Throws when there is none or it is not a run id (the rule of
     * corpus-run.mjs `parseCorpusRunPointer`): a typo would otherwise name a
     * directory that does not exist, and every census would skip as "absent".
     */
    fun parse(text: String): String {
        // Trim each line; take the first that carries text and is not a comment.
        val line = text.lines().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
            ?: error("$POINTER names no run id")
        // The whole line must have the shape, not merely contain it.
        check(RUN_ID.matches(line)) { "$POINTER: \"$line\" is not a run id (wave<N>-<suffix>)" }
        return line
    }

    /**
     * The run of record. A missing or malformed pointer throws here, so a test
     * that asks for the run FAILS instead of skipping (a lazy that threw
     * throws again for the next test).
     */
    val id: String by lazy {
        // No root means no pointer file anywhere above the working directory.
        parse(File(repoRoot ?: error("$POINTER not found above the working directory"), POINTER).readText())
    }

    /**
     * `tools/titan/runs/<id>/sections`, or null when the run is not on this
     * machine — the one condition a corpus test may skip on.
     */
    val sections: File? by lazy {
        // Build the path from the root and the id; keep it only if it exists.
        // `id` is read first: it throws on a bad pointer, so null means only "run not here".
        val run = id
        File(repoRoot, "tools/titan/runs/$run/sections").takeIf { it.isDirectory }
    }

    /** An id's trailing serial where the id ends: before `,` or `]` (a Kotlin list) or `"` (a Swift array). */
    private val ID_SERIAL = Regex("-\\d+(?=[,\\]\"])")

    /**
     * A census line without its id SERIALS. A wire id is `<path>-<serial>`
     * (`…__1__0-253`): the path names the component in its tree; the serial is
     * a per-section counter, so a bake that adds a component to one document
     * shifts it for every later document of that section. It is never a
     * decision. A document NAME's own `-003.json` is left alone (no `,]"` after it).
     */
    fun withoutIdSerials(line: String): String = ID_SERIAL.replace(line, "")

    /** The skip reason every corpus test prints, naming the run it wanted. */
    val absentReason: String get() = "corpus run of record ($id) not present"

    /**
     * Every per-test IR document of the run, unsorted (each census sorts by
     * its own base file's order). Empty when the run is absent.
     */
    fun documents(): List<File> =
        // One per-test-ir directory per section; only the .json documents.
        sections?.listFiles().orEmpty()
            .flatMap { File(it, "per-test-ir").listFiles().orEmpty().toList() }
            .filter { it.name.endsWith(".json") }
}
