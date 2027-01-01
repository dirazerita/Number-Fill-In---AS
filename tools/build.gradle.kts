import org.gradle.api.tasks.options.Option
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    implementation(project(":core:engine"))
}

/** gradlew :tools:generatePuzzles --count 240 --size all --level all --seed 2027 */
abstract class GeneratePuzzlesTask : JavaExec() {
    @get:Input
    @get:Option(option = "count", description = "Puzzles for each size and level")
    abstract val count: Property<String>

    @get:Input
    @get:Option(option = "size", description = "9, 11, 13, 15, 17, a comma separated list, or all")
    abstract val size: Property<String>

    @get:Input
    @get:Option(option = "level", description = "easy, medium, hard, expert, a comma separated list, or all")
    abstract val level: Property<String>

    @get:Input
    @get:Option(option = "seed", description = "Whole number. The same seed gives the same puzzles")
    abstract val seed: Property<String>

    @get:OutputFile
    abstract val pack: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    override fun exec() {
        args(
            "--count", count.get(), "--size", size.get(), "--level", level.get(), "--seed", seed.get(),
            "--out", pack.get().asFile.path, "--report", report.get().asFile.path,
        )
        super.exec()
    }
}

tasks.register<GeneratePuzzlesTask>("generatePuzzles") {
    group = "puzzles"
    description = "Writes a puzzle pack and a report to tools/build/puzzles"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "com.jodmdia.numberfillin.tools.GeneratePuzzlesKt"
    count.convention("240")
    size.convention("all")
    level.convention("all")
    seed.convention("2027")
    pack = layout.buildDirectory.file("puzzles/puzzles.bin")
    report = layout.buildDirectory.file("puzzles/report.md")
}
