// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.desktop

import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Density
import dev.vlamikx.anikanso.app.shared.SmokeTest
import dev.vlamikx.anikanso.app.shared.runDesktopApp
import dev.vlamikx.anikanso.app.shared.throwawayAppDirs
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.BuildInfo
import org.jetbrains.compose.resources.decodeToSvgPainter

/** The app's folder name inside the per-user data, config and cache folders. */
private const val APP_FOLDER = "anikanso"

/** `./gradlew :app:desktop:run` sets this system property to `true`. A packaged app doesn't have it. */
private const val DEBUG_PROPERTY = "anikanso.debug"

/** Set when the app was built with `-Panikanso.sample.offline=true`, to run on the bundled sample data. */
private const val OFFLINE_SAMPLE_PROPERTY = "anikanso.sample.offline"

/** The build sets it to the Gradle property of the same name. */
private const val CLIENT_ID_PROPERTY = "anikanso.anilist.desktopClientId"

/** The build sets both to the literals in the root `version.properties`. */
private const val VERSION_NAME_PROPERTY = "anikanso.versionName"
private const val VERSION_CODE_PROPERTY = "anikanso.versionCode"

/** The arguments `scripts/ci/desktop-smoke.sh` starts the packaged app with, one at a time. */
private val SmokeTestArguments = mapOf("--smoke-test" to SmokeTest.HomeDrawn, "--smoke-test=live" to SmokeTest.Live)

/**
 * The Compose plugin sets it to `true` when it starts the packaged app to train its AOT cache, while packaging. The
 * cache holds what that start loaded, so it is the start that the smoke test times (ADR-0077).
 */
private const val AOT_TRAINING_PROPERTY = "compose.aot.training-run"

/** The window's icon in this module's resources. The packages' launcher entry has a PNG made from it. */
private const val ICON_RESOURCE = "anikanso.svg"

fun main(args: Array<String>) {
    val training = System.getProperty(AOT_TRAINING_PROPERTY).toBoolean()
    runDesktopApp(
        appDirs = if (training) throwawayAppDirs() else AppDirs.resolve(folderName = APP_FOLDER),
        buildInfo = BuildInfo(
            debug = System.getProperty(DEBUG_PROPERTY).toBoolean(),
            offlineSample = System.getProperty(OFFLINE_SAMPLE_PROPERTY).toBoolean(),
            aniListClientId = System.getProperty(CLIENT_ID_PROPERTY).orEmpty(),
            versionName = System.getProperty(VERSION_NAME_PROPERTY).orEmpty(),
            versionCode = Integer.getInteger(VERSION_CODE_PROPERTY, 0),
        ),
        icon = appIcon(),
        smokeTest = if (training) SmokeTest.HomeDrawn else args.firstNotNullOfOrNull(SmokeTestArguments::get),
    )
}

private fun appIcon(): Painter? = Thread.currentThread().contextClassLoader.getResourceAsStream(ICON_RESOURCE)
    ?.use { stream -> stream.readBytes().decodeToSvgPainter(Density(1f)) }
