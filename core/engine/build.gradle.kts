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
    testImplementation(libs.junit)
}

tasks.test {
    maxHeapSize = "2g"
    // The shipped asset is checked puzzle by puzzle, so a changed asset must rerun the tests.
    val pack = rootProject.layout.projectDirectory.file("core/data/src/main/assets/puzzles.bin")
    inputs.files(pack).withPropertyName("puzzlePack").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("puzzle.pack", "../data/src/main/assets/puzzles.bin")
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStandardStreams = true
    }
}
