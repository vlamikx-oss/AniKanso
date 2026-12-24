// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import java.util.Properties

/** The Android entry point, `:app:android`. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        applyComposeCompiler()

        val version = versionProperties()
        extensions.configure<ApplicationExtension> {
            namespace = BASE_PACKAGE
            compileSdk { fromCatalog(libs) }

            defaultConfig {
                applicationId = APPLICATION_ID
                minSdk = libs.version("android-minSdk").toInt()
                targetSdk = libs.version("android-targetSdk").toInt()
                versionCode = version.getProperty("versionCode").toInt()
                versionName = version.getProperty("versionName")
                // Read by the `Application`, which hands it to the graph's `BuildInfo`.
                buildConfigField("boolean", "OFFLINE_SAMPLE", offlineSample.toString())
                configureLinkHosts()
            }
            buildFeatures {
                buildConfig = true
            }
            androidResources {
                // The manifest's `localeConfig`, which the system's per-app language list reads, lists the locales
                // of this module's resources, and `checkLocales` keeps those equal to the translated ones (ADR-0015).
                // The default language is in `res/resources.properties`.
                generateLocaleConfig = true
                // Libraries bring translations into many more languages. Only the app's own are worth packing.
                localeFilters += listOf(defaultLanguage()) + appLocaleQualifiers()
            }
            buildTypes {
                getByName("debug") {
                    // Lets a debug build sit next to the release build on one device.
                    applicationIdSuffix = ".debug"
                    // Links and a login's redirect then open the build they are for, with no chooser.
                    configureLinks("anikanso-debug", aniListClientId(ANDROID_DEBUG_CLIENT_ID_PROPERTY))
                }
                getByName("release") {
                    configureLinks("anikanso", aniListClientId(ANDROID_CLIENT_ID_PROPERTY))
                    // R8 in full mode, with the libraries' own keep rules and none of ours (ADR-0038). The minified
                    // smoke test, `ciSmoke`, catches a rule that is missing (ADR-0060).
                    isMinifyEnabled = true
                    isShrinkResources = true
                    proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
                    // AGP records the checkout's git state in the APK, which differs between a clone, a worktree and
                    // a source archive of the same commit. The APK has to depend on the source alone (ADR-0034).
                    vcsInfo.include = false
                }
            }
            compileOptions {
                sourceCompatibility = JavaVersion.toVersion(jvmTargetVersion)
                targetCompatibility = JavaVersion.toVersion(jvmTargetVersion)
            }
            dependenciesInfo {
                // The dependency block is encrypted with a Google key; FOSS stores reject it (ADR-0034).
                includeInApk = false
                includeInBundle = false
            }
            lint { configureLint() }
            configureReleaseSigning(this)
        }
        configureBaselineProfileConsumer()
        configureJvmToolchain()
        configureModuleChecks()

        ciCheck("compileDebugKotlin", "lintDebug", registerCheckMinSdkFloor())
        registerCheckPermissions()
        registerCiAssemble()
        registerCiRelease(BASE_PACKAGE, version.getProperty("versionName"), version.getProperty("versionCode"))
        registerCiSmoke()
    }
}

/** The app's Android resources, relative to its module. Their locales are the ones the app advertises. */
private const val MAIN_RES = "src/main/res"

/** The Android app's resources, relative to the root project, for the checks that look across modules. */
internal const val ANDROID_APP_RES = "app/android/$MAIN_RES"

/** The language of the strings in the unqualified `values` folders, as `res/resources.properties` says. */
private fun Project.defaultLanguage(): String {
    val file = layout.projectDirectory.dir(MAIN_RES).file("resources.properties")
    val text = providers.fileContents(file).asText.get()
    val locale = Properties().apply { load(text.reader()) }.getProperty("unqualifiedResLocale")
    return checkNotNull(locale) { "$MAIN_RES/resources.properties must set unqualifiedResLocale." }.substringBefore('-')
}

/** The resource qualifiers of the locales the app's own `values-…` folders hold, such as `de` or `pt-rBR`. */
private fun Project.appLocaleQualifiers(): List<String> =
    layout.projectDirectory.dir(MAIN_RES).asFile.listFiles().orEmpty()
        .mapNotNull { localeOfValuesFolder(it.name) }
        .distinct()
        .sorted()
        .map(::valuesQualifierOf)
