// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope

/** The release app's id. The profiles are generated against the release build, without the debug suffix. */
internal const val APP_PACKAGE = "dev.vlamikx.anikanso"

/** Starts the app from the home screen and waits until its first frame is drawn. */
internal fun MacrobenchmarkScope.startApp() {
    pressHome()
    startActivityAndWait()
}
