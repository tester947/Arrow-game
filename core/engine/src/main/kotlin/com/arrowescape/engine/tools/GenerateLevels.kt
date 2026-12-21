package com.arrowescape.engine.tools

import com.arrowescape.engine.Campaign
import com.arrowescape.engine.LevelCatalogue
import com.arrowescape.engine.LevelManifest
import com.arrowescape.engine.ManifestEntry
import com.arrowescape.engine.PuzzleGenerator
import com.arrowescape.engine.PuzzleSolver
import com.arrowescape.engine.PuzzleVerifier
import java.io.File
import kotlin.system.exitProcess

/**
 * Offline catalogue generator. Usage (via Gradle):
 *   ./gradlew :core:engine:generateLevels [-PlevelCount=1000]
 *
 * Writes app/src/main/assets/levels/{manifest.json,<difficulty>/level_NNNN.json}.
 * Every level is solved and replayed before it is written; `verified: true` in the
 * manifest only records that this tool checked it. CI re-checks every level anyway.
 */
fun main(args: Array<String>) {
    val outDir = File(args.getOrNull(0) ?: "app/src/main/assets/levels")
    val count = args.getOrNull(1)?.toInt() ?: Campaign.totalLevels
    require(count <= Campaign.totalLevels) { "Campaign layout defines ${Campaign.totalLevels} levels; extend Campaign.sections first." }

    val generator = PuzzleGenerator()
    outDir.deleteRecursively()
    val entries = ArrayList<ManifestEntry>(count)
    val started = System.currentTimeMillis()
    for (id in 1..count) {
        val puzzle = generator.generate(
            id = id,
            difficulty = Campaign.sectionFor(id).difficulty,
            seed = Campaign.seedFor(id),
            config = Campaign.configFor(id),
        )
        val solution = PuzzleSolver().solve(puzzle)
        if (!PuzzleVerifier.isStructurallyValid(puzzle) || solution == null || !PuzzleVerifier.replay(puzzle, solution)) {
            System.err.println("Level $id failed verification")
            exitProcess(1)
        }
        val rel = Campaign.fileFor(id)
        File(outDir, rel).apply { parentFile.mkdirs() }.writeText(LevelCatalogue.encodePuzzle(puzzle) + "\n")
        entries += ManifestEntry(id, rel, verified = true)
        if (id % 100 == 0) println("generated $id/$count")
    }
    val manifest = LevelManifest(
        catalogueVersion = LevelCatalogue.CATALOGUE_VERSION,
        totalLevels = count,
        generatorVersion = PuzzleGenerator.GENERATOR_VERSION,
        levels = entries,
    )
    File(outDir, LevelCatalogue.MANIFEST).writeText(LevelCatalogue.encodeManifest(manifest) + "\n")
    println("Wrote $count verified levels to ${outDir.path} in ${System.currentTimeMillis() - started} ms")
}
