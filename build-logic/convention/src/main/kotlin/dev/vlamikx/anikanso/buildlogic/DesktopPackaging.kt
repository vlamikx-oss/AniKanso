// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Action
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.file.Directory
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.bundling.Compression
import org.gradle.api.tasks.bundling.Tar
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.gradle.process.CommandLineArgumentProvider
import org.gradle.work.DisableCachingByDefault
import org.jetbrains.compose.desktop.DesktopExtension
import org.jetbrains.compose.desktop.application.dsl.AotMode
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractCreateAotArchiveTask
import org.jetbrains.compose.desktop.application.tasks.AbstractCreateDistributableTask
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask
import java.io.File
import java.time.Duration

/** Where `ciRelease` puts the desktop files of a GitHub Release, relative to the root project. CI uploads them all. */
internal const val DESKTOP_RELEASE_FILES_DIR = "build/release/desktop"

/** `checkRelease`, which `registerCiRelease` gives the Android app. The desktop release waits for it too. */
private const val RELEASE_CHECK_TASK = ":app:android:checkRelease"

private const val CI_DESKTOP_SMOKE = "ciDesktopSmoke"

/** How long the training run of the AOT cache may take before packaging fails, instead of waiting for a stuck app. */
private val TRAINING_TIMEOUT = Duration.ofMinutes(5)

/**
 * The timestamp of every file in the packages, in seconds since 1970: 2020-01-01, UTC. Any past time will do. The JVM
 * refuses the AOT cache when the timestamp of a JAR isn't the one it had in the training run (ADR-0077).
 */
private const val PACKAGE_TIMESTAMP = 1_577_836_800L

/** The app's name: the launcher entry's, the app folder's and its start script's in `bin/`. */
private const val DESKTOP_APP_NAME = "AniKanso"

/** Where the Compose plugin builds the app folder of the release, in the build folder. It holds nothing else. */
private const val APP_FOLDER_DIR = "compose/binaries/main-release/app"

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
 *
 * All three hold an AOT cache, which packaging trains by starting the packaged app once, on a display (ADR-0077).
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
        buildTypes.release.aot { mode = AotMode.AotPrebuild }
    }
    tasks.withType<AbstractCreateAotArchiveTask>().configureEach {
        timeout.set(TRAINING_TIMEOUT)
        // The cache remembers the timestamps, so they are set before the app starts. Actions added later run first.
        doFirst(SetPackageTimestamps(layout.buildDirectory.dir(APP_FOLDER_DIR)))
        doFirst(StopWithoutDisplay)
    }

    // The Compose plugin registers its package tasks once the build script has run.
    afterEvaluate {
        keepTimestampsInPackages(packagingJdk ?: gradleJdk)
        registerDesktopReleaseTasks(versionName)
    }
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
        // The JVM refuses the AOT cache when a JAR has another timestamp than it had in the training run.
        isPreserveFileTimestamps = true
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

    val packagesCheck = registerCheckDesktopPackages(collect)

    tasks.register(CI_ASSEMBLE) {
        group = "build"
        description = "Builds the desktop release app folder, as CI does on every pull request."
        dependsOn("createReleaseDistributable")
    }
    tasks.register(CI_RELEASE) {
        group = "build"
        description = "Checks the release, builds the desktop .deb, .rpm and .tar.gz, and starts the app from each."
        // The one check of the version, the tag and the sample switch, which `:app:android` owns (checkRelease).
        dependsOn(RELEASE_CHECK_TASK, LIVE_SCHEMA_CHECK_TASK, collect, CI_DESKTOP_SMOKE, packagesCheck)
    }
    if (runsTask(CI_RELEASE)) {
        // A failed check stops the release before anything is packaged, as on Android.
        tasks.withType<AbstractJPackageTask>().configureEach {
            mustRunAfter(RELEASE_CHECK_TASK, LIVE_SCHEMA_CHECK_TASK)
        }
    }
    registerCiDesktopSmoke(appFolder)
}

private fun Project.packageOutput(task: String): Provider<Directory> =
    tasks.named<AbstractJPackageTask>(task).flatMap { it.destinationDir }

/**
 * Registers `ciDesktopSmoke`, which starts the packaged release app on a virtual display through
 * `scripts/ci/desktop-smoke.sh`. The app must draw Home and exit with code 0 (ADR-0049, spike S14) five times, and then
 * once more after loading a Chart from AniList (ADR-0077). While AniList isn't answering, that last start is skipped,
 * unless [skipLiveChecksOnOutage] is off. A release fails when Home takes too long to draw; a pull request only says
 * how long it took.
 */
private fun Project.registerCiDesktopSmoke(appFolder: Provider<Directory>) {
    val workDir = layout.buildDirectory.dir("smoke")
    tasks.register<Exec>(CI_DESKTOP_SMOKE) {
        group = "verification"
        description = "Times the packaged desktop app on a virtual display: it must draw Home and load a Chart."
        executable = isolated.rootProject.projectDirectory.file("scripts/ci/desktop-smoke.sh").asFile.absolutePath
        environment("SKIP_ON_OUTAGE", skipLiveChecksOnOutage)
        environment("OFFLINE_SAMPLE", offlineSample)
        environment("FAIL_OVER_BUDGET", runsTask(CI_RELEASE))
        // It times the app, so nothing else that the same build does may run beside it.
        mustRunAfter(
            ":app:android:$CI_ASSEMBLE",
            ":app:android:$CI_RELEASE",
            "collectDesktopReleaseFiles",
        )
        inputs.dir(appFolder).withPropertyName("appFolder")
        argumentProviders += CommandLineArgumentProvider {
            listOf(appFolder.get().dir(DESKTOP_APP_NAME), workDir.get()).map { it.asFile.absolutePath }
        }
        // It starts the app: its result depends on the display and the machine, which Gradle can't compare.
        outputs.upToDateWhen { false }
    }
}

