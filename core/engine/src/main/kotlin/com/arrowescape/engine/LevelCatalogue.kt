package com.arrowescape.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ManifestEntry(val id: Int, val file: String, val verified: Boolean)

@Serializable
data class LevelManifest(
    val catalogueVersion: Int,
    val totalLevels: Int,
    val generatorVersion: Int,
    val levels: List<ManifestEntry>,
)

/**
 * Loads the verified level catalogue. [readText] resolves a path relative to the
 * levels folder ("manifest.json", "beginner/level_0001.json"), so the same code works
 * with Android assets and with plain files in JVM tests.
 */
class LevelCatalogue(private val readText: (String) -> String) {
    val manifest: LevelManifest by lazy { json.decodeFromString(readText(MANIFEST)) }

    private val entries: Map<Int, ManifestEntry> by lazy { manifest.levels.associateBy { it.id } }

    val levelCount: Int get() = manifest.levels.size

    fun load(levelId: Int): Puzzle {
        val entry = entries[levelId] ?: throw NoSuchElementException("Level $levelId is not in the manifest")
        return decodePuzzle(readText(entry.file))
    }

    fun loadAll(): List<Puzzle> = manifest.levels.map { decodePuzzle(readText(it.file)) }

    companion object {
        const val MANIFEST = "manifest.json"
        const val CATALOGUE_VERSION = 1

        val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = false
            encodeDefaults = true
        }

        fun decodePuzzle(text: String): Puzzle = json.decodeFromString(text)
        /** Readable but compact: header fields on their own lines, one arrow per line. */
        fun encodePuzzle(p: Puzzle): String = buildString {
            append("{\n")
            append("  \"id\": ${p.id},\n")
            append("  \"generatorVersion\": ${p.generatorVersion},\n")
            append("  \"boardSize\": ${p.boardSize},\n")
            append("  \"difficulty\": ${json.encodeToString(p.difficulty)},\n")
            append("  \"seed\": ${p.seed},\n")
            append("  \"arrows\": [\n")
            p.arrows.forEachIndexed { i, a ->
                append("    ").append(json.encodeToString(a))
                append(if (i < p.arrows.lastIndex) ",\n" else "\n")
            }
            append("  ]\n}")
        }
        fun encodeManifest(m: LevelManifest): String = buildString {
            append("{\n")
            append("  \"catalogueVersion\": ${m.catalogueVersion},\n")
            append("  \"totalLevels\": ${m.totalLevels},\n")
            append("  \"generatorVersion\": ${m.generatorVersion},\n")
            append("  \"levels\": [\n")
            m.levels.forEachIndexed { i, e ->
                append("    ").append(json.encodeToString(e))
                append(if (i < m.levels.lastIndex) ",\n" else "\n")
            }
            append("  ]\n}")
        }
    }
}
