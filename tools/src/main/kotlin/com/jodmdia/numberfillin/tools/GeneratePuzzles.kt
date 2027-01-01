package com.jodmdia.numberfillin.tools

import com.jodmdia.numberfillin.engine.Grade
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.LogicSolver
import com.jodmdia.numberfillin.engine.Puzzle
import com.jodmdia.numberfillin.engine.PuzzleGenerator
import com.jodmdia.numberfillin.engine.PuzzlePack
import com.jodmdia.numberfillin.engine.SeededRandom
import com.jodmdia.numberfillin.engine.Solver
import com.jodmdia.numberfillin.engine.Technique
import java.io.File
import kotlin.system.exitProcess

/**
 * Writes the puzzle pack and a report.
 *
 * --count puzzles per size and level, --size and --level a list or "all", --seed any whole number,
 * --out the pack file, --report the Markdown report.
 */
fun main(args: Array<String>) {
    val options = args.toList().chunked(2).associate { it[0].removePrefix("--") to it.getOrElse(1) { "" } }
    val count = options["count"]?.toIntOrNull() ?: fail("--count needs a number")
    val seed = options["seed"]?.toLongOrNull() ?: fail("--seed needs a number")
    val out = File(options["out"] ?: fail("--out is missing"))
    val report = File(options["report"] ?: fail("--report is missing"))
    val sizes = options["size"].list().map { it.toIntOrNull() ?: fail("Unknown size $it") }
        .ifEmpty { PuzzleGenerator.SIZES.toList() }
    val levels = options["level"].list().map { name ->
        Level.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: fail("Unknown level $name")
    }.ifEmpty { Level.entries }
    if (count !in 1..65_535) fail("--count must be between 1 and 65535")
    sizes.forEach { if (it !in PuzzleGenerator.SIZES) fail("Unknown size $it") }

    val packs = LinkedHashMap<PuzzlePack.Key, List<Puzzle>>()
    for (size in sizes) for (level in levels) {
        packs[PuzzlePack.Key(size, level)] = List(count) { i ->
            val puzzle = PuzzleGenerator.generate(size, level, SeededRandom.seedFor("pack-$seed-$size-${level.code}-${i + 1}"))
            check(Solver.hasExactlyOneSolution(puzzle)) { "Puzzle ${i + 1} of $size $level does not have exactly one solution" }
            puzzle
        }
    }
    val bytes = PuzzlePack.write(packs)
    out.absoluteFile.parentFile.mkdirs()
    out.writeBytes(bytes)
    report.absoluteFile.parentFile.mkdirs()
    report.writeText(reportText(packs, bytes.size, count, seed))
    println("Wrote ${packs.values.sumOf { it.size }} puzzles, ${bytes.size} bytes, to $out")
}

private fun String?.list(): List<String> =
    if (this == null || this == "all") emptyList() else split(',').map { it.trim() }.filter { it.isNotEmpty() }

private fun fail(message: String): Nothing {
    System.err.println(message)
    exitProcess(2)
}

private fun reportText(packs: Map<PuzzlePack.Key, List<Puzzle>>, bytes: Int, count: Int, seed: Long): String = buildString {
    appendLine("# Puzzle report")
    appendLine()
    appendLine("Made by `:tools:generatePuzzles --count $count --seed $seed`. ${packs.values.sumOf { it.size }} puzzles, $bytes bytes.")
    appendLine("Each puzzle was solved by the exact solver and has exactly one solution.")
    appendLine()
    appendLine("- Compared at once: how many open numbers of two crossing slots a person has to compare in the hardest step. 0 means never.")
    appendLine("- Comparisons: crossings that ruled numbers out. Look-ahead: trials that ended in a dead end.")
    appendLine("- Ranges are lowest, median and highest.")
    appendLine()
    appendLine("| Size | Level | Puzzles | Numbers | Compared at once | Comparisons | Look-aheads | Score | With starters | Two-digit slots |")
    appendLine("| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |")
    val perLevel = LinkedHashMap<Level, MutableList<Grade>>()
    for ((key, puzzles) in packs) {
        val grades = puzzles.map { LogicSolver(it).grade() }
        perLevel.getOrPut(key.level) { ArrayList() } += grades
        append("| ${key.size}x${key.size} | ${key.level.label} | ${puzzles.size} ")
        append("| ${range(puzzles.map { it.numbers.count })} | ${range(grades.map { it.widest })} ")
        append("| ${range(grades.map { it.comparisons })} | ${range(grades.map { it.lookAheads })} | ${range(grades.map { it.score })} ")
        append("| ${puzzles.count { it.starters.isNotEmpty() }} ")
        appendLine("| ${puzzles.maxOf { p -> p.pattern.slots.count { it.length == 2 } * 100 / p.pattern.slots.size }}% at most |")
    }
    appendLine()
    appendLine("| Level | Puzzles | Compared at once | Comparisons | Needs look-ahead | Hardest step |")
    appendLine("| --- | --- | --- | --- | --- | --- |")
    for ((level, grades) in perLevel) {
        val hardest = Technique.entries.mapNotNull { t ->
            grades.count { it.hardest == t }.takeIf { it > 0 }?.let { "${t.name.lowercase().replace('_', ' ')} ($it)" }
        }
        appendLine(
            "| ${level.label} | ${grades.size} | ${range(grades.map { it.widest })} | ${range(grades.map { it.comparisons })} " +
                "| ${grades.count { it.lookAheads > 0 }} | ${hardest.joinToString()} |",
        )
    }
}

private val Level.label: String get() = name.lowercase().replaceFirstChar { it.uppercase() }

private fun range(values: List<Int>): String {
    val sorted = values.sorted()
    return "${sorted.first()} / ${sorted[sorted.size / 2]} / ${sorted.last()}"
}
