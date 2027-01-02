// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.AppDirs

/** What the packaged app goes by on the session bus. Debug runs add to it, as Android's debug build does. */
private const val APPLICATION_ID = "dev.vlamikx.anikanso"

/**
 * The apps that this code runs as. Each has its own files and its own [busName], so none of them touches another's files
 * or takes a launch for its own (ADR-0071).
 */
enum class DesktopApp(internal val busName: String) {

    /** The packaged app. */
    Installed(APPLICATION_ID) {
        override fun appDirs(): AppDirs = AppDirs.resolve(folderName = "anikanso")
    },

    /** `./gradlew :app:desktop:run`. */
    DebugRun("$APPLICATION_ID.debug") {
        override fun appDirs(): AppDirs = AppDirs.resolve(folderName = "anikanso-debug")
    },

    /** The packaged app while packaging trains its AOT cache, maybe beside an installed one that is open (ADR-0077). */
    AotTraining("$APPLICATION_ID.training") {
        override fun appDirs(): AppDirs = throwawayAppDirs()
    },
    ;

    /** Where the app keeps its files. Each call may give new folders. */
    internal abstract fun appDirs(): AppDirs
}
