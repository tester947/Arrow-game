import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

val levelsDir = rootProject.layout.projectDirectory.dir("app/src/main/assets/levels")

// Regenerates the verified level catalogue that ships in the app.
tasks.register<JavaExec>("generateLevels") {
    group = "arrow escape"
    description = "Generates, solves and replays every campaign level and writes app/src/main/assets/levels."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.arrowescape.engine.tools.GenerateLevelsKt")
    val count = providers.gradleProperty("levelCount").orElse("1000")
    args(levelsDir.asFile.path, count.get())
}

tasks.test {
    // LevelIntegrityTest loads, solves and replays the full shipped catalogue.
    systemProperty("levels.dir", levelsDir.asFile.path)
    inputs.dir(levelsDir).withPathSensitivity(PathSensitivity.RELATIVE).optional()
    maxHeapSize = "2g"
    testLogging { events("failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}
