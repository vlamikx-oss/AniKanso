// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.desktop

import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toPainter
import dev.vlamikx.anikanso.app.shared.runDesktopApp
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.BuildInfo
import javax.imageio.ImageIO

/** The app's folder name inside the per-user data, config and cache folders. */
private const val APP_FOLDER = "anikanso"

/** `./gradlew :app:desktop:run` sets this system property to `true`. A packaged app doesn't have it. */
private const val DEBUG_PROPERTY = "anikanso.debug"

/** Set when the app was built with `-Panikanso.sample.offline=true`, to run on the bundled sample data. */
private const val OFFLINE_SAMPLE_PROPERTY = "anikanso.sample.offline"

/** The argument `scripts/ci/desktop-smoke.sh` starts the packaged app with: it exits after the first frame. */
private const val SMOKE_TEST_ARGUMENT = "--smoke-test"

/** The app icon in this module's resources. The packages use the same file for the launcher entry. */
private const val ICON_RESOURCE = "anikanso.png"

fun main(args: Array<String>) {
    runDesktopApp(
        appDirs = AppDirs.resolve(folderName = APP_FOLDER),
        buildInfo = BuildInfo(
            debug = System.getProperty(DEBUG_PROPERTY).toBoolean(),
            offlineSample = System.getProperty(OFFLINE_SAMPLE_PROPERTY).toBoolean(),
        ),
        icon = appIcon(),
        smokeTest = SMOKE_TEST_ARGUMENT in args,
    )
}

private fun appIcon(): Painter? = Thread.currentThread().contextClassLoader.getResourceAsStream(ICON_RESOURCE)
    ?.use { stream -> ImageIO.read(stream)?.toPainter() }
