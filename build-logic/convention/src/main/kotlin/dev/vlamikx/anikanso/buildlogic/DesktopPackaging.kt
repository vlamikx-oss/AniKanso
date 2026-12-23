// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.bundling.Compression
import org.gradle.api.tasks.bundling.Tar
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.compose.desktop.DesktopExtension
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractCreateDistributableTask
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask
import java.io.File

/** Where `ciRelease` puts the desktop files of a GitHub Release, relative to the root project. CI uploads them all. */
internal const val DESKTOP_RELEASE_FILES_DIR = "build/release/desktop"

/** `checkRelease`, which `registerCiRelease` gives the Android app. The desktop release waits for it too. */
private const val RELEASE_CHECK_TASK = ":app:android:checkRelease"

private const val CI_DESKTOP_SMOKE = "ciDesktopSmoke"

/** The app's name: the launcher entry's, the app folder's and its start script's in `bin/`. */
private const val DESKTOP_APP_NAME = "AniKanso"

/** The name of the `.deb` and `.rpm` package, which `apt` and `dnf` install and remove. */
private const val LINUX_PACKAGE_NAME = "anikanso"

/** The launcher icon of the packages, made from the window's, `anikanso.svg` in the resources. */
private const val ICON_FILE = "packaging/anikanso.png"

/** The one-line description of the store listing, which the packages reuse. */
private const val DESCRIPTION_FILE = "fastlane/metadata/android/en-US/short_description.txt"

/**
 * The Java modules the bundled runtime holds besides the Compose plugin's defaults, as
 * `./gradlew :app:desktop:suggestRuntimeModules` lists them for the app's classpath. A missing one shows only in the
 * packaged app, which is what `ciDesktopSmoke` catches (ADR-0049). Run the suggestion again after adding a library.
 */
private val RUNTIME_MODULES = listOf("java.instrument", "java.management", "jdk.security.auth", "jdk.unsupported")

/**
 * Packages the desktop app for Linux x64 (ADR-0045): `.deb` and `.rpm` through the Compose plugin's `jpackage` tasks,
 * and a `.tar.gz` of the app folder (`packageReleaseTarGz`). All three take their version from [versionName]. The
 * metadata names no person and no address. ProGuard is off (ADR-0047). The package tasks don't use the toolchain but
 * the JDK [choosePackagingJdk] picks.
 */
internal fun Project.configureDesktopPackaging(desktop: DesktopExtension, versionName: String) {
    val packageDescription = providers.fileContents(isolated.rootProject.projectDirectory.file(DESCRIPTION_FILE))
        .asText.get().trim()
    val gradleJdk = File(System.getProperty("java.home"))
    val javaHome = providers.environmentVariable("JAVA_HOME").filter(String::isNotBlank).map(::File).orNull
    val packagingJdk = choosePackagingJdk(listOfNotNull(gradleJdk, javaHome), jvmTargetVersion.toInt())
    desktop.application {
        // Without one, the package tasks stop at `checkRuntime`, which names the JDK that lacks `jpackage`.
        if (packagingJdk != null) this.javaHome = packagingJdk.absolutePath
        nativeDistributions {
            targetFormats(TargetFormat.Deb, TargetFormat.Rpm)
            packageName = DESKTOP_APP_NAME
            packageVersion = versionName
            description = packageDescription
            // jpackage writes "Unknown" without it. The name of the app, not of a person or company.
            vendor = DESKTOP_APP_NAME
            modules(*RUNTIME_MODULES.toTypedArray())
            linux {
                packageName = LINUX_PACKAGE_NAME
                iconFile.set(layout.projectDirectory.file(ICON_FILE))
                // The launcher entry, a `.desktop` file, in the menu's Utility group.
                shortcut = true
                menuGroup = "Utility"
                appCategory = "utils"
                // The project's license (ADR-0001). Relicensing the project changes it here too.
                rpmLicenseType = "GPL-3.0-or-later"
                // jpackage writes `Maintainer: <vendor> <this>`, where Debian expects an address. The app's name stands
                // in for it, so the package names no person and no address.
                debMaintainer = DESKTOP_APP_NAME
            }
        }
        buildTypes.release.proguard { isEnabled.set(false) }
    }

    // The Compose plugin registers its package tasks once the build script has run.
    afterEvaluate { registerDesktopReleaseTasks(versionName) }
}

