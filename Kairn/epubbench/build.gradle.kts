/*
 * Host-JVM harness for Kairn's EPUB path (Kairn/epubbench).
 *
 * Not shipped: no Android plugin, no APK, no assets. It exists so fast-anything can profile the app's
 * own pure functions on a desktop JVM, and so a Rust port can be proven against real calls.
 */
plugins {
    // No version: the build's own Kotlin plugin (2.1.0, via the app module) is already on the classpath.
    id("org.jetbrains.kotlin.jvm")
    application
}

/**
 * The shipped, Android-free sources, copied in unchanged by [syncShipped]: the harness must run the
 * app's code, not a second copy of it. The copy lands under src/main/kotlin because that is where a
 * Kotlin/JVM profiler reads a project's sources; it is generated, so it is gitignored, and the task
 * keeps it byte-identical to what the app compiles.
 */
val syncShipped by tasks.registering(Sync::class) {
    // A profiler that instruments the shipped function in place would have its patch overwritten here
    // (and its enable block too), so the copy is left alone for a build that says it is profiled.
    onlyIf { !providers.gradleProperty("faProfiled").isPresent }
    from("../app/src/main/java/app/kairn/data") {
        include("Words.kt", "EpubMeta.kt", "SearchScan.kt")
    }
    into(layout.projectDirectory.dir("src/main/kotlin/shipped"))
}
tasks.named("compileKotlin") { dependsOn(syncShipped) }

dependencies {
    // The same org.json the unit tests use; on Android it is part of the platform.
    implementation("org.json:json:20260814")
}

java {
    toolchain { languageVersion = JavaLanguageVersion.of(21) }
}

application {
    mainClass = "app.kairn.bench.MainKt"
}
