// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.desktop

import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Density
import dev.vlamikx.anikanso.app.shared.SmokeTest
import dev.vlamikx.anikanso.app.shared.runDesktopApp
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

/** The arguments `scripts/ci/desktop-smoke.sh` starts the packaged app with, one at a time. */
private val SmokeTestArguments = mapOf("--smoke-test" to SmokeTest.HomeDrawn, "--smoke-test=live" to SmokeTest.Live)

/** The window's icon in this module's resources. The packages' launcher entry has a PNG made from it. */
private const val ICON_RESOURCE = "anikanso.svg"

fun main(args: Array<String>) {
    runDesktopApp(
        appDirs = AppDirs.resolve(folderName = APP_FOLDER),
        buildInfo = BuildInfo(
            debug = System.getProperty(DEBUG_PROPERTY).toBoolean(),
            offlineSample = System.getProperty(OFFLINE_SAMPLE_PROPERTY).toBoolean(),
            aniListClientId = System.getProperty(CLIENT_ID_PROPERTY).orEmpty(),
        ),
        icon = appIcon(),
        smokeTest = args.firstNotNullOfOrNull(SmokeTestArguments::get),
    )
}

private fun appIcon(): Painter? = Thread.currentThread().contextClassLoader.getResourceAsStream(ICON_RESOURCE)
    ?.use { stream -> stream.readBytes().decodeToSvgPainter(Density(1f)) }