/**
 * Registers `checkDesktopPackages`, which starts the app once from each of the release's packages, unpacked, through
 * `scripts/ci/desktop-packages.sh`: the JVM must accept the AOT cache there too (ADR-0077).
 */
private fun Project.registerCheckDesktopPackages(packages: TaskProvider<Sync>): TaskProvider<Exec> {
    val workDir = layout.buildDirectory.dir("smoke/packages")
    val packagesDir = isolated.rootProject.projectDirectory.dir(DESKTOP_RELEASE_FILES_DIR)
    return tasks.register<Exec>("checkDesktopPackages") {
        group = "verification"
        description = "Starts the desktop app once from the .deb, the .rpm and the .tar.gz, unpacked."
        executable = isolated.rootProject.projectDirectory.file("scripts/ci/desktop-packages.sh").asFile.absolutePath
        args(packagesDir.asFile.absolutePath, workDir.get().asFile.absolutePath)
        inputs.files(packages).withPropertyName("packages")
        // Not while the smoke test times the app.
        mustRunAfter(CI_DESKTOP_SMOKE)
        // Its result depends on the display and the machine, which Gradle can't compare.
        outputs.upToDateWhen { false }
    }
}

/**
 * Gives the files in the `.deb` and the `.rpm` the timestamps they have in the app folder, [PACKAGE_TIMESTAMP].
 *
 * jpackage copies the app folder, and its copies are as old as the build. `dpkg-deb` and `rpmbuild`, which it runs, can
 * set every newer timestamp to `SOURCE_DATE_EPOCH`, but the Compose plugin passes no environment to jpackage. So its two
 * package tasks get a folder that stands in for [jdk], whose `jpackage` sets the environment and starts the real one.
 */
private fun Project.keepTimestampsInPackages(jdk: File) {
    val standIn = tasks.register<WriteJpackageStandIn>("writeJpackageStandIn") {
        description = "Writes a jpackage that keeps the timestamps of the app folder in the .deb and the .rpm."
        this.jdk.set(jdk.invariantSeparatorsPath)
        folder.set(layout.buildDirectory.dir("jpackage-stand-in"))
    }
    listOf("packageReleaseDeb", "packageReleaseRpm").forEach { name ->
        tasks.named<AbstractJPackageTask>(name) {
            javaHome.set(standIn.flatMap { it.folder }.map { it.asFile.absolutePath })
            dependsOn(standIn)
        }
    }
}

@DisableCachingByDefault(because = "It writes three small files.")
internal abstract class WriteJpackageStandIn : DefaultTask() {
    @get:Input
    abstract val jdk: Property<String>

    @get:OutputDirectory
    abstract val folder: DirectoryProperty

    @TaskAction
    fun write() {
        val root = folder.get().asFile
        // rpmbuild takes this only from a macro: the first name is for RPM before 4.20, the second since then. It reads
        // the macros of the user, whose folder is HOME, from one of two files.
        val macros = "%clamp_mtime_to_source_date_epoch 1\n%build_mtime_policy clamp_to_source_date_epoch\n"
        listOf(".rpmmacros", ".config/rpm/macros").forEach { root.resolve(it).writeWithParents(macros) }
        root.resolve("bin/jpackage").apply {
            writeWithParents(
                """
                #!/bin/sh
                unset XDG_CONFIG_HOME
                HOME='${root.invariantSeparatorsPath}' SOURCE_DATE_EPOCH=$PACKAGE_TIMESTAMP
                export HOME SOURCE_DATE_EPOCH
                exec '${jdk.get()}/bin/jpackage' "$@"
                """.trimIndent() + "\n",
            )
            setExecutable(true)
        }
    }

    private fun File.writeWithParents(text: String) {
        parentFile.mkdirs()
        writeText(text)
    }
}

/** Gives every file in [appFolder] the [PACKAGE_TIMESTAMP]. */
private class SetPackageTimestamps(private val appFolder: Provider<Directory>) : Action<Task> {
    override fun execute(task: Task) {
        val folder = appFolder.get().asFile
        check(folder.isDirectory) { "The app folder isn't at $folder, where the Compose plugin used to build it." }
        folder.walk().filter { it.isFile }.forEach { file ->
            if (!file.setLastModified(PACKAGE_TIMESTAMP * MILLIS_PER_SECOND)) {
                throw GradleException("The timestamp of $file can't be changed, which its AOT cache depends on.")
            }
        }
    }
}

private const val MILLIS_PER_SECOND = 1000

/** Fails the training run before it starts where the app couldn't open its window, and says what to do instead. */
private object StopWithoutDisplay : Action<Task> {
    override fun execute(task: Task) {
        if (System.getProperty("os.name") == "Linux" && System.getenv("DISPLAY").isNullOrEmpty()) {
            throw GradleException(
                "Packaging the desktop app starts it once, to train its AOT cache, and that needs a display: DISPLAY " +
                    "isn't set. Run scripts/ci/gradle-with-display.sh with the same arguments instead of ./gradlew; " +
                    "docs/RELEASING.md says more.",
            )
        }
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