private fun Project.registerDesktopReleaseTasks(versionName: String) {
    val appFolder =
        tasks.named<AbstractCreateDistributableTask>("createReleaseDistributable").flatMap { it.destinationDir }
    val baseName = "$APPLICATION_ID-$versionName-linux-x64"
    val tarGz = tasks.register<Tar>("packageReleaseTarGz") {
        group = "compose desktop"
        description = "Packs the release app folder as a .tar.gz, for distributions that take neither .deb nor .rpm."
        from(appFolder)
        compression = Compression.GZIP
        archiveFileName.set("$baseName.tar.gz")
        destinationDirectory.set(layout.buildDirectory.dir("compose/binaries/main-release/tar"))
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
        // Gradle writes every file as rw-r--r--. The start script and the runtime's own programs must stay executable.
        eachFile {
            if (file.canExecute()) permissions { unix("rwxr-xr-x") }
        }
    }
    val collect = tasks.register<Sync>("collectDesktopReleaseFiles") {
        group = "build"
        description = "Copies the .deb, .rpm and .tar.gz into $DESKTOP_RELEASE_FILES_DIR."
        into(isolated.rootProject.projectDirectory.dir(DESKTOP_RELEASE_FILES_DIR))
        from(packageOutput("packageReleaseDeb")) {
            include("*.deb")
            rename { "$baseName.deb" }
        }
        from(packageOutput("packageReleaseRpm")) {
            include("*.rpm")
            rename { "$baseName.rpm" }
        }
        from(tarGz)
    }

    tasks.register(CI_ASSEMBLE) {
        group = "build"
        description = "Builds the desktop release app folder, as CI does on every pull request."
        dependsOn("createReleaseDistributable")
    }
    tasks.register(CI_RELEASE) {
        group = "build"
        description = "Checks the release, builds the desktop .deb, .rpm and .tar.gz, and starts the packaged app."
        // The one check of the version, the tag and the sample switch, which `:app:android` owns (checkRelease).
        dependsOn(RELEASE_CHECK_TASK, LIVE_SCHEMA_CHECK_TASK, collect, CI_DESKTOP_SMOKE)
    }
    if (runsTask(CI_RELEASE)) {
        // A failed check stops the release before anything is packaged, as on Android.
        tasks.named { it.startsWith("packageRelease") || it == "createReleaseDistributable" }.configureEach {
            mustRunAfter(RELEASE_CHECK_TASK, LIVE_SCHEMA_CHECK_TASK)
        }
    }
    registerCiDesktopSmoke(appFolder)
}

private fun Project.packageOutput(task: String): Provider<Directory> =
    tasks.named<AbstractJPackageTask>(task).flatMap { it.destinationDir }

/**
 * Registers `ciDesktopSmoke`, which starts the packaged release app on a virtual display through
 * `scripts/ci/desktop-smoke.sh`. The app must draw Home and exit with code 0 (ADR-0049, spike S14), and then do so again
 * after loading a Chart from AniList (ADR-0077). While AniList isn't answering, that second start is skipped, unless
 * [skipLiveChecksOnOutage] is off.
 */
private fun Project.registerCiDesktopSmoke(appFolder: Provider<Directory>) {
    val workDir = layout.buildDirectory.dir("smoke")
    tasks.register<Exec>(CI_DESKTOP_SMOKE) {
        group = "verification"
        description = "Starts the packaged desktop app on a virtual display: it must draw Home and load a Chart."
        executable = isolated.rootProject.projectDirectory.file("scripts/ci/desktop-smoke.sh").asFile.absolutePath
        environment("SKIP_ON_OUTAGE", skipLiveChecksOnOutage)
        environment("OFFLINE_SAMPLE", offlineSample)
        inputs.dir(appFolder).withPropertyName("appFolder")
        argumentProviders += CommandLineArgumentProvider {
            listOf(appFolder.get().dir(DESKTOP_APP_NAME), workDir.get()).map { it.asFile.absolutePath }
        }
        // It starts the app: its result depends on the display and the machine, which Gradle can't compare.
        outputs.upToDateWhen { false }
    }
}

/**
 * The JDK the package tasks run `jlink` and `jpackage` from, and whose runtime the packages bundle: the first of
 * [candidates] that has `bin/jpackage` and is at least [minimumVersion]. The JDK that runs Gradle comes first
 * (ADR-0047); Android Studio's JetBrains Runtime, which Gradle may pick for its daemon, has no `jpackage`, so
 * `JAVA_HOME` follows.
 */
internal fun choosePackagingJdk(candidates: List<File>, minimumVersion: Int): File? = candidates.firstOrNull { home ->
    File(home, "bin/jpackage").isFile && (javaFeatureVersion(home) ?: 0) >= minimumVersion
}

/** The feature version, such as 25, that a JDK's `release` file names in `JAVA_VERSION`. */
private fun javaFeatureVersion(home: File): Int? {
    val release = File(home, "release").takeIf(File::isFile) ?: return null
    return release.readLines()
        .firstNotNullOfOrNull { line -> line.removePrefix("JAVA_VERSION=").takeIf { it != line } }
        ?.trim('"')
        ?.substringBefore('.')
        ?.toIntOrNull()
}
