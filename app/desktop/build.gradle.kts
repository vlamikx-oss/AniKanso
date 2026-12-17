// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.desktop.application")
}

dependencies {
    implementation(project(":app:shared"))
    implementation(project(":core:common"))

    // PROTOTYPE (wayfinder ticket 13, Design language): throwaway, lives only on `prototype/13-design-language`.
    implementation(project(":core:designsystem"))
    implementation(libs.compose.material3)
    implementation(libs.compose.foundation)
    implementation(libs.compose.components.resources)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor3)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.materialkolor.core)
    implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:${libs.versions.kotlinx.serialization.get()}")
    implementation(libs.kotlinx.coroutines.swing)
}

// PROTOTYPE: `./gradlew :app:desktop:runDesignPrototype` opens the design-language prototype window.
tasks.register<JavaExec>("runDesignPrototype") {
    group = "prototype"
    description = "Opens the throwaway design-language prototype (wayfinder ticket 13)."
    mainClass = "dev.vlamikx.anikanso.app.desktop.prototype.DesignPrototypeKt"
    classpath = sourceSets["main"].runtimeClasspath
    javaLauncher = javaToolchains.launcherFor { languageVersion = java.toolchain.languageVersion }
}

// PROTOTYPE: renders every variant and screen to PNG without a window.
tasks.register<JavaExec>("prototypeSnapshots") {
    group = "prototype"
    mainClass = "dev.vlamikx.anikanso.app.desktop.prototype.PrototypeSnapshotsKt"
    classpath = sourceSets["main"].runtimeClasspath
    javaLauncher = javaToolchains.launcherFor { languageVersion = java.toolchain.languageVersion }
    args(
        providers.gradleProperty("out").getOrElse(layout.buildDirectory.dir("prototype-snapshots").get().asFile.path),
        providers.gradleProperty("dark").getOrElse("false"),
        providers.gradleProperty("layout").getOrElse("Standard"),
        providers.gradleProperty("width").getOrElse("412"),
        providers.gradleProperty("screens").getOrElse("Home,Library,Discover,Details,Icon,Theme"),
        providers.gradleProperty("hero").getOrElse("0"),
        providers.gradleProperty("guest").getOrElse("false"),
        providers.gradleProperty("variants").getOrElse(""),
    )
}
