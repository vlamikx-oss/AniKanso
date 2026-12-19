# 0047. No ProGuard for the desktop release; packaging runs on the Gradle JDK

Status: accepted (2026-11-14), amended 2026-11-28 by spike S15, amended 2026-12-19 by ADR-0077 (below)

## Context
Compose shrinks desktop release builds with ProGuard by default. Its bundled ProGuard predates Kotlin 2.4, likely ignores the keep rules that libraries ship, and reads `jmods` from the JDK, which Temurin 25 doesn't include. The package tasks also ignore the Gradle toolchain and use the JDK that runs Gradle.

## Decision
ProGuard is disabled for the desktop release build type. CI runs Gradle on JDK 25 for packaging. Spike S15 confirms that packaging works on Temurin 25; if it doesn't, the desktop job runs on JetBrains Runtime 25. Compose Hot Reload stays bundled but optional, because it needs JetBrains Runtime.

## Consequences
A larger download, though the bundled Java runtime dominates the size. No JDK vendor is pinned, so ADR-0005 stands. Enabling ProGuard is an adaptation point: override the ProGuard version, write keep rules and package on a JDK that ships `jmods`.

## Amendment (2026-11-28): spike S15, and a JDK without `jpackage`
S15 passed: in `ubuntu:24.04`, with Temurin 25.0.5.1 running Gradle, `./gradlew :app:desktop:ciRelease` builds the `.deb`, `.rpm` and `.tar.gz`, and the bundled runtime is that JDK's. The desktop job stays on Temurin; JetBrains Runtime isn't needed.

Gradle may pick Android Studio's JetBrains Runtime 25 for its daemon (ADR-0005 pins no vendor), and that runtime has no `jpackage`. So the package tasks take the first of these that has `bin/jpackage` and is at least the bytecode target: the JDK that runs Gradle, then `JAVA_HOME` (`choosePackagingJdk` in `DesktopPackaging.kt`). With neither, the Compose plugin's `checkRuntime` fails and names the JDK it tried. CI is unaffected: its Gradle JDK comes first.

## Amendment (2026-12-19): ADR-0077, the AOT cache
- **AOT cache on.** The release build type turns on Compose Multiplatform's AOT cache (`AotMode.AotPrebuild`). It
  needs JDK 25, which S15 settled.
- **Training.** Packaging runs the packaged app once to train the cache; on CI that runs under xvfb.
- **A refused cache fails.** `ciDesktopSmoke` starts the app with `-XX:AOTMode=on`, so a cache the JVM refuses fails
  the smoke test.
- **Size.** The package grows by the cache.
- **ProGuard stays off.**
